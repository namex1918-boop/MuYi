package com.mark.screenlingo;

import android.content.Context;
import com.google.mediapipe.tasks.genai.llminference.GraphOptions;
import com.google.mediapipe.tasks.genai.llminference.LlmInference;
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession;
import java.io.File;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** MediaPipe text generation only. All native calls including cancellation use the same worker. */
final class LocalChatModel implements LocalChatSession.Generator {
    // Stay within the existing 1024-token mobile preset, reserving space for template and reply.
    private static final int MAX_TOKENS = 1024;
    private static final int PROMPT_TOKENS = MAX_TOKENS - 384;
    private final Context app;
    private final File file;
    private final LocalModelProfile profile;
    private final LocalModelRuntime.Report runtime;
    private LlmInference model;

    LocalChatModel(Context context, File file) {
        this(context, file, file == null ? "" : file.getName());
    }

    LocalChatModel(Context context, File file, String label) {
        this.app = context.getApplicationContext();
        this.file = file;
        this.profile = LocalModelProfile.fromLabel(label);
        this.runtime = LocalModelRuntime.forFile(file);
    }

    @Override public String generate(List<LocalChatSession.Turn> history, String question,
                                    BooleanSupplier cancelled, Consumer<String> preview) throws Exception {
        if (model == null) {
            if (!file.isFile() || file.length() <= 1024 * 1024) throw new IllegalStateException();
            model = LlmInference.createFromOptions(app, LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(file.getAbsolutePath()).setMaxTokens(MAX_TOKENS).build());
        }
        if (cancelled.getAsBoolean()) return "";
        final String taskId = UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        final long inferenceStart = android.os.SystemClock.elapsedRealtime();
        runtime.state = "等待首 Token"; runtime.endReason = ""; runtime.error = ""; runtime.startedAt = inferenceStart;
        Diagnostics.record(app, "INFERENCE_START", -1, taskId);
        // Reset KV state each turn so a cancelled answer can never contaminate a retry.
        try (LlmInferenceSession session = LlmInferenceSession.createFromOptions(model,
                LlmInferenceSession.LlmInferenceSessionOptions.builder()
                        .setGraphOptions(GraphOptions.builder().setIncludeTokenCostCalculator(true).build())
                        .setTopK(32).setTemperature(0.65f).build())) {
            String prompt = LocalChatSession.prompt(history, profile.userPrompt(question), PROMPT_TOKENS, session::sizeInTokens);
            if (cancelled.getAsBoolean()) return "";
            session.addQueryChunk(prompt);
            if (cancelled.getAsBoolean()) return "";
            StringBuilder output = new StringBuilder();
            long[] updatedAt = {0};
            boolean[] firstOutput = {false};
            Future<String> result = session.generateResponseAsync((piece, done) -> {
                if (done || cancelled.getAsBoolean() || piece.isEmpty()) return;
                if (!firstOutput[0]) { firstOutput[0] = true; long first = android.os.SystemClock.elapsedRealtime() - inferenceStart; runtime.firstTokenMs = first; runtime.state = "生成中"; Diagnostics.record(app, "INFERENCE_FIRST_OUTPUT", first, taskId); }
                output.append(piece);
                long now = android.os.SystemClock.uptimeMillis();
                if (now - updatedAt[0] >= 80) {
                    updatedAt[0] = now;
                    preview.accept(output.toString());
                }
            });
            // Never interrupt a JNI call or close the session before the final native callback.
            boolean cancelling = false;
            while (true) {
                try {
                    String completed = result.get(100, TimeUnit.MILLISECONDS);
                    runtime.totalMs = android.os.SystemClock.elapsedRealtime() - inferenceStart;
                    if (cancelled.getAsBoolean()) {
                        runtime.state = "已取消"; runtime.endReason = "取消完成";
                    } else {
                        runtime.state = "完成"; runtime.endReason = "正常结束";
                    }
                    return completed;
                } catch (TimeoutException waiting) {
                    if (!cancelling && cancelled.getAsBoolean() && !result.isDone()) {
                        cancelling = true;
                        Diagnostics.record(app, "CANCEL_REQUESTED", -1, taskId);
                        runtime.state = "正在停止"; runtime.endReason = "用户或页面请求取消";
                        try {
                            session.cancelGenerateResponseAsync();
                        } catch (RuntimeException ignored) {
                            // Some backends can only finish naturally. The UI ignores stale results.
                        }
                        if (result.isDone()) Diagnostics.record(app, "CANCEL_COMPLETED", -1, taskId);
                    }
                }
            }
        }
    }

    @Override public void release() {
        LlmInference used = model;
        model = null;
        if (used != null) {
            try { used.close(); } catch (RuntimeException | LinkageError ignored) {}
        }
    }
}
