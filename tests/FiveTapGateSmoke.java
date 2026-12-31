package com.mark.screenlingo;

public class FiveTapGateSmoke {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    public static void main(String[] args) {
        FiveTapGate gate = new FiveTapGate();
        for (int i = 0; i < 4; i++) check(!gate.tap(100 * i));
        check(gate.tap(400));
        check(!gate.tap(410));
        gate.reset();
        for (int i = 0; i < 4; i++) check(!gate.tap(1_000 + 500 * i));
        check(gate.tap(3_000)); // Exactly 2 seconds total.
        for (int i = 0; i < 4; i++) check(!gate.tap(4_000 + 120 * i));
        check(!gate.tap(4_861)); // A gap of 501 ms starts over.
        for (int i = 0; i < 3; i++) check(!gate.tap(4_900 + 50 * i));
        gate.reset(); // Another button, background, or page transition.
        check(!gate.tap(5_050));
        for (int i = 0; i < 4; i++) check(!gate.tap(5 + 100 * i)); // Clock reset.
        check(gate.tap(405));
        System.out.println("PASS five clicks, consumed trigger, timing boundary, interruption and clock reset");
    }
}
