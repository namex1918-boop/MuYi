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
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** MediaPipe text generation only. All native calls including cancellation use the same worker. */
final class LocalChatModel implements LocalChatSession.Generator {
    // Stay within the existing 1024-token mobile preset, reserving space for template and reply.
    private static final int MAX_TOKENS = 1024;
    private static final int PROMPT_TOKENS = MAX_TOKENS - 384;
    private final Context app;
    private final File file;
    private LlmInference model;

    LocalChatModel(Context context, File file) {
        this.app = context.getApplicationContext();
        this.file = file;
    }

    @Override public String generate(List<LocalChatSession.Turn> history, String question,
                                    BooleanSupplier cancelled, Consumer<String> preview) throws Exception {
        if (model == null) {
            if (!file.isFile() || file.length() <= 1024 * 1024) throw new IllegalStateException();
            model = LlmInference.createFromOptions(app, LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(file.getAbsolutePath()).setMaxTokens(MAX_TOKENS).build());
        }
        if (cancelled.getAsBoolean()) return "";
        // Reset KV state each turn so a cancelled answer can never contaminate a retry.
        try (LlmInferenceSession session = LlmInferenceSession.createFromOptions(model,
                LlmInferenceSession.LlmInferenceSessionOptions.builder()
                        .setGraphOptions(GraphOptions.builder().setIncludeTokenCostCalculator(true).build())
                        .setTopK(32).setTemperature(0.65f).build())) {
            String prompt = LocalChatSession.prompt(history, question, PROMPT_TOKENS, session::sizeInTokens);
            if (cancelled.getAsBoolean()) return "";
            session.addQueryChunk(prompt);
            if (cancelled.getAsBoolean()) return "";
            StringBuilder output = new StringBuilder();
            long[] updatedAt = {0};
            Future<String> result = session.generateResponseAsync((piece, done) -> {
                if (done || cancelled.getAsBoolean() || piece.isEmpty()) return;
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
                    return result.get(100, TimeUnit.MILLISECONDS);
                } catch (TimeoutException waiting) {
                    if (!cancelling && cancelled.getAsBoolean() && !result.isDone()) {
                        cancelling = true;
                        try {
                            session.cancelGenerateResponseAsync();
                        } catch (RuntimeException ignored) {
                            // Some backends can only finish naturally. The UI ignores stale results.
                        }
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
