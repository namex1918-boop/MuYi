package com.mark.screenlingo;

import android.content.SharedPreferences;
import android.icu.text.Transliterator;

/** Android 10+ supplies the Chinese-script conversion tables in ICU. */
enum TargetLanguage {
    SIMPLIFIED("简体中文","Simplified Chinese","Traditional-Simplified"),
    TRADITIONAL("繁体中文","Traditional Chinese","Simplified-Traditional");
    static final String PREF="target_language";
    final String label,english,icuId;
    private final ThreadLocal<Transliterator> converter;
    TargetLanguage(String label,String english,String icuId){
        this.label=label;this.english=english;this.icuId=icuId;
        converter=ThreadLocal.withInitial(()->Transliterator.getInstance(this.icuId));
    }
    static TargetLanguage selected(SharedPreferences prefs){
        return at(prefs.getInt(PREF,0));
    }
    static TargetLanguage at(int i){return values()[Math.max(0,Math.min(values().length-1,i))];}
    String convert(String translated){return converter.get().transliterate(translated);}
}
