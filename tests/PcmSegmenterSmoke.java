package com.mark.screenlingo;

import java.util.Arrays;

public final class PcmSegmenterSmoke {
    public static void main(String[] args) {
        short[] silence = new short[2000];
        short[] speech = new short[2000];
        Arrays.fill(speech, (short) 500);
        PcmSegmenter segmenter = new PcmSegmenter();
        for (int i = 0; i < 100; i++) require(segmenter.accept(silence, 2000) == null);
        require(segmenter.accept(speech, 2000) == null);
        for (int i = 0; i < 4; i++) require(segmenter.accept(silence, 2000) == null);
        require(segmenter.accept(speech, 2000) == null);
        require(segmenter.accept(speech, 2000) == null);
        for (int i = 0; i < 3; i++) require(segmenter.accept(silence, 2000) == null);
        float[] segment = segmenter.accept(silence, 2000);
        require(segment != null && segment.length == 16000);
        require(segment[0] == 0 && segment[4000] == 500 / 32768f);
        segmenter = new PcmSegmenter();
        for (int i = 0; i < 63; i++) require(segmenter.accept(speech, 2000) == null);
        require(segmenter.accept(speech, 2000).length == 128000);
        System.out.println("PASS silent input, isolated burst, pre-roll, trailing silence and segment size bounds");
    }

    private static void require(boolean condition) {
        if (!condition) throw new AssertionError();
    }
}
