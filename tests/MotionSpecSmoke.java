package com.mark.screenlingo;
public class MotionSpecSmoke {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        for(int a=0;a<3;a++)for(int b=0;b<3;b++)
            check(MotionSpec.direction(a,0,b,0)==Integer.compare(b,a));
        check(MotionSpec.direction(2,0,2,1)==1);
        check(MotionSpec.direction(2,1,2,0)==-1);
        check(MotionSpec.direction(2,1,2,2)==1);
        check(MotionSpec.direction(2,2,2,1)==-1);
        check(!MotionSpec.animatePage(false,true,0,1));
        check(!MotionSpec.animatePage(true,false,0,1));
        check(!MotionSpec.animatePage(true,true,2,2));
        check(MotionSpec.animatePage(true,true,0,1));
        check(!MotionSpec.preserveOutgoing(true,false));
        check(!MotionSpec.preserveOutgoing(false,true));
        check(!MotionSpec.preserveOutgoing(true,true));
        check(MotionSpec.preserveOutgoing(false,false));
        check(MotionSpec.PRESS_SCALE==.96f&&MotionSpec.PAGE_DISTANCE_DP==24&&MotionSpec.PAGE_DURATION_MS==250);
        System.out.println("PASS 22 motion-policy checks");
    }
}
