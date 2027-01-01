package com.mark.screenlingo;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

public final class CaptureModeSmoke {
    public static void main(String[] args) {
        for (boolean screen : new boolean[]{false, true}) {
            for (boolean voice : new boolean[]{false, true}) {
                Map<String, Object> stored = new HashMap<>();
                stored.put("screen_enabled", screen);
                stored.put("voice_enabled", voice);
                SharedPreferences prefs = preferences(stored);
                CaptureMode expected = voice ? (screen ? CaptureMode.COMBINED : CaptureMode.VOICE) : CaptureMode.SCREEN;
                require(CaptureMode.selected(prefs) == expected);
                require(stored.size() == 1 && stored.get(CaptureMode.PREF).equals(expected.name()));
                require(CaptureMode.selected(preferences(stored)) == expected);
                for (boolean mic : new boolean[]{false, true}) {
                    stored.put(CaptureMode.AUDIO_SOURCE, mic);
                    CapturePlan plan = expected.plan(prefs);
                    require(plan.screen == expected.screen && plan.voice == expected.voice);
                    require(plan.microphone == (expected.voice && mic));
                    require(plan.needsProjection() == (expected != CaptureMode.VOICE || !mic));
                    require(expected.requestKey(plan).endsWith(":mic") == (expected.voice && mic));
                }
                CaptureMode.save(prefs, CaptureMode.VOICE);
                require(CaptureMode.selected(preferences(stored)) == CaptureMode.VOICE);
            }
        }
        System.out.println("PASS legacy mode migration, persistence and screen/playback/microphone permission plans");
    }

    private static SharedPreferences preferences(Map<String, Object> values) {
        return (SharedPreferences) Proxy.newProxyInstance(CaptureModeSmoke.class.getClassLoader(),
                new Class<?>[]{SharedPreferences.class}, (proxy, method, args) -> switch (method.getName()) {
                    case "getString", "getBoolean" -> values.getOrDefault(args[0], args[1]);
                    case "edit" -> Proxy.newProxyInstance(CaptureModeSmoke.class.getClassLoader(),
                            new Class<?>[]{SharedPreferences.Editor.class}, (editor, edit, fields) -> switch (edit.getName()) {
                                case "putString" -> { values.put((String) fields[0], fields[1]); yield editor; }
                                case "remove" -> { values.remove(fields[0]); yield editor; }
                                case "apply" -> null;
                                default -> throw new AssertionError(edit.getName());
                            });
                    default -> throw new AssertionError(method.getName());
                });
    }

    private static void require(boolean passed) {
        if (!passed) throw new AssertionError();
    }
}
