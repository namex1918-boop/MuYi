package com.mark.screenlingo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Exercise the production session without Android, model weights or network access. */
public class LocalChatSessionSmoke {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    static final class Queue implements Executor {
        final ArrayDeque<Runnable> work = new ArrayDeque<>();
        public void execute(Runnable job) { work.add(job); }
        void drain() { while (!work.isEmpty()) work.removeFirst().run(); }
    }

    static final class Model implements LocalChatSession.Generator {
        List<LocalChatSession.Turn> last;
        int releases;
        String mode = "ok";
        Consumer<String> late;
        public String generate(List<LocalChatSession.Turn> turns, String question, BooleanSupplier cancelled,
                               Consumer<String> preview) throws Exception {
            last = turns;
            late = preview;
            if ("long".equals(mode)) throw new LocalChatSession.TooLong();
            if ("broken".equals(mode)) throw new IllegalStateException("must not expose native details");
            if ("blank".equals(mode)) return " ";
            if ("memory".equals(mode)) throw new OutOfMemoryError();
            if ("garbled".equals(mode)) {
                preview.accept("半句\ufffd");
                return "乱码\ufffd";
            }
            preview.accept("半句");
            return "回复" + question;
        }
        public void release() { releases++; }
    }
    static final class Screen implements LocalChatSession.Listener {
        final List<String> events = new ArrayList<>();
        public void preview(String text) { events.add("p-" + text); }
        public void success(String answer) { events.add("ok-" + answer); }
        public void failure(String question, String reason) { events.add("err-" + question + "-" + reason); }
    }

    public static void main(String[] args) throws Exception {
        Queue main = new Queue(), worker = new Queue();
        Model model = new Model();
        Screen screen = new Screen();
        LocalChatSession s = new LocalChatSession(model, worker, main, screen);
        check(!s.send(" \n  ") && !s.hasTurns());
        check(s.send("  你好  ") && s.busy() && !s.send("double"));
        worker.drain();
        check(screen.events.isEmpty() && s.busy() && model.last.isEmpty());
        main.drain();
        check(screen.events.equals(List.of("p-半句", "ok-回复你好")) && !s.busy() && s.hasTurns());

        check(s.send("再问"));
        worker.drain();
        check(model.last.size() == 1 && model.last.get(0).question.equals("你好"));
        check(model.last.get(0).answer.equals("回复你好"));
        s.stop(); // Native result reached the UI queue before the stop press.
        check(!s.busy() && screen.events.size() == 3 && screen.events.get(2).startsWith("err-再问"));
        check(s.send("重试"));
        model.late.accept("旧结果");
        main.drain();
        check(s.busy() && screen.events.size() == 3);
        worker.drain();
        main.drain();
        check(screen.events.size() == 5 && model.last.size() == 1);
        for (String mode : List.of("long", "broken", "blank", "memory", "garbled")) {
            model.mode = mode;
            check(s.send(mode));
            worker.drain();
            main.drain();
            String error = screen.events.get(screen.events.size()-1);
            check(!s.busy() && model.last.size() == 2 && error.startsWith("err-" + mode));
            check(!error.contains("native details"));
        }
        check(screen.events.stream().noneMatch(e -> e.contains("\ufffd")));
        model.mode = "ok";
        check(s.send("后台"));
        s.suspend();
        int count = screen.events.size();
        worker.drain();
        main.drain();
        check(!s.busy() && s.hasTurns() && screen.events.size() == count && model.releases == 3);
        for (int i = 0; i < 36; i++) {
            check(s.send("q" + i));
            worker.drain();
            main.drain();
        }
        check(model.last.size() == 30 && model.last.get(0).question.equals("q5"));
        check(s.send("closing"));
        worker.drain();
        count = screen.events.size();
        s.close();
        s.close();
        main.drain();
        worker.drain();
        check(model.releases == 4 && !s.hasTurns() && !s.busy() && !s.send("again"));
        check(screen.events.size() == count);

        List<LocalChatSession.Turn> turns = new ArrayList<>();
        for (int i = 0; i < 12; i++) turns.add(new LocalChatSession.Turn("问题" + i, "答复" + i));
        String full = LocalChatSession.prompt(turns, "继续🌟", 4096, String::length);
        check(!full.contains("问题3") && full.contains("问题4") && full.contains("答复11"));
        check(full.indexOf("问题4") < full.indexOf("问题11") && full.endsWith("当前用户问题：\n继续🌟\n请直接给出最终回答：\n"));
        String last = LocalChatSession.prompt(turns.subList(11,12), "继续🌟", 4096, String::length);
        check(last.equals(LocalChatSession.prompt(turns, "继续🌟", last.length(), String::length)));
        String only = LocalChatSession.prompt(List.of(), "继续🌟", 4096, String::length);
        check(only.equals(LocalChatSession.prompt(turns, "继续🌟", only.length(), String::length)));
        check(ModelText.visibleAnswer("<think>内部推理</think>最终答案").equals("最终答案"));
        check(ModelText.visibleAnswer("<think>仍在思考").isEmpty());
        try {
            LocalChatSession.prompt(turns, "继续🌟", only.length()-1, String::length);
            throw new AssertionError("overlong input silently truncated");
        } catch (LocalChatSession.TooLong expected) {}
        System.out.println("PASS local session isolation, partial replies, stop/retry, errors, backgrounding, close, turn and token bounds");
    }
}
