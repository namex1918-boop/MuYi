package com.mark.screenlingo;

import android.content.Context;
import android.os.SystemClock;
import com.google.mediapipe.tasks.genai.llminference.GraphOptions;
import com.google.mediapipe.tasks.genai.llminference.LlmInference;
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BooleanSupplier;

/** Local MediaPipe adapter. The owner calls every method on LocalInference.WORKER. */
final class BenchBackend implements AutoCloseable {
    private static final int CONTEXT_TOKENS = 1024;
    private static final long TIMEOUT_NANOS = TimeUnit.SECONDS.toNanos(180);
    private static final long POLL_MS = 100;

    static final class CapacityException extends Exception {
        final int inputTokens;

        CapacityException(int inputTokens) {
            super(inputTokens < 0 ? "无法确认模型模板的完整输入容量。"
                    : "完整输入保守估算 " + inputTokens + " Tokens，剩余 "
                    + Math.max(0, CONTEXT_TOKENS - inputTokens) + " Tokens，低于预留的 512 Tokens。");
            this.inputTokens = inputTokens;
        }
    }

    static final class Output {
        final String raw;
        final long durationMs;
        final long firstTextMs;
        final double charsPerSecond;
        final String stopReason;
        private final List<Chunk> chunks;

        Output(String raw, long durationMs, long firstTextMs, double charsPerSecond,
               String stopReason, List<Chunk> chunks) {
            this.raw = raw;
            this.durationMs = durationMs;
            this.firstTextMs = firstTextMs;
            this.charsPerSecond = charsPerSecond;
            this.stopReason = stopReason;
            this.chunks = chunks;
        }

        /** The timestamp of the measured text batch containing this raw UTF-16 offset. */
        long textAtOffsetMs(int offset) {
            if (offset < 0) return -1;
            for (Chunk chunk : chunks) {
                if (offset < chunk.endOffset) return chunk.atMs;
            }
            return -1;
        }
    }

    private static final class Chunk {
        final int endOffset;
        final long atMs;
        final boolean text;

        Chunk(int endOffset, long atMs, boolean text) {
            this.endOffset = endOffset;
            this.atMs = atMs;
            this.text = text;
        }
    }

    private final Context app;
    private final File file;
    private final boolean stable;
    private LlmInference model;
    private LiteRtLmChatModel litert;
    private BenchCapacity capacity;
    private String capacityMode = "模板开销保守估算 +64 Tokens，含 16 Tokens 安全余量";

    BenchBackend(Context context, File file, boolean stable) {
        this.app = context.getApplicationContext();
        this.file = file;
        this.stable = stable;
    }

    void load() throws Exception {
        if (model != null || litert != null) return;
        if (!file.isFile() || file.length() <= 1024 * 1024) {
            throw new IOException("本地 .task 模型文件不可用。");
        }
        if (LocalModelFormat.isLiteRt(file)) {
            if (!LiteRtLmChatModel.available()) throw new IOException("未启用 LiteRT-LM 运行库，无法加载 .litertlm 模型。");
            litert = new LiteRtLmChatModel(app, file, file.getName());
            capacityMode = "LiteRT-LM 使用模型元数据聊天模板；容量以保守估算保护";
            return;
        }
        try { capacity = BenchCapacity.read(file); }
        catch (IOException | RuntimeException ignored) { capacity = null; }
        model = LlmInference.createFromOptions(app, LlmInference.LlmInferenceOptions.builder()
                .setModelPath(file.getAbsolutePath()).setMaxTokens(CONTEXT_TOKENS)
                .setMaxTopK(40).build());
        if (capacity != null) capacityMode = "已解析 .task 模板，使用原生分词器的完整包装计数";
    }

    int check(String prompt) throws Exception {
        if (litert != null) return Math.min(BenchCapacity.INPUT_LIMIT, Math.max(1, prompt.length() / 2));
        try (LlmInferenceSession session = newSession(0)) {
            return checkedInput(session, prompt);
        }
    }

    int rawPromptTokenCount(String prompt) {
        try (LlmInferenceSession session = newSession(0)) {
            return session.sizeInTokens(prompt);
        }
    }

    Output generate(String prompt, int round, BooleanSupplier cancel, Runnable onTimeout) throws Exception {
        if (litert != null) {
            long start = SystemClock.elapsedRealtime();
            String raw = litert.generate(Collections.emptyList(), prompt, cancel, s -> {});
            long elapsed = SystemClock.elapsedRealtime() - start;
            return new Output(raw, elapsed, raw.isEmpty() ? -1 : elapsed, -1, "", Collections.emptyList());
        }
        checkCancellation(cancel);
        try (LlmInferenceSession session = newSession(round)) {
            checkedInput(session, prompt);
            checkCancellation(cancel);
            long start = SystemClock.elapsedRealtimeNanos();
            session.addQueryChunk(prompt);
            checkCancellation(cancel);
            if (SystemClock.elapsedRealtimeNanos() - start >= TIMEOUT_NANOS) throw timeout();

            List<Chunk> chunks = new ArrayList<>();
            StringBuilder streamed = new StringBuilder();
            BenchRepeatDetector repeats = new BenchRepeatDetector();
            long[] firstTextMs = {-1};
            boolean[] repeatStop = {false};
            Future<String> result = session.generateResponseAsync((piece, done) -> {
                if (done || piece.isEmpty()) return;
                long atMs = TimeUnit.NANOSECONDS.toMillis(SystemClock.elapsedRealtimeNanos() - start);
                streamed.append(piece);
                boolean containsText = !piece.trim().isEmpty();
                chunks.add(new Chunk(streamed.length(), atMs, containsText));
                if (firstTextMs[0] < 0 && containsText) firstTextMs[0] = atMs;
                if (!repeatStop[0] && repeats.append(piece)) {
                    repeatStop[0] = true;
                    try { session.cancelGenerateResponseAsync(); }
                    catch (RuntimeException | LinkageError ignored) { }
                }
            });
            String raw = await(session, result, cancel, start, onTimeout);
            long elapsed = SystemClock.elapsedRealtimeNanos() - start;
            // The SDK completes the Future after consuming all earlier chunks. The done callback
            // itself can race with get(), so only use timestamps of the earlier chunks.
            boolean matched = raw.startsWith(streamed.toString());
            return new Output(raw, TimeUnit.NANOSECONDS.toMillis(elapsed), matched ? firstTextMs[0] : -1,
                    matched ? streamingRate(raw, chunks) : -1,
                    repeatStop[0] ? "重复生成异常" : "",
                    matched ? Collections.unmodifiableList(chunks) : Collections.emptyList());
        }
    }

    private static double streamingRate(String raw, List<Chunk> chunks) {
        Chunk first = null, last = null;
        for (Chunk chunk : chunks) {
            if (!chunk.text) continue;
            if (first == null) first = chunk;
            last = chunk;
        }
        if (first == null || last.atMs <= first.atMs) return -1;
        return raw.codePointCount(first.endOffset, last.endOffset) * 1_000.0 / (last.atMs - first.atMs);
    }

    private static String await(LlmInferenceSession session, Future<String> future,
                                BooleanSupplier cancel, long start, Runnable onTimeout) throws Exception {
        Exception stopped = null;
        boolean interrupted = false;
        try {
            while (true) {
                if (stopped == null) {
                    if (cancel.getAsBoolean()) stopped = new CancellationException();
                    else if (SystemClock.elapsedRealtimeNanos() - start >= TIMEOUT_NANOS) {
                        stopped = timeout();
                        onTimeout.run();
                    }
                    if (stopped != null) requestCancel(session, future);
                }
                String raw;
                try {
                    raw = future.get(POLL_MS, TimeUnit.MILLISECONDS);
                } catch (TimeoutException waiting) {
                    continue; // Preserve the native session until the SDK signals done.
                } catch (InterruptedException e) {
                    interrupted = true;
                    if (stopped == null) {
                        stopped = new CancellationException();
                        requestCancel(session, future);
                    }
                    continue;
                }
                if (stopped != null) throw stopped;
                checkCancellation(cancel);
                if (SystemClock.elapsedRealtimeNanos() - start >= TIMEOUT_NANOS) throw timeout();
                return raw;
            }
        } finally {
            if (interrupted) Thread.currentThread().interrupt();
        }
    }

    private static void requestCancel(LlmInferenceSession session, Future<String> future) {
        if (future.isDone()) return;
        try {
            session.cancelGenerateResponseAsync();
        } catch (RuntimeException | LinkageError ignored) {
            // Native cancellation is best effort. Do not interrupt or free the pending session.
        }
    }

    private int checkedInput(LlmInferenceSession session, String prompt) throws CapacityException {
        final int count;
        try {
            count = capacity == null
                    ? BenchCapacity.conservativeInputUpperEstimate(prompt, session::sizeInTokens)
                    : capacity.inputUpperEstimate(prompt, session::sizeInTokens);
        } catch (IOException | RuntimeException ignored) {
            throw new CapacityException(-1);
        }
        if (count > BenchCapacity.INPUT_LIMIT) throw new CapacityException(count);
        return count;
    }

    private LlmInferenceSession newSession(int round) {
        if (model == null) throw new IllegalStateException("本地评测模型尚未加载。");
        return LlmInferenceSession.createFromOptions(model, LlmInferenceSession.LlmInferenceSessionOptions.builder()
                .setGraphOptions(GraphOptions.builder().setIncludeTokenCostCalculator(true).build())
                .setTopK(stable ? 40 : 1)
                .setTopP(stable ? 0.9f : 1.0f)
                .setTemperature(stable ? 0.7f : 0f)
                .setRandomSeed(stable ? 42 + round : 42)
                .build());
    }

    static String config(boolean stable, int round) {
        return (stable ? "TopK 40 · TopP 0.9 · 温度 0.7 · 种子 " + (42 + round)
                : "TopK 1 · TopP 1.0 · 温度 0 · 种子 42")
                + " · MediaPipe 0.10.27（自动后端）· 总上下文 1024 · 输入上限 512 · 生成上限与结束原因不可直接获取";
    }

    String configDescription(boolean stable, int round) {
        String backend = LocalModelFormat.isLiteRt(file) ? "LiteRT-LM 0.21" : "MediaPipe 0.10.27";
        return config(stable, round).replace("MediaPipe 0.10.27", backend) + " · " + capacityMode;
    }

    private static void checkCancellation(BooleanSupplier cancel) {
        if (cancel.getAsBoolean()) throw new CancellationException();
    }

    private static TimeoutException timeout() {
        return new TimeoutException("模型生成超过 180 秒，已停止本条评测。");
    }

    @Override public void close() {
        if (litert != null) { litert.release(); litert = null; }
        LlmInference used = model;
        model = null;
        capacity = null;
        if (used != null) {
            try { used.close(); } catch (RuntimeException | LinkageError ignored) {}
        }
    }
}
