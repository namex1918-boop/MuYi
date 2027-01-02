package com.mark.screenlingo;

import java.util.Locale;

/** Compatibility hints are opt-in and limited to model families with a documented control token. */
final class LocalModelProfile {
    final String family;
    final boolean noThinkSupported;
    private LocalModelProfile(String name, boolean supported) { family=name; noThinkSupported=supported; }

    static LocalModelProfile fromLabel(String label) {
        String value = label == null ? "" : label.toLowerCase(Locale.ROOT);
        // Qwen3 documents /no_think in its native chat template. Do not apply it to other families.
        if (value.contains("qwen3")) return new LocalModelProfile("Qwen3", true);
        if (value.contains("gemma")) return new LocalModelProfile("Gemma", false);
        return new LocalModelProfile("未知模型", false);
    }

    String userPrompt(String prompt) {
        return noThinkSupported ? prompt + "\n/no_think" : prompt;
    }
}
