package com.mark.screenlingo;

import android.content.SharedPreferences;

/** The persisted mode. A capture plan is a snapshot of its permission requirements. */
enum CaptureMode {
    SCREEN("屏幕翻译", "开始屏幕翻译", true, false),
    VOICE("纯语音翻译", "开始语音翻译", false, true),
    COMBINED("综合翻译", "开始综合翻译", true, true);

    static final String PREF = "capture_mode";
    static final String AUDIO_SOURCE = "audio_microphone";
    static final String START_REQUEST = "capture_request";
    final String label, startLabel;
    final boolean screen, voice;

    CaptureMode(String label, String startLabel, boolean screen, boolean voice) {
        this.label = label;
        this.startLabel = startLabel;
        this.screen = screen;
        this.voice = voice;
    }

    static CaptureMode selected(SharedPreferences prefs) {
        String saved = prefs.getString(PREF, null);
        if (saved != null) {
            for (CaptureMode mode : values()) if (mode.name().equals(saved)) return mode;
        }
        boolean screen = prefs.getBoolean("screen_enabled", true);
        // Versions before this migration used this flag to exclude an old voice setting.
        boolean voice = prefs.getBoolean("migrated_v13", true) && prefs.getBoolean("voice_enabled", false);
        CaptureMode migrated = voice ? (screen ? COMBINED : VOICE) : SCREEN;
        save(prefs, migrated);
        return migrated;
    }

    static void save(SharedPreferences prefs, CaptureMode mode) {
        prefs.edit().putString(PREF, mode.name()).remove("screen_enabled").remove("voice_enabled")
                .remove("migrated_v13").apply();
    }

    CapturePlan plan(SharedPreferences prefs) {
        return new CapturePlan(screen, voice, prefs.getBoolean(AUDIO_SOURCE, false));
    }

    String requestKey(CapturePlan plan) {
        return name() + (plan.microphone ? ":mic" : "");
    }
}
