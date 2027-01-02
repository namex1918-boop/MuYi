package com.mark.screenlingo;

import java.io.File;

/** Pure routing regression: external .litertlm files never fall through to MediaPipe. */
public final class LocalModelFormatSmoke {
    public static void main(String[] args) {
        check(LocalModelFormat.detect(new File("gemma.task")) == LocalModelFormat.Kind.MEDIAPIPE_TASK,
                "task routing");
        check(LocalModelFormat.detect(new File("gemma.litertlm")) == LocalModelFormat.Kind.LITERT_LM,
                "litertlm routing");
        check(LocalModelFormat.extension("GEMMA.LITERTLM").equals(".litertlm"), "extension");
        check(LocalModelFormat.detect(new File("model.gguf")) == LocalModelFormat.Kind.UNKNOWN, "unknown");
        System.out.println("PASS local model format routing (.task/.litertlm/unknown)");
    }
    private static void check(boolean ok, String name) { if (!ok) throw new AssertionError(name); }
}
