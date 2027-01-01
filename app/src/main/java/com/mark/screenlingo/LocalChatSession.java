package com.mark.screenlingo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/**
 * One ephemeral conversation. Only the UI thread changes turns or the current request.
 * Native code receives an immutable snapshot, never the translation history or credentials.
 */
final class LocalChatSession implements AutoCloseable {
    static final int DISPLAY_TURNS = 30;
    private static final int CONTEXT_TURNS = 8;
    private static final String INSTRUCTION =
            "你是幕译的本地对话助手。结合最近的对话，直接回答用户最后一条消息。"
            + "默认使用用户的语言，回答简明自然。只输出本次回复，不要替用户继续发言。\n";

    static final class Turn {
        final String question, answer;
        Turn(String question, String answer) {
            this.question = question;
            this.answer = answer;
        }
    }

    static final class TooLong extends Exception {}

    /** Keep the newest contiguous complete turns. Never cut a question or a Unicode character. */
    static String prompt(List<Turn> history, String question, int budget,
                         ToIntFunction<String> tokens) throws TooLong {
        String suffix = "用户：" + question + "\n助手：";
        if (ModelText.tokenCount(tokens.applyAsInt(INSTRUCTION + suffix)) > budget) throw new TooLong();
        for (int i = history.size() - 1; i >= Math.max(0, history.size() - CONTEXT_TURNS); i--) {
            Turn turn = history.get(i);
            String more = "用户：" + turn.question + "\n助手：" + turn.answer + "\n" + suffix;
            if (ModelText.tokenCount(tokens.applyAsInt(INSTRUCTION + more)) > budget) break;
            suffix = more;
        }
        return INSTRUCTION + suffix;
    }

    interface Generator {
        String generate(List<Turn> history, String question, BooleanSupplier cancelled,
                        Consumer<String> preview) throws Exception;
        void release();
    }

    interface Listener {
        void preview(String text);
        void success(String answer);
        void failure(String question, String reason);
    }

    private static final class Request {
        final String question;
        volatile boolean cancelled;
        Request(String question) { this.question = question; }
    }

    private final Executor worker, main;
    private final Generator generator;
    private final List<Turn> turns = new ArrayList<>();
    private Listener listener;
    private Request active;

    LocalChatSession(Generator generator, Executor worker, Executor main, Listener listener) {
        this.generator = generator;
        this.worker = worker;
        this.main = main;
        this.listener = listener;
    }

    boolean busy() { return active != null; }
    boolean hasTurns() { return !turns.isEmpty(); }

    boolean send(String text) {
        String question = text.trim();
        if (listener == null || busy() || question.isEmpty()) return false;
        Request request = new Request(question);
        active = request;
        List<Turn> snapshot = new ArrayList<>(turns);
        worker.execute(() -> run(request, snapshot));
        return true;
    }

    private void run(Request request, List<Turn> history) {
        if (request.cancelled) return;
        try {
            String answer = generator.generate(history, request.question, () -> request.cancelled,
                    partial -> {
                        if (!request.cancelled) main.execute(() -> {
                            if (active == request && !ModelText.malformed(partial)) listener.preview(partial);
                        });
                    });
            if (request.cancelled) return;
            if (ModelText.malformed(answer)) {
                fail(request, "本地模型返回了乱码，请缩短消息或切换模型。");
                return;
            }
            String clean = answer.trim();
            if (clean.isEmpty()) {
                fail(request, "模型没有返回内容，请换个问法或切换模型。");
                return;
            }
            main.execute(() -> {
                if (active != request) return;
                active = null;
                turns.add(new Turn(request.question, clean));
                if (turns.size() > DISPLAY_TURNS) turns.remove(0);
                listener.success(clean);
            });
        } catch (TooLong e) {
            fail(request, "消息超出模型的上下文长度，请分段发送。");
        } catch (OutOfMemoryError e) {
            generator.release();
            fail(request, "内存不足，请关闭其他应用或选择较小的模型。");
        } catch (Exception | LinkageError e) {
            generator.release();
            fail(request, "本地推理失败，请检查可用内存和 .task 模型兼容性。");
        }
    }

    private void fail(Request request, String message) {
        main.execute(() -> {
            if (active != request) return;
            active = null;
            listener.failure(request.question, message);
        });
    }

    void stop() {
        if (active == null) return;
        Request request = active;
        request.cancelled = true;
        active = null;
        listener.failure(request.question, "已停止生成");
    }

    /** Drop native memory when backgrounded, retaining the visible, completed turns. */
    void suspend() {
        if (listener == null) return;
        stop();
        worker.execute(generator::release);
    }

    @Override public void close() {
        if (listener == null) return;
        if (active != null) active.cancelled = true;
        active = null;
        listener = null;
        turns.clear();
        worker.execute(generator::release);
    }
}
