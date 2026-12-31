package com.mark.screenlingo;

/** Receives completed clicks, timed using the device's monotonic uptime. */
final class FiveTapGate {
    private static final long MAX_GAP_MS = 500;
    private long last;
    private int count;

    boolean tap(long now) {
        if (now < last || now - last > MAX_GAP_MS) reset();
        last = now;
        if (++count != 5) return false;
        reset();
        return true;
    }

    void reset() {
        last = 0;
        count = 0;
    }
}
