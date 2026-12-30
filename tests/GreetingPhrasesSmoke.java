package com.mark.screenlingo;
import java.time.LocalDate;
import java.util.HashSet;
public class GreetingPhrasesSmoke{
    public static void main(String[] args){
        LocalDate d=LocalDate.of(2026,12,30);
        for(int h:new int[]{0,5,11,13,18,21}){
            var seen=new HashSet<String>();
            for(int day=0;day<14;day++)seen.add(GreetingPhrases.forTime(d.plusDays(day),h));
            if(seen.size()<3)throw new AssertionError("missing variations at "+h);
        }
        System.out.println("PASS greeting variations for all six time groups");
    }
}
