package com.mark.screenlingo;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

/** Detects only strong three-fold repetition in the accumulated stream. */
final class BenchRepeatDetector {
    private static final int MIN_REPEAT_LENGTH = 8;
    private static final int MAX_REPEAT_LENGTH = 96;
    private final StringBuilder all = new StringBuilder();
    private final List<String> lines = new ArrayList<>();
    private boolean triggered;

    boolean append(String chunk) {
        if (triggered || chunk == null || chunk.isEmpty()) return triggered;
        all.append(chunk);
        String normalized = Normalizer.normalize(all, Normalizer.Form.NFKC).toString();
        if (repeatedLines(normalized) || repeatedSentences(normalized) || repeatedTail(normalized)) triggered = true;
        return triggered;
    }

    boolean triggered() { return triggered; }

    private boolean repeatedLines(String text) {
        String[] current = text.split("\\r?\\n", -1);
        lines.clear();
        for (String line : current) {
            String clean = compact(line);
            if (clean.length() >= MIN_REPEAT_LENGTH && !ignoredListLine(line)) lines.add(clean);
        }
        for (int i = 2; i < lines.size(); i++) {
            if (lines.get(i).equals(lines.get(i - 1)) && lines.get(i).equals(lines.get(i - 2))) return true;
        }
        return false;
    }

    private boolean repeatedSentences(String text) {
        String[] current = text.split("(?<=[。！？!?；;])\\s+|\\r?\\n+");
        String previous = "";
        int repeats = 0;
        for (String sentence : current) {
            String clean = compact(sentence);
            if (clean.length() < MIN_REPEAT_LENGTH) continue;
            if (clean.equals(previous)) repeats++; else repeats = 1;
            previous = clean;
            if (repeats >= 3) return true;
        }
        return false;
    }

    private boolean repeatedTail(String text) {
        String compact = compact(text);
        int max = Math.min(MAX_REPEAT_LENGTH, compact.length() / 3);
        for (int length = MIN_REPEAT_LENGTH; length <= max; length++) {
            int end = compact.length();
            String part = compact.substring(end - length, end);
            if (part.length() < MIN_REPEAT_LENGTH || part.chars().allMatch(Character::isWhitespace)) continue;
            int start = end - length * 3;
            if (start >= 0 && compact.substring(start, start + length).equals(part)
                    && compact.substring(start + length, start + length * 2).equals(part)) return true;
        }
        return false;
    }

    private static boolean ignoredListLine(String line) {
        return line.trim().matches("^(?:[-*+•]|[0-9一二三四五六七八九]+[.、)）]).*");
    }

    private static String compact(String value) {
        return value.replaceAll("[\\p{Z}\\s]+", "").trim();
    }
}
