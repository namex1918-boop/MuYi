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
        System.out.println("PASS language bounds, Chinese reverse and unsupported-direction guards");
    }
}
