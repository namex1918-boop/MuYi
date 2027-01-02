package com.mark.screenlingo;

import java.io.File;

/** File-format routing. Model weights are always external files, never APK assets. */
final class LocalModelFormat {
    enum Kind { MEDIAPIPE_TASK, LITERT_LM, UNKNOWN }
    static Kind detect(File file) {
        if (file == null) return Kind.UNKNOWN;
        String n = file.getName().toLowerCase(java.util.Locale.ROOT);
        if (n.endsWith(".task")) return Kind.MEDIAPIPE_TASK;
        if (n.endsWith(".litertlm")) return Kind.LITERT_LM;
        return Kind.UNKNOWN;
    }
    static boolean isLiteRt(File file) { return detect(file) == Kind.LITERT_LM; }
    static String extension(String name) {
        return name != null && name.toLowerCase(java.util.Locale.ROOT).endsWith(".litertlm") ? ".litertlm" : ".task";
    }
    private LocalModelFormat() {}
}
