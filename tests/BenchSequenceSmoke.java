package com.mark.screenlingo;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;

public final class BenchSequenceSmoke {
    private static final class Trace implements BenchSequence.Steps {
        final List<String> events = new ArrayList<>();
        int failPreflight = -1;
        int cancelAt = -1;
        int generated;
        public void preflight(int question) {
            events.add("check:" + question);
            if (question == failPreflight) throw new IllegalStateException();
        }
        public void before(int round, int question) {
            if (generated == cancelAt) throw new CancellationException();
            events.add("gate:" + round + ":" + question);
        }
        public void generate(int round, int question) {
            events.add("run:" + round + ":" + question);
            generated++;
        }
    }

    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    public static void main(String[] args) throws Exception {
        for (boolean stable : new boolean[]{false, true}) {
            Trace trace = new Trace();
            BenchSequence.run(6, stable, trace);
            int count = stable ? 18 : 6;
            check(trace.generated == count);
            for (int i = 0; i < 6; i++) check(trace.events.get(i).equals("check:" + i));
            for (int i = 0; i < count; i++) {
                String step = (i / 6) + ":" + (i % 6);
                check(trace.events.get(6 + i * 2).equals("gate:" + step));
                check(trace.events.get(7 + i * 2).equals("run:" + step));
            }
        }
        Trace bad = new Trace();
        bad.failPreflight = 4;
        try { BenchSequence.run(6, true, bad); throw new AssertionError(); }
        catch (IllegalStateException expected) { check(bad.generated == 0); }
        Trace cancelled = new Trace();
        cancelled.cancelAt = 6;
        try { BenchSequence.run(6, true, cancelled); throw new AssertionError(); }
        catch (CancellationException expected) { check(cancelled.generated == 6); }
        System.out.println("PASS whole-suite preflight, 6/18 ordered steps and cancellation gate");
    }
}
