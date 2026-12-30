package com.mark.screenlingo;
import java.time.LocalDate;

/** Stable daily variation, with phrases appropriate to the local hour. */
final class GreetingPhrases {
    private static final String[][] PHRASES={
        {"夜深了，愿一切顺利","凌晨好","夜色正静，随时开始"},
        {"早上好","清晨好，新的一天","早安，开始阅读吧","早上好，今日也能读懂世界"},
        {"中午好","午间好","午安，慢慢读"},
        {"下午好","午后好","下午好，继续探索","午后时光，一起阅读"},
        {"傍晚好","晚上好","晚间好，阅读刚刚好"},
        {"晚上好","夜色正好","晚安前，读懂最后一段"}
    };
    static String forTime(LocalDate date,int hour){
        int group=hour<5?0:hour<11?1:hour<13?2:hour<18?3:hour<21?4:5;
        String[] candidates=PHRASES[group];
        return candidates[Math.floorMod(date.toEpochDay(),candidates.length)];
    }
}
