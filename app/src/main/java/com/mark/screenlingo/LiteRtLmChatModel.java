package com.mark.screenlingo;

import android.content.Context;
import java.io.File;
import java.lang.reflect.Method;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Optional LiteRT-LM adapter. It deliberately uses the official Conversation API through
 * reflection so the MediaPipe-only build remains installable when Google Maven is unavailable.
 * The runtime itself applies the .litertlm model's native chat template and sampler metadata.
 */
final class LiteRtLmChatModel implements LocalChatSession.Generator {
    static final String SDK_VERSION = "LiteRT-LM Android 0.21.0";
    private final File file;
    private Object engine, conversation;
    private Method cancel, closeConversation, closeEngine;

    LiteRtLmChatModel(Context context, File file, String ignoredLabel) { this.file = file; }

    @Override public synchronized String generate(List<LocalChatSession.Turn> history, String question,
                                                   BooleanSupplier cancelled, Consumer<String> preview) throws Exception {
        ensureLoaded();
        if (cancelled.getAsBoolean()) return "";
        String prompt = LocalChatSession.prompt(history, question, 768, s -> Math.max(1, s.length() / 2));
        Object response;
        try {
            response = conversation.getClass().getMethod("sendMessage", String.class).invoke(conversation, prompt);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw unwrap(e);
        }
        if (cancelled.getAsBoolean()) {
            try { cancel.invoke(conversation); } catch (Throwable ignored) {}
            return "";
        }
        String answer = String.valueOf(response);
        if (!answer.isEmpty()) preview.accept(answer);
        return answer;
    }

    private void ensureLoaded() throws Exception {
        if (conversation != null) return;
        if (!file.isFile() || file.length() <= 1024 * 1024) throw new IllegalStateException(".litertlm 文件不可用");
        try {
            Class<?> configClass = Class.forName("com.google.ai.edge.litertlm.EngineConfig");
            Object config = configClass.getConstructor(String.class).newInstance(file.getAbsolutePath());
            Class<?> engineClass = Class.forName("com.google.ai.edge.litertlm.Engine");
            engine = engineClass.getConstructor(configClass).newInstance(config);
            engineClass.getMethod("initialize").invoke(engine);
            conversation = engineClass.getMethod("createConversation").invoke(engine);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw unwrap(e);
        }
        cancel = conversation.getClass().getMethod("cancel");
        closeConversation = conversation.getClass().getMethod("close");
        closeEngine = engineClass.getMethod("close");
    }

    private static Exception unwrap(java.lang.reflect.InvocationTargetException e) {
        Throwable cause = e.getCause();
        return cause instanceof Exception ? (Exception) cause : new Exception(cause);
    }

    @Override public synchronized void release() {
        if (conversation != null) try { closeConversation.invoke(conversation); } catch (Throwable ignored) {}
        conversation = null;
        if (engine != null) try { closeEngine.invoke(engine); } catch (Throwable ignored) {}
        engine = null;
    }

    static boolean available() {
        try { Class.forName("com.google.ai.edge.litertlm.Engine"); return true; }
        catch (Throwable ignored) { return false; }
    }
    static String backendDescription() {
        return available() ? SDK_VERSION + "（Conversation API，实际 CPU/GPU 后端由 SDK 选择）"
                : SDK_VERSION + "（未加载，检查 APK 依赖）";
    }

    static String translate(File file, String prompt) throws Exception {
        LiteRtLmChatModel model = new LiteRtLmChatModel(null, file, "");
        try { return model.generate(java.util.Collections.emptyList(), prompt, () -> false, s -> {}); }
        finally { model.release(); }
    }
}
