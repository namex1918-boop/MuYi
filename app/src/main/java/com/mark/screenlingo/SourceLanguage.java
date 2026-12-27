package com.mark.screenlingo;

import android.content.SharedPreferences;
import com.google.mlkit.nl.translate.TranslateLanguage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

/** Stable preference indices: preserve existing Japanese as the default. */
enum SourceLanguage {
    JAPANESE("日语", "日文", TranslateLanguage.JAPANESE, "明日はきっといい日になる。"),
    ENGLISH("英语", "英文", TranslateLanguage.ENGLISH, "Tomorrow will surely be a good day."),
    GERMAN("德语", "德文", TranslateLanguage.GERMAN, "Morgen wird bestimmt ein schöner Tag.");

    static final String PREF = "source_language";
    final String nameChinese, scriptChinese, mlCode, preview;
    SourceLanguage(String nameChinese, String scriptChinese, String mlCode, String preview) {
        this.nameChinese = nameChinese;
        this.scriptChinese = scriptChinese;
        this.mlCode = mlCode;
        this.preview = preview;
    }

    static SourceLanguage selected(SharedPreferences prefs) {
        int i = prefs.getInt(PREF, 0);
        return values()[Math.max(0, Math.min(values().length - 1, i))];
    }

    TextRecognizer newRecognizer() {
        return this == JAPANESE
                ? TextRecognition.getClient(new JapaneseTextRecognizerOptions.Builder().build())
                : TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
    }

    boolean matchesScript(String text) {
        for (int i = 0; i < text.length();) {
            int c = text.codePointAt(i);
            if (this == JAPANESE) {
                if ((c >= 0x3040 && c <= 0x30ff) || (c >= 0x3400 && c <= 0x9fff)
                        || (c >= 0xff66 && c <= 0xff9f) || (c >= 0xf900 && c <= 0xfaff)
                        || (c >= 0x20000 && c <= 0x2fa1f)) return true;
            } else if (Character.isLetter(c) && Character.UnicodeScript.of(c) == Character.UnicodeScript.LATIN) {
                return true;
            }
            i += Character.charCount(c);
        }
        return false;
    }
}
