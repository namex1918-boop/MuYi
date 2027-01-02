package com.mark.screenlingo;

public final class BenchRepeatDetectorSmoke {
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); }

    public static void main(String[] args) {
        BenchRepeatDetector lines = new BenchRepeatDetector();
        check(!lines.append("2024年12月15日"), "Two-fold output must not stop");
        check(!lines.append("（2楼）\n2024年12月15日"), "Two lines must not stop");
        check(lines.append("（2楼）\n2024年12月15日（2楼）\n2024年12月15日（2楼）"), "Three repeated lines should stop");

        BenchRepeatDetector chunks = new BenchRepeatDetector();
        check(!chunks.append("同一句话重复一次"), "First chunk");
        check(!chunks.append("同一句话重复一次"), "Two chunks must not trigger early");
        check(chunks.append("同一句话重复一次"), "Periodic text across chunks should stop");

        BenchRepeatDetector list = new BenchRepeatDetector();
        check(!list.append("- 选项一\n- 选项二\n- 选项三\n"), "Normal list should not stop");
        BenchRepeatDetector sentences = new BenchRepeatDetector();
        check(!sentences.append("第一句。第二句。"), "Distinct sentences");
        check(sentences.append("这是一句重复文本。这是一句重复文本。这是一句重复文本。"), "Repeated sentences should stop");
        System.out.println("PASS cross-chunk repetition threshold and normal-list guard");
    }
}
