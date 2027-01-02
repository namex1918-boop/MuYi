package com.mark.screenlingo;

import java.util.concurrent.ConcurrentHashMap;

/** Last known runtime metrics for a model; unavailable values remain -1. */
final class LocalModelRuntime {
    static final class Report {
        volatile String state = "空闲", endReason = "";
        volatile long startedAt = -1, firstTokenMs = -1, totalMs = -1;
        volatile long generatedTokens = -1;
        volatile double tokensPerSecond = -1;
        volatile String error = "";
    }
    private static final ConcurrentHashMap<String, Report> REPORTS = new ConcurrentHashMap<>();
    static Report forFile(java.io.File file) {
        String key = file == null ? "" : file.getAbsolutePath();
        return REPORTS.computeIfAbsent(key, ignored -> new Report());
    }
    private LocalModelRuntime() {}
}
