package com.mark.screenlingo;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/** Versioned, bounded history for built-in benchmark questions. Use a file in private storage. */
final class BenchHistory {
    static final int MAX_RUNS = 30;
    private static final int MAGIC = 0x4d594245; // MYBE
    private static final int VERSION = 2;
    private static final int MAX_TRIALS = 18;
    private static final int MAX_MARKS = 8;
    private static final int MAX_MARK_STATUS = 64;
    private static final int MAX_LABEL = 1024;
    private static final int MAX_DETAIL = 4096;
    private static final int MAX_RAW = 16_000;
    private static final long MAX_FILE_BYTES = 30L * 1024 * 1024;

    static final class Run {
        String id = "", modelId = "", modelLabel = "", modelFingerprint = "";
        String quantization = "", suite = "", status = "", config = "";
        boolean stable;
        long dateMs, elapsedMs, loadMs, gapMs, thermalMs;
        int maxThermal = -1;
        final List<Trial> trials = new ArrayList<>();
    }

    static final class Trial {
        int round, index, inputTokens = -1;
        String raw = "", error = "";
        String anomaly = "";
        long durationMs = -1, firstTextMs = -1, firstAnswerMs = -1;
        double charsPerSecond = -1;
        final List<Mark> marks = new ArrayList<>();
    }

    static final class Mark {
        String status = "", reason = "";
        int autoLevel = -1, manualLevel = -1;
    }

    private BenchHistory() {}

    /** Keeps caller order. Put newest runs first; only the first MAX_RUNS are saved. */
    static void save(File file, List<Run> runs) throws IOException {
        File destination = file.getAbsoluteFile();
        File temporary = File.createTempFile("muyi-bench-", ".tmp", destination.getParentFile());
        try {
            try (FileOutputStream stream = new FileOutputStream(temporary);
                 DataOutputStream out = new DataOutputStream(new BufferedOutputStream(stream))) {
                int count = Math.min(runs.size(), MAX_RUNS);
                out.writeInt(MAGIC);
                out.writeInt(VERSION);
                out.writeInt(count);
                for (int i = 0; i < count; i++) writeRun(out, runs.get(i));
                out.flush();
                stream.getFD().sync();
            }
            if (temporary.length() > MAX_FILE_BYTES) throw new IOException("Benchmark history is too large");
            try {
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary.toPath(), destination.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            temporary.delete();
        }
    }

    static List<Run> load(File file) throws IOException {
        List<Run> runs = new ArrayList<>();
        if (!file.exists()) return runs;
        if (file.length() > MAX_FILE_BYTES) throw new IOException("Benchmark history is too large");
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            if (in.readInt() != MAGIC) throw new IOException("Unsupported benchmark history");
            int version = in.readInt();
            if (version < 1 || version > VERSION) throw new IOException("Unsupported benchmark history");
            int count = bounded(in.readInt(), MAX_RUNS);
            for (int i = 0; i < count; i++) runs.add(readRun(in, version));
            if (in.read() != -1) throw new IOException("Unexpected benchmark data");
        }
        return runs;
    }

    private static void writeRun(DataOutputStream out, Run run) throws IOException {
        writeText(out, run.id, MAX_LABEL);
        writeText(out, run.modelId, MAX_LABEL);
        writeText(out, run.modelLabel, MAX_LABEL);
        writeText(out, run.modelFingerprint, MAX_LABEL);
        writeText(out, run.quantization, MAX_LABEL);
        writeText(out, run.suite, MAX_LABEL);
        writeText(out, run.status, MAX_LABEL);
        writeText(out, run.config, MAX_DETAIL);
        out.writeBoolean(run.stable);
        out.writeLong(run.dateMs);
        out.writeLong(run.elapsedMs);
        out.writeLong(run.loadMs);
        out.writeLong(run.gapMs);
        out.writeLong(run.thermalMs);
        out.writeInt(run.maxThermal);
        out.writeInt(bounded(run.trials.size(), MAX_TRIALS));
        for (Trial trial : run.trials) writeTrial(out, trial);
    }

    private static Run readRun(DataInputStream in, int version) throws IOException {
        Run run = new Run();
        run.id = readText(in, MAX_LABEL);
        run.modelId = readText(in, MAX_LABEL);
        run.modelLabel = readText(in, MAX_LABEL);
        run.modelFingerprint = readText(in, MAX_LABEL);
        run.quantization = readText(in, MAX_LABEL);
        run.suite = readText(in, MAX_LABEL);
        run.status = readText(in, MAX_LABEL);
        run.config = readText(in, MAX_DETAIL);
        run.stable = in.readBoolean();
        run.dateMs = in.readLong();
        run.elapsedMs = in.readLong();
        run.loadMs = in.readLong();
        run.gapMs = in.readLong();
        run.thermalMs = in.readLong();
        run.maxThermal = in.readInt();
        int count = bounded(in.readInt(), MAX_TRIALS);
        for (int i = 0; i < count; i++) run.trials.add(readTrial(in, version));
        return run;
    }

    private static void writeTrial(DataOutputStream out, Trial trial) throws IOException {
        out.writeInt(trial.round);
        out.writeInt(trial.index);
        out.writeInt(trial.inputTokens);
        writeText(out, trial.raw, MAX_RAW);
        writeText(out, trial.error, MAX_LABEL);
        writeText(out, trial.anomaly, MAX_LABEL);
        out.writeLong(trial.durationMs);
        out.writeLong(trial.firstTextMs);
        out.writeLong(trial.firstAnswerMs);
        out.writeDouble(rate(trial.charsPerSecond));
        out.writeInt(bounded(trial.marks.size(), MAX_MARKS));
        for (Mark mark : trial.marks) {
            writeText(out, mark.status, MAX_MARK_STATUS);
            writeText(out, mark.reason, MAX_LABEL);
            out.writeInt(level(mark.autoLevel));
            out.writeInt(level(mark.manualLevel));
        }
    }

    private static Trial readTrial(DataInputStream in, int version) throws IOException {
        Trial trial = new Trial();
        trial.round = in.readInt();
        trial.index = in.readInt();
        trial.inputTokens = in.readInt();
        trial.raw = readText(in, MAX_RAW);
        trial.error = readText(in, MAX_LABEL);
        if (version >= 2) trial.anomaly = readText(in, MAX_LABEL);
        trial.durationMs = in.readLong();
        trial.firstTextMs = in.readLong();
        trial.firstAnswerMs = in.readLong();
        trial.charsPerSecond = rate(in.readDouble());
        int count = bounded(in.readInt(), MAX_MARKS);
        for (int i = 0; i < count; i++) {
            Mark mark = new Mark();
            mark.status = readText(in, MAX_MARK_STATUS);
            mark.reason = readText(in, MAX_LABEL);
            mark.autoLevel = level(in.readInt());
            mark.manualLevel = level(in.readInt());
            trial.marks.add(mark);
        }
        return trial;
    }

    // Keep exact UTF-16 code units, including malformed model output that needs inspection.
    private static void writeText(DataOutputStream out, String value, int max) throws IOException {
        if (value == null) value = "";
        out.writeInt(bounded(value.length(), max));
        out.writeChars(value);
    }

    private static String readText(DataInputStream in, int max) throws IOException {
        char[] text = new char[bounded(in.readInt(), max)];
        for (int i = 0; i < text.length; i++) text[i] = in.readChar();
        return new String(text);
    }

    private static int bounded(int value, int max) throws IOException {
        if (value < 0 || value > max) throw new IOException("Invalid benchmark data length");
        return value;
    }

    private static int level(int value) throws IOException {
        if (value < -1 || value > 2) throw new IOException("Invalid benchmark score");
        return value;
    }

    private static double rate(double value) throws IOException {
        if (!Double.isFinite(value) || (value < 0 && value != -1)) throw new IOException("Invalid benchmark rate");
        return value;
    }
}
