package com.mark.screenlingo;

/** Homepage-only language indices, leaving capture and voice indices unchanged. */
final class ManualLanguagePair {
    static final int TRADITIONAL=3,SIMPLIFIED=4;
    static final String[] SOURCES={"日语","英语","德语","繁体中文","简体中文"};
    static int source(int value){return Math.max(0,Math.min(SOURCES.length-1,value));}
    static int target(int value){return Math.max(0,Math.min(1,value));}
    static boolean chinese(int source){return source==TRADITIONAL||source==SIMPLIFIED;}
    static boolean canSwap(int source,int target){return chinese(source)&&((source==TRADITIONAL&&target==0)||(source==SIMPLIFIED&&target==1));}
    static int swappedSource(int target){return target==0?SIMPLIFIED:TRADITIONAL;}
    static int swappedTarget(int source){return source==SIMPLIFIED?0:1;}
    static int historySource(String[] row,int fallback){
        int stored=storedIndex(row,2,SOURCES.length);
        if(stored>=0)return stored;
        // Old history rows lack a language. Kana is a stronger signal than Han alone.
        if(row[0].codePoints().anyMatch(cp->Character.UnicodeScript.of(cp)==Character.UnicodeScript.HIRAGANA
                ||Character.UnicodeScript.of(cp)==Character.UnicodeScript.KATAKANA))return 0;
        if(row[0].codePoints().anyMatch(cp->Character.UnicodeScript.of(cp)==Character.UnicodeScript.HAN))return TRADITIONAL;
        return source(fallback);
    }
    static int historyTarget(String[] row,int fallback){
        int stored=storedIndex(row,3,2);
        return stored>=0?stored:target(fallback);
    }
    static boolean historyHasLanguagePair(String[] row){
        return storedIndex(row,2,SOURCES.length)>=0 && storedIndex(row,3,2)>=0;
    }
    private static int storedIndex(String[] row,int column,int maximum){
        if(row.length<=column)return -1;
        try{
            int value=Integer.parseInt(row[column]);
            return value>=0&&value<maximum?value:-1;
        }catch(NumberFormatException ignored){return -1;}
    }
    private ManualLanguagePair(){}
}
