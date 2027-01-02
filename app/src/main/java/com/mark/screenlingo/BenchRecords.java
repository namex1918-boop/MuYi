package com.mark.screenlingo;

import android.os.Handler;
import android.os.Looper;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Serializes private history reads, writes and review edits across Activity recreation. */
final class BenchRecords {
    interface Reply { void complete(List<BenchHistory.Run> runs, String error); }
    private interface Operation { boolean apply(List<BenchHistory.Run> runs) throws IOException; }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int KEEP = BenchHistory.MAX_RUNS;

    static void read(File file, Reply reply) { submit(file, runs -> false, reply); }

    static void add(File file, BenchHistory.Run run, Reply reply) {
        submit(file, runs -> {
            runs.removeIf(old -> old.id.equals(run.id));
            runs.add(0, run);
            if (runs.size() > KEEP) runs.subList(KEEP, runs.size()).clear();
            return true;
        }, reply);
    }

    static void review(File file, String id, int round, int index, int mark, int level, Reply reply) {
        submit(file, runs -> {
            for (BenchHistory.Run run : runs) {
                if (!run.id.equals(id)) continue;
                for (BenchHistory.Trial trial : run.trials) {
                    if (trial.round == round && trial.index == index && mark >= 0 && mark < trial.marks.size()) {
                        trial.marks.get(mark).manualLevel = level;
                        return true;
                    }
                }
            }
            throw new IOException("Review record is missing");
        }, reply);
    }

    private static void submit(File file, Operation operation, Reply reply) {
        IO.execute(() -> {
            try {
                List<BenchHistory.Run> runs = new ArrayList<>(BenchHistory.load(file));
                if (operation.apply(runs)) BenchHistory.save(file, runs);
                MAIN.post(() -> reply.complete(runs, null));
            } catch (IOException | RuntimeException error) {
                MAIN.post(() -> reply.complete(null, "评测历史读写失败，请检查设备存储。"));
            } catch (OutOfMemoryError error) {
                MAIN.post(() -> reply.complete(null, "内存不足，无法读写评测历史。"));
            }
        });
    }

    private BenchRecords() {}
}
