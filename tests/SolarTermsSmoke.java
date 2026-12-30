package com.mark.screenlingo;
import java.time.*;
public class SolarTermsSmoke{
    public static void main(String[] args){
        ZoneId zone=ZoneId.of("Asia/Shanghai");
        for(int[] sample:new int[][]{{2023,5},{2024,4},{2025,4},{2026,5},{2027,5},{2028,4}}){
            LocalDate date=SolarTerms.qingming(sample[0],zone);
            if(!date.equals(LocalDate.of(sample[0],4,sample[1])))throw new AssertionError(date.toString());
        }
        System.out.println("PASS six Qingming dates");
    }
}
