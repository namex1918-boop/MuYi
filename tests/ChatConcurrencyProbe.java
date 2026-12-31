package com.mark.screenlingo;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.*;

/** Standalone JVM probe. The app-wide native queue lives for the life of its process.
 * Use a separate JVM so that this test need not shut down the production queue by reflection. */
public class ChatConcurrencyProbe {
    static void require(boolean ok) { if(!ok)throw new AssertionError(); }
    static final class Fake implements LocalChatSession.Generator {
        volatile CountDownLatch started, finish;
        AtomicInteger running = new AtomicInteger();
        AtomicInteger releases = new AtomicInteger();
        public String generate(List<LocalChatSession.Turn> history, String q, BooleanSupplier cancelled, Consumer<String> preview) throws Exception {
            require(running.incrementAndGet()==1);
            try {
                if(q.startsWith("cancel")) {
                    preview.accept("donotshow");
                    CountDownLatch exit=finish;
                    started.countDown();
                    require(exit.await(4,TimeUnit.SECONDS));
                    require(cancelled.getAsBoolean());
                    preview.accept("afterstop");
                } else {
                    for (LocalChatSession.Turn t : history) require(!t.question.startsWith("cancel"));
                    preview.accept("preview");
                }
                return "final-" + q;
            } finally { running.decrementAndGet(); }
        }
        public void release(){ require(running.get()==0); releases.incrementAndGet(); }
    }
    static void check() throws Exception {
        Thread ui=Thread.currentThread();
        Queue<Runnable> events=new ConcurrentLinkedQueue<>();
        List<String> output=new ArrayList<>();
        Fake model=new Fake();
        LocalChatSession.Listener callbacks=new LocalChatSession.Listener(){
            public void preview(String s){require(ui==Thread.currentThread());output.add(s);}
            public void failure(String q,String msg){require(ui==Thread.currentThread());output.add("stopped");}
            public void success(String s){require(ui==Thread.currentThread());output.add(s);}
        };
        LocalChatSession s=new LocalChatSession(model,LocalInference.WORKER,events::add,callbacks);
        for(int i=0; i<200; i++){
            output.clear();
            model.started=new CountDownLatch(1);
            CountDownLatch finish=new CountDownLatch(1);model.finish=finish;
            require(s.send("cancel"+i));
            require(model.started.await(4,TimeUnit.SECONDS));
            require(LocalInference.busy());
            if(i%2==0)s.suspend();else s.stop();
            require(!s.busy());
            require(s.send("keep"+i));
            finish.countDown();
            CountDownLatch fence=new CountDownLatch(1);
            LocalInference.WORKER.execute(fence::countDown);
            require(fence.await(4,TimeUnit.SECONDS));
            Runnable run;
            while((run=events.poll())!=null)run.run();
            require(output.equals(List.of("stopped","preview","final-keep"+i)));
        }
        s.close();
        CountDownLatch fence=new CountDownLatch(1);LocalInference.WORKER.execute(fence::countDown);
        require(fence.await(4,TimeUnit.SECONDS));
        require(model.releases.get()==101);
        System.out.println("PASS 200 concurrent cancellation/retry cycles on production LocalInference.WORKER with deterministic fake backend");
    }
    public static void main(String[] args){
        try {check();System.exit(0);} catch(Throwable t) {t.printStackTrace();System.exit(1);}
    }
}
