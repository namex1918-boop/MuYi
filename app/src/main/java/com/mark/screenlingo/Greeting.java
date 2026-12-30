package com.mark.screenlingo;

import android.icu.util.ChineseCalendar;
import android.icu.util.TimeZone;
import java.time.*;

final class Greeting {
    static String now(){
        ZonedDateTime time=ZonedDateTime.now();
        ChineseCalendar lunar=new ChineseCalendar(TimeZone.getTimeZone(time.getZone().getId()));
        lunar.setTimeInMillis(time.toInstant().toEpochMilli());
        return select(time.toLocalDate(),time.getHour(),lunar.get(ChineseCalendar.MONTH)+1,
            lunar.get(ChineseCalendar.DAY_OF_MONTH),lunar.get(ChineseCalendar.IS_LEAP_MONTH)!=0,time.getZone());
    }
    static String select(LocalDate date,int hour,int month,int day,boolean leap,ZoneId zone){
        if(date.getMonthValue()==1&&date.getDayOfMonth()==1)return "元旦快乐";
        if(date.getMonthValue()==5&&date.getDayOfMonth()==1)return "劳动节快乐";
        if(date.getMonthValue()==10&&date.getDayOfMonth()==1)return "国庆节快乐";
        if(!leap){
            if(month==1&&day==1)return "春节快乐";
            if(month==1&&day==15)return "元宵节快乐";
            if(month==5&&day==5)return "端午安康";
            if(month==8&&day==15)return "中秋节快乐";
        }
        if(date.getMonthValue()==4&&date.equals(SolarTerms.qingming(date.getYear(),zone)))return "清明安康";
        return GreetingPhrases.forTime(date,hour);
    }
}
