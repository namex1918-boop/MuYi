package com.mark.screenlingo;

import android.content.Context;
import android.os.Handler;
import com.google.mediapipe.tasks.genai.llminference.GraphOptions;
import com.google.mediapipe.tasks.genai.llminference.LlmInference;
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession;
import java.io.File;
import java.util.List;
import java.util.concurrent.CancellationException;

/** Optional imported MediaPipe generative model, entirely on device. */
final class LocalModelTranslator {
    private final Context context;
    private final Handler main;
    private final File modelFile;
    private final LocalModelProfile profile;
    private LlmInference model;
    private volatile boolean closed;
    LocalModelTranslator(Context context, Handler main) {
        this(context, main, LocalModels.selected(context)==null ? "" : LocalModels.selected(context).label);
    }
    LocalModelTranslator(Context context, Handler main, String label) {
        this.context = context.getApplicationContext();
        this.main = main;
        this.modelFile = file(context);
        this.profile = LocalModelProfile.fromLabel(label);
    }

    static File file(Context c) { LocalModels.Entry selected=LocalModels.selected(c); return selected==null?new File(c.getFilesDir(),"local-translator.task"):selected.file; }
    static boolean ready(Context c) {File path=file(c);return path.isFile() && path.length()>1024*1024;}
    void translate(String source,String language,AiTranslator.Callback cb) {
        translate(source,language,TargetLanguage.SIMPLIFIED,cb);
    }
    synchronized void translate(String source, String language, TargetLanguage target, AiTranslator.Callback cb) {
        if (closed) {
            main.post(() -> cb.failure(new IllegalStateException("模型已关闭")));
            return;
        }
        LocalInference.WORKER.execute(() -> {
            try {
                checkOpen();
                if (!modelFile.isFile() || modelFile.length() <= 1024 * 1024) {
                    throw new LocalTranslation.Problem("请先导入本地模型。");
                }
                if (LocalModelFormat.isLiteRt(modelFile)) {
                    String prompt = LocalTranslation.prompt(source, language, target.english);
                    String reply = LiteRtLmChatModel.translate(modelFile, prompt);
                    if (reply == null || reply.trim().isEmpty()) throw new LocalTranslation.Problem("LiteRT-LM 没有返回译文。");
                    main.post(() -> { if (!closed) cb.success(target.convert(reply)); });
                    return;
                }
                if (model == null) {
                    model = LlmInference.createFromOptions(context, LlmInference.LlmInferenceOptions.builder()
                            .setModelPath(modelFile.getAbsolutePath())
                            .setMaxTokens(LocalTranslation.CONTEXT_TOKENS).build());
                }
                List<String> pieces;
                try (LlmInferenceSession tokenizer = newSession()) {
                    pieces = LocalTranslation.split(source, piece -> {
                        checkOpen();
                        return tokenizer.sizeInTokens(LocalTranslation.prompt(piece, language, target.english));
                    });
                }
                String translated = target.convert(LocalTranslation.translate(pieces, language, target.english,
                        this::generatePiece));
                if (translated.trim().isEmpty()) throw new LocalTranslation.Problem("本地模型没有返回译文。");
                main.post(() -> { if (!closed) cb.success(translated); });
            } catch (CancellationException stopped) {
                // The owner closed the translator. Pending results no longer belong to a UI task.
            } catch (LocalTranslation.Problem e) {
                main.post(() -> { if (!closed) cb.failure(e); });
            } catch (Exception | LinkageError | OutOfMemoryError e) {
                releaseModel();
                Exception failure = new Exception("本地推理失败，请检查可用内存和 .task 模型兼容性。", e);
                main.post(() -> { if (!closed) cb.failure(failure); });
            }
        });
    }

    private LlmInferenceSession newSession() {
        return LlmInferenceSession.createFromOptions(model, LlmInferenceSession.LlmInferenceSessionOptions.builder()
                .setGraphOptions(GraphOptions.builder().setIncludeTokenCostCalculator(true).build())
                .build());
    }

    private String generatePiece(String prompt) throws LocalTranslation.Problem {
        checkOpen();
        try (LlmInferenceSession session = newSession()) {
            int inputTokens = ModelText.tokenCount(session.sizeInTokens(prompt));
            if (inputTokens > LocalTranslation.PROMPT_TOKENS) {
                throw new LocalTranslation.Problem("原文片段超出本地模型容量，请缩短原文或切换模型。");
            }
            session.addQueryChunk(profile.userPrompt(prompt));
            checkOpen();
            String reply = session.generateResponse();
            checkOpen();
            return LocalTranslation.checkedReply(reply, inputTokens, session::sizeInTokens);
        }
    }

    private void checkOpen() {
        if (closed) throw new CancellationException();
    }

    synchronized void close() {
        if (closed) return;
        closed = true;
        LocalInference.WORKER.execute(this::releaseModel);
    }

    private void releaseModel() {
        LlmInference used = model;
        model = null;
        if (used != null) {
            try { used.close(); } catch (RuntimeException | LinkageError ignored) {}
        }
    }
}
