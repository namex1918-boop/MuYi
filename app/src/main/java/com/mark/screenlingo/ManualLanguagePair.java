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
    private ManualLanguagePair(){}
}
