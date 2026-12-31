package com.mark.screenlingo;

import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Serializes native loads, inference and teardown across chat, testing and translation. */
final class LocalInference {
    private static final ExecutorService QUEUE =
            Executors.newSingleThreadExecutor(r -> new Thread(r, "muyi-local-model"));
    private static final AtomicInteger pending = new AtomicInteger();

    static final Executor WORKER = job -> {
        pending.incrementAndGet();
        QUEUE.execute(() -> {
            try {
                job.run();
            } finally {
                pending.decrementAndGet();
            }
        });
    };

    static boolean busy() { return pending.get() != 0; }
    private LocalInference() {}
}
