package com.mark.screenlingo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import java.io.File;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeoutException;

/** Owns one offline run and serializes native resource release with other local inference. */
final class BenchRunner {
    interface Observer {
        void progress(int done, int total, String message, boolean paused, boolean canResume);
        void finished(BenchHistory.Run run, List<BenchHistory.Run> history, String error);
    }

    static final String COMPLETE = "已完成";
    static final int SEVERE = PowerManager.THERMAL_STATUS_SEVERE;
    private static final long ROUND_GAP_MS = 2_000;
    private static volatile boolean active;
    private final Context app;
    private final LocalModels.Entry model;
    private final File historyFile;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final PowerManager power;
    private final Object gate = new Object();
    private final BenchHistory.Run run = new BenchHistory.Run();
    private final PowerManager.OnThermalStatusChangedListener thermal = this::onThermal;
    private final long started = SystemClock.elapsedRealtime();
    private final int total;
    private volatile Observer observer;
    private volatile boolean cancelled;
    private boolean monitoring;
    private int heat = -1;
    private int maxHeat = -1;
    private boolean heatPause;
    private long pauseSince = -1;
    private long thermalWait;
    private volatile int completed;

    BenchRunner(Context context, LocalModels.Entry model, boolean stable, File historyFile, Observer observer) {
        app = context.getApplicationContext();
        this.model = model;
        this.historyFile = historyFile;
        this.observer = observer;
        power = app.getSystemService(PowerManager.class);
        run.id = UUID.randomUUID().toString();
        run.modelId = model.id;
        run.modelLabel = model.label;
        run.modelFingerprint = LocalModels.fingerprint(model);
        run.quantization = "未知";
        run.stable = stable;
        run.suite = BenchQuestions.VERSION;
        run.dateMs = System.currentTimeMillis();
        run.loadMs = -1;
        run.config = BenchBackend.config(stable, 0);
        total = BenchQuestions.ALL.size() * (stable ? 3 : 1);
    }

    void start() {
        active = true;
        if (power != null) {
            try {
                power.addThermalStatusListener(app.getMainExecutor(), thermal);
                monitoring = true;
                onThermal(power.getCurrentThermalStatus());
            } catch (RuntimeException unavailable) {
                stopMonitoring();
                onThermal(-1);
            }
        }
        LocalInference.WORKER.execute(this::execute);
    }

    static boolean active() { return active; }

    void resume() {
        synchronized (gate) {
            if (!heatPause || heat < 0 || heat >= SEVERE) return;
            endPause();
            gate.notifyAll();
        }
        post("正在继续评测…");
    }

    void cancel(boolean detach) {
        if (detach) observer = null;
        synchronized (gate) {
            cancelled = true;
            endPause();
            gate.notifyAll();
        }
        if (detach) stopMonitoring();
        post("正在停止，等待本地推理释放资源…");
    }

    private void onThermal(int status) {
        boolean paused;
        synchronized (gate) {
            if (cancelled) return;
            heat = status;
            maxHeat = Math.max(maxHeat, status);
            if (heat >= SEVERE && !heatPause) {
                heatPause = true;
            }
            paused = heatPause;
            gate.notifyAll();
        }
        if (paused) post("设备处于严重热状态，当前任务安全结束后暂停。降温后可继续。");
    }

    private void endPause() {
        if (pauseSince >= 0) thermalWait += SystemClock.elapsedRealtime() - pauseSince;
        pauseSince = -1;
        heatPause = false;
    }

    private void stopMonitoring() {
        if (!monitoring) return;
        monitoring = false;
        try { power.removeThermalStatusListener(thermal); }
        catch (RuntimeException ignored) { /* Listener may already be invalidated by the system. */ }
    }

    private void waitForGate(long earliest) throws InterruptedException {
        synchronized (gate) {
            while (true) {
                if (cancelled) throw new CancellationException();
                long remaining = earliest - SystemClock.elapsedRealtime();
                if (!heatPause && remaining <= 0) return;
                if (heatPause) {
                    if (pauseSince < 0) pauseSince = SystemClock.elapsedRealtime();
                    gate.wait();
                } else gate.wait(remaining);
            }
        }
    }

    private void post(String message) {
        int progress = completed;
        main.post(() -> {
            Observer current = observer;
            if (current == null) return;
            boolean paused;
            boolean resume;
            synchronized (gate) {
                paused = heatPause;
                resume = paused && heat >= 0 && heat < SEVERE;
            }
            current.progress(progress, total, message, paused, resume);
        });
    }

    private void execute() {
        BenchBackend backend = null;
        try {
            waitForGate(0);
            post("正在加载本地模型…");
            backend = new BenchBackend(app, model.file, run.stable);
            long loadStarted = SystemClock.elapsedRealtime();
            backend.load();
            run.loadMs = SystemClock.elapsedRealtime() - loadStarted;
            StringBuilder config = new StringBuilder();
            for (int round = 0; round < (run.stable ? 3 : 1); round++) {
                if (round > 0) config.append('\n');
                config.append(backend.configDescription(run.stable, round));
            }
            run.config = config.toString();
            run.status = executeQuestions(backend);
        } catch (CancellationException error) {
            run.status = "已取消";
        } catch (TimeoutException error) {
            run.status = "单题推理超时";
        } catch (BenchBackend.CapacityException error) {
            run.status = "容量预检失败 · " + error.getMessage();
        } catch (OutOfMemoryError error) {
            run.status = "设备内存不足";
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            run.status = "评测已中止";
        } catch (Exception | LinkageError error) {
            String detail = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
            if (detail.length() > 180) detail = detail.substring(0, 180);
            run.status = (run.loadMs >= 0 ? "本地推理失败" : "模型加载失败") + " · " + detail;
        } finally {
            run.elapsedMs = SystemClock.elapsedRealtime() - started;
            try {
                if (backend != null) backend.close();
            } finally {
                main.post(this::stopMonitoring);
            }
        }
        synchronized (gate) {
            endPause();
            run.thermalMs = thermalWait;
            run.maxThermal = maxHeat;
        }
        BenchRecords.add(historyFile, run, (history, error) -> {
            active = false;
            Observer current = observer;
            observer = null;
            if (current != null) current.finished(run, history, error);
        });
    }

    private String executeQuestions(BenchBackend backend) throws Exception {
        List<BenchQuestions.Question> questions = BenchQuestions.ALL;
        try {
            BenchSequence.run(questions.size(), run.stable, new BenchSequence.Steps() {
                @Override public void preflight(int index) throws Exception {
                    waitForGate(0);
                    BenchQuestions.Question question = questions.get(index);
                    post("检查输入容量 " + (index + 1) + "/" + questions.size() + " · " + question.title);
                    try { backend.check(question.prompt); }
                    catch (Exception error) { throw new Preflight(question.title, error); }
                }

                @Override public void before(int round, int index) throws Exception {
                    long earliest = 0;
                    if (round > 0 && index == 0) {
                        post("轮次间隔 · 2 秒");
                        long gapStarted = SystemClock.elapsedRealtime();
                        earliest = gapStarted + ROUND_GAP_MS;
                        try { waitForGate(earliest); }
                        finally { run.gapMs += Math.min(ROUND_GAP_MS, SystemClock.elapsedRealtime() - gapStarted); }
                        return;
                    }
                    waitForGate(earliest);
                }

                @Override public void generate(int round, int index) throws Exception {
                    BenchQuestions.Question question = questions.get(index);
                    BenchHistory.Trial trial = new BenchHistory.Trial();
                    trial.round = round;
                    trial.index = index;
                    run.trials.add(trial);
                    post("正在测试 " + (completed + 1) + "/" + total + " · " + question.title);
                    try {
                        trial.inputTokens = backend.check(question.prompt);
                        waitForGate(0);
                        BenchBackend.Output output = backend.generate(question.prompt, round, () -> cancelled,
                                () -> post("本题超过 180 秒，已请求停止，等待本地引擎释放资源…"));
                        trial.raw = output.raw;
                        trial.durationMs = output.durationMs;
                        trial.firstTextMs = output.firstTextMs;
                        trial.charsPerSecond = output.charsPerSecond;
                        trial.anomaly = output.stopReason;
                        BenchScoring.Result evaluated = BenchScoring.analyze(question, trial.raw);
                        if (!evaluated.ambiguous && !evaluated.answer.isEmpty()) {
                            trial.firstAnswerMs = output.textAtOffsetMs(trial.raw.lastIndexOf(evaluated.answer));
                        }
                        for (BenchScoring.Item item : evaluated.items) {
                            BenchHistory.Mark mark = new BenchHistory.Mark();
                            mark.status = item.status;
                            mark.reason = item.reason;
                            mark.autoLevel = item.level == null ? -1 : item.level;
                            trial.marks.add(mark);
                        }
                        completed++;
                    } catch (TimeoutException error) {
                        trial.error = "推理超时";
                        throw error;
                    } catch (CancellationException error) {
                        trial.error = "已取消";
                        throw error;
                    } catch (OutOfMemoryError error) {
                        trial.error = "设备内存不足";
                        throw error;
                    } catch (Exception | LinkageError error) {
                        trial.error = "本地推理失败";
                        throw error;
                    }
                }
            });
            return cancelled ? "已取消" : COMPLETE;
        } catch (Preflight error) {
            Throwable cause = error.getCause();
            return "容量预检失败 · " + error.title + " · " + (cause instanceof BenchBackend.CapacityException
                    ? cause.getMessage() : "无法读取模型分词结果。");
        }
    }

    private static final class Preflight extends Exception {
        final String title;
        Preflight(String title, Exception cause) { super(cause); this.title = title; }
    }
}
