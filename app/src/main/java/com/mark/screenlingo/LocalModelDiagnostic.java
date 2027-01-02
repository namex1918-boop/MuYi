package com.mark.screenlingo;

import android.content.Context;
import android.os.SystemClock;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** A small, offline-only probe. It is deliberately separate from MuYi Bench scoring. */
final class LocalModelDiagnostic {
    static final class Result {
        final String taskId, model, backend, status, failureStage, errorType, output;
        final long fileBytes, loadMs, firstOutputMs, inferenceMs;
        final int contextTokens;
        final boolean released;
        Result(String id, String modelName, String backendName, String state, String stage,
               String error, String text, long bytes, long load, long first, long inference,
               int context, boolean free) {
            taskId=id; model=modelName; backend=backendName; status=state; failureStage=stage;
            errorType=error; output=text; fileBytes=bytes; loadMs=load; firstOutputMs=first;
            inferenceMs=inference; contextTokens=context; released=free;
        }
    }

    private LocalModelDiagnostic() {}

    static Result run(Context context, LocalModels.Entry entry) {
        final String id = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        final long started = SystemClock.elapsedRealtime();
        final int contextTokens = 1024;
        final boolean litert = LocalModelFormat.isLiteRt(entry == null ? null : entry.file);
        final String backend = litert
                ? "LiteRT-LM 0.21（CPU/GPU 后端由运行时选择；未公开时标记未知）"
                : "MediaPipe LlmInference（实际设备后端由 MediaPipe 选择；未公开时标记未知）";
        if (entry == null || !entry.file.isFile()) {
            Diagnostics.record(context, "MODEL_LOAD_FAILED", -1, id);
            return new Result(id, entry == null ? "（未选择模型）" : entry.label, backend,
                    "失败", "模型文件可访问性", "MODEL_FILE_UNAVAILABLE", "", 0, -1, -1, -1,
                    contextTokens, true);
        }
        final long bytes = entry.file.length();
        Diagnostics.record(context, "MODEL_CHECK_START", -1, id);
        Diagnostics.record(context, "MODEL_LOAD_START", -1, id);
        final LocalChatSession.Generator probe = litert
                ? new LiteRtLmChatModel(context, entry.file, entry.label)
                : new LocalChatModel(context, entry.file, entry.label);
        final boolean[] cancelled = {false};
        final long loadStart = SystemClock.elapsedRealtime();
        FutureTask<String> task = new FutureTask<>(() -> {
            Diagnostics.record(context, "BACKEND_INIT_START", -1, id);
            Diagnostics.record(context, "SESSION_CREATE_START", -1, id);
            Diagnostics.record(context, "INFERENCE_START", -1, id);
            return probe.generate(java.util.Collections.emptyList(), "1+1等于多少？只输出答案。", () -> cancelled[0],
                    value -> Diagnostics.record(context, "INFERENCE_FIRST_OUTPUT", -1, id));
        });
        Thread thread = new Thread(task, "muyi-model-diagnostic");
        thread.start();
        long first = -1;
        String answer = "";
        String failureStage = "";
        String error = "";
        String state = "通过";
        long inference = -1;
        try {
            answer = task.get(30, TimeUnit.SECONDS);
            first = SystemClock.elapsedRealtime() - loadStart;
            inference = SystemClock.elapsedRealtime() - loadStart;
            Diagnostics.record(context, "MODEL_READY", SystemClock.elapsedRealtime() - loadStart, id);
            Diagnostics.record(context, "SESSION_CREATED", -1, id);
            Diagnostics.record(context, "INFERENCE_COMPLETED", inference, id);
            if (answer == null || answer.trim().isEmpty()) {
                state = "失败"; failureStage = "首次输出"; error = "NO_OUTPUT";
                Diagnostics.record(context, "MODEL_CHECK_FAILED", inference, id);
            } else {
                Diagnostics.record(context, "MODEL_CHECK_PASSED", inference, id);
            }
        } catch (TimeoutException timeout) {
            cancelled[0] = true;
            state = "超时"; failureStage = "生成"; error = "GENERATION_TIMEOUT";
            Diagnostics.record(context, "INFERENCE_TIMEOUT", 30000, id);
            try { answer = task.get(15, TimeUnit.SECONDS); }
            catch (Exception ignored) { answer = "（后端仍在安全收尾，未强制释放）"; }
        } catch (Exception failure) {
            state = "失败"; failureStage = "会话创建或推理"; error = failure.getClass().getSimpleName();
            Diagnostics.record(context, "INFERENCE_FAILED", -1, id);
        } finally {
            Diagnostics.record(context, "RELEASE_START", -1, id);
            if (task.isDone()) {
                try { probe.release(); Diagnostics.record(context, "MODEL_RELEASED", -1, id); }
                catch (RuntimeException | LinkageError releaseFailure) { Diagnostics.record(context, "RELEASE_FAILED", -1, id); }
            } else {
                // Never close a native session while its callback is still running.
                state = "正在释放资源";
                error = "SAFE_RELEASE_WAIT";
                Thread releaseWatcher = new Thread(() -> {
                    try { task.get(); probe.release(); Diagnostics.record(context, "MODEL_RELEASED", -1, id); }
                    catch (Exception ignored) { Diagnostics.record(context, "RELEASE_FAILED", -1, id); }
                }, "muyi-model-release");
                releaseWatcher.setDaemon(true);
                releaseWatcher.start();
            }
        }
        return new Result(id, entry.label, backend, state, failureStage, error,
                answer == null ? "" : answer, bytes, SystemClock.elapsedRealtime() - loadStart,
                first, inference, contextTokens, task.isDone());
    }
}
