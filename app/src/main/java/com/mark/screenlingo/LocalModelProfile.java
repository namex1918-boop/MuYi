package com.mark.screenlingo;

import java.util.Locale;

/** Compatibility hints are opt-in and limited to model families with a documented control token. */
final class LocalModelProfile {
    final String family;
    final boolean noThinkSupported;
    private LocalModelProfile(String name, boolean supported) { family=name; noThinkSupported=supported; }

    static LocalModelProfile fromLabel(String label) {
        String value = label == null ? "" : label.toLowerCase(Locale.ROOT);
        // MediaPipe 0.10.27 exposes no enable_thinking/extra-context option. Qwen3's
        // canonical template uses enable_thinking=false, not a user-visible /no_think command;
        // therefore this runtime must not pretend that thinking can be disabled.
        if (value.contains("qwen3")) return new LocalModelProfile("Qwen3", false);
        if (value.contains("gemma")) return new LocalModelProfile("Gemma", false);
        return new LocalModelProfile("未知模型", false);
    }

    String userPrompt(String prompt) {
        return prompt;
    }
}
