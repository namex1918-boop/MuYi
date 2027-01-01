package com.mark.screenlingo;
public class ManualLanguagePairSmoke {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        for(int i=0;i<3;i++)for(int j=0;j<2;j++)check(!ManualLanguagePair.canSwap(i,j));
        check(ManualLanguagePair.canSwap(3,0));check(ManualLanguagePair.canSwap(4,1));
        check(!ManualLanguagePair.canSwap(3,1));check(!ManualLanguagePair.canSwap(4,0));
        check(ManualLanguagePair.swappedSource(0)==4&&ManualLanguagePair.swappedTarget(3)==1);
        check(ManualLanguagePair.swappedSource(1)==3&&ManualLanguagePair.swappedTarget(4)==0);
        check(ManualLanguagePair.source(-1)==0&&ManualLanguagePair.source(99)==4);
        check(ManualLanguagePair.target(-1)==0&&ManualLanguagePair.target(99)==1);
        check(ManualLanguagePair.historySource(new String[]{"漢字","汉字","0","1"},2)==0);
        check(ManualLanguagePair.historySource(new String[]{"中文","中文","-1","-1"},1)==ManualLanguagePair.TRADITIONAL);
        check(ManualLanguagePair.historySource(new String[]{"今日は","今天","-1","-1"},1)==0);
        check(ManualLanguagePair.historyTarget(new String[]{"Hallo","你好","2","1"},0)==1);
        check(ManualLanguagePair.historyHasLanguagePair(new String[]{"漢字","汉字","0","1"}));
        check(!ManualLanguagePair.historyHasLanguagePair(new String[]{"Hallo","你好"}));
        check(!ManualLanguagePair.historyHasLanguagePair(new String[]{"Hallo","你好","-1","1"}));
        check(!ManualLanguagePair.historyHasLanguagePair(new String[]{"Hallo","你好","2","-1"}));
        check(!ManualLanguagePair.historyHasLanguagePair(new String[]{"Hallo","你好","2","invalid"}));
        check(!ManualLanguagePair.historyHasLanguagePair(new String[]{"Hallo","你好","5","1"}));
        System.out.println("PASS language bounds, Chinese reverse and history language metadata");
    }
}
