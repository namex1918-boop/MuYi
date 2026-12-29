package com.mark.screenlingo;
public class LanguageSmoke {
    static void check(boolean pass, String label) {
        if (!pass) throw new AssertionError(label);
        System.out.println("PASS " + label);
    }
    public static void main(String[] args) {
        check(SourceLanguage.JAPANESE.matchesScript("明日はきっといい日"), "Japanese kana + kanji");
        check(SourceLanguage.JAPANESE.matchesScript("設定"), "Japanese kanji menu");
        check(!SourceLanguage.JAPANESE.matchesScript("English only"), "Japanese mode rejects Latin-only text");
        check(SourceLanguage.ENGLISH.matchesScript("Welcome to the station"), "English");
        check(SourceLanguage.GERMAN.matchesScript("Ärger über Größe und Straße"), "German umlauts and sharp s");
        check(!SourceLanguage.ENGLISH.matchesScript("日本語"), "Latin mode rejects Japanese-only text");
        check(!SourceLanguage.GERMAN.matchesScript("1234 !?"), "Latin mode rejects numbers-only text");
        check(SourceLanguage.TRADITIONAL_CHINESE.matchesScript("這是一個測試"), "Traditional Chinese");
        check(SourceLanguage.TRADITIONAL_CHINESE.matchesScript("繁體中文 2026"), "Chinese with digits");
        check(!SourceLanguage.TRADITIONAL_CHINESE.matchesScript("English only"), "Chinese mode rejects Latin-only text");
        check(SourceLanguage.TRADITIONAL_CHINESE.ordinal()==3 && SourceLanguage.TRADITIONAL_CHINESE.mlCode.equals("zh"), "Chinese preference and language code");
        check(!SourceLanguage.TRADITIONAL_CHINESE.supportsVoice() && SourceLanguage.JAPANESE.supportsVoice(), "Script conversion is text-only");
        check(SourceLanguage.ENGLISH.mlCode.equals("en") && SourceLanguage.GERMAN.mlCode.equals("de") && SourceLanguage.JAPANESE.mlCode.equals("ja"), "Language code mapping");
    }
}
