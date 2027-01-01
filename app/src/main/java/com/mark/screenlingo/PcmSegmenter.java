package com.mark.screenlingo;

import java.util.Arrays;

/** Energy-gated segmentation at 16 kHz with 250 ms pre-roll and bounded inference inputs. */
final class PcmSegmenter {
    private static final int MAX_SAMPLES = 8 * 16000;
    private static final int TRAILING_SILENCE = 8000;
    private static final int MIN_VOICE = 3200;
    private final float[] segment = new float[MAX_SAMPLES + 2000];
    private final short[] previous = new short[4000];
    private int previousSize, length, quiet, voiced;

    float[] accept(short[] pcm, int count) {
        if (count <= 0 || count > 2000 || count > pcm.length) {
            throw new IllegalArgumentException("Invalid PCM frame");
        }
        long squareSum = 0;
        for (int i = 0; i < count; i++) squareSum += (long) pcm[i] * pcm[i];
        boolean speech = squareSum >= 180L * 180 * count;
        if (length == 0 && !speech) {
            int kept = Math.min(previousSize, previous.length - count);
            System.arraycopy(previous, previousSize - kept, previous, 0, kept);
            System.arraycopy(pcm, 0, previous, kept, count);
            previousSize = kept + count;
            return null;
        }
        if (length == 0) {
            append(previous, previousSize);
            previousSize = 0;
        }
        append(pcm, count);
        if (speech) voiced += count;
        quiet = speech ? 0 : quiet + count;
        if (quiet < TRAILING_SILENCE && length < MAX_SAMPLES) return null;
        float[] result = voiced >= MIN_VOICE ? Arrays.copyOf(segment, length) : null;
        previousSize = Math.min(quiet, previous.length);
        for (int i = 0; i < previousSize; i++) {
            previous[i] = (short) (segment[length - previousSize + i] * 32768);
        }
        length = quiet = voiced = 0;
        return result;
    }

    private void append(short[] source, int count) {
        for (int i = 0; i < count; i++) segment[length++] = source[i] / 32768f;
    }
}
