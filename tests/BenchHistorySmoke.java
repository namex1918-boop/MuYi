package com.mark.screenlingo;

import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Exercises the private benchmark store without the Android runtime. */
public final class BenchHistorySmoke {
    private interface IoAction { void run() throws IOException; }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void rejected(IoAction action) throws IOException {
        try {
            action.run();
        } catch (IOException expected) {
            return;
        }
        throw new AssertionError("Invalid history was accepted");
    }

    public static void main(String[] args) throws IOException {
        Path directory = Files.createTempDirectory("muyi-bench-history");
        Path path = directory.resolve("history.bin");
        try {
            check(BenchHistory.load(path.toFile()).isEmpty(), "New history should be empty");
            BenchHistory.Run original = new BenchHistory.Run();
            original.id = "run-1";
            original.modelId = "model-1";
            original.modelLabel = "本地模型😀";
            original.modelFingerprint = "file-identity";
            original.quantization = "Q4";
            original.suite = "suite-1";
            original.status = "complete";
            original.config = "context=1024";
            original.stable = true;
            original.dateMs = 123_456;
            original.elapsedMs = 7000;
            original.loadMs = 700;
            original.gapMs = 4000;
            original.thermalMs = 200;
            original.maxThermal = 3;

            for (int i = 0; i < 18; i++) {
                BenchHistory.Trial trial = new BenchHistory.Trial();
                trial.round = i / 6;
                trial.index = i % 6;
                trial.raw = "第一行\nraw\u0000\ud800😀";
                trial.error = "评测提示";
                trial.inputTokens = 39;
                trial.durationMs = 400;
                trial.firstTextMs = 80;
                trial.firstAnswerMs = 120;
                trial.charsPerSecond = 4.75;
                for (int index = 0; index < 7; index++) {
                    BenchHistory.Mark mark = new BenchHistory.Mark();
                    mark.status = "rule-result";
                    mark.reason = "原始评分依据 " + index;
                    mark.autoLevel = index % 3;
                    trial.marks.add(mark);
                }
                original.trials.add(trial);
            }

            BenchHistory.save(path.toFile(), List.of(original));
            BenchHistory.Run loaded = BenchHistory.load(path.toFile()).get(0);
            check(loaded.id.equals(original.id) && loaded.modelId.equals(original.modelId)
                    && loaded.modelLabel.equals(original.modelLabel) && loaded.suite.equals(original.suite)
                    && loaded.modelFingerprint.equals(original.modelFingerprint) && loaded.config.equals(original.config)
                    && loaded.quantization.equals(original.quantization) && loaded.status.equals(original.status), "Run metadata");
            check(loaded.stable && loaded.dateMs == 123_456 && loaded.elapsedMs == 7000 && loaded.loadMs == 700
                    && loaded.gapMs == 4000 && loaded.thermalMs == 200 && loaded.maxThermal == 3, "Run measurements");
            check(loaded.trials.size() == 18, "Stable mode should keep all 18 trials");
            BenchHistory.Trial last = loaded.trials.get(17);
            check(last.round == 2 && last.index == 5 && last.inputTokens == 39 && last.durationMs == 400
                    && last.firstTextMs == 80 && last.firstAnswerMs == 120 && last.charsPerSecond == 4.75, "Trial measurements");
            check(last.raw.equals(original.trials.get(17).raw) && last.error.equals("评测提示"), "Raw text changed");
            check(last.marks.size() == 7 && last.marks.get(6).reason.equals("原始评分依据 6"), "All rules should be retained");
            check(last.marks.get(0).manualLevel == -1 && last.marks.get(2).manualLevel == -1, "Manual scores should start unset");

            last.marks.get(0).manualLevel = 2;
            last.marks.get(1).manualLevel = 1;
            last.marks.get(2).manualLevel = 0;
            BenchHistory.save(path.toFile(), List.of(loaded));
            var persistedMarks = BenchHistory.load(path.toFile()).get(0).trials.get(17).marks;
            for (int i = 0; i <= 2; i++) {
                BenchHistory.Mark mark = persistedMarks.get(i);
                check(mark.autoLevel == i && mark.manualLevel == 2 - i && mark.status.equals("rule-result")
                        && mark.reason.equals("原始评分依据 " + i), "Manual grading overwrote original score");
            }
            byte[] valid = Files.readAllBytes(path);
            last.marks.get(0).manualLevel = 3;
            rejected(() -> BenchHistory.save(path.toFile(), List.of(loaded)));
            check(Arrays.equals(valid, Files.readAllBytes(path)), "A failed save replaced the previous history");
            Files.write(path, Arrays.copyOf(valid, valid.length - 1));
            rejected(() -> BenchHistory.load(path.toFile()));
            try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(path))) {
                out.writeInt(0x4d594245);
                out.writeInt(1);
                out.writeInt(Integer.MAX_VALUE);
            }
            rejected(() -> BenchHistory.load(path.toFile()));

            List<BenchHistory.Run> capped = new ArrayList<>();
            for (int i = 0; i <= BenchHistory.MAX_RUNS; i++) {
                BenchHistory.Run run = new BenchHistory.Run();
                run.id = "position-" + i;
                capped.add(run);
            }
            BenchHistory.save(path.toFile(), capped);
            List<BenchHistory.Run> bounded = BenchHistory.load(path.toFile());
            check(bounded.size() == BenchHistory.MAX_RUNS && bounded.get(0).id.equals("position-0")
                    && bounded.get(BenchHistory.MAX_RUNS - 1).id.equals("position-" + (BenchHistory.MAX_RUNS - 1)), "Capacity or order");
            check(bounded.get(0).modelFingerprint.isEmpty() && bounded.get(0).config.isEmpty()
                    && bounded.get(0).maxThermal == -1, "Missing metadata should stay unknown");
            System.out.println("PASS benchmark history round-trip, manual scoring, atomic save, corruption and bounds");
        } finally {
            Files.deleteIfExists(path);
            Files.deleteIfExists(directory);
        }
    }
}
