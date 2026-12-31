package com.mark.screenlingo;
public final class CapturePlanSmoke {
    public static void main(String[] args){
        for(int bits=0;bits<8;bits++){
            boolean screen=(bits&1)!=0,voice=(bits&2)!=0,mic=(bits&4)!=0;
            CapturePlan p=new CapturePlan(screen,voice,mic);
            if(p.valid()!=(screen||voice)||p.microphone!=(voice&&mic)||p.needsProjection()!=(screen||(voice&&!mic)))throw new AssertionError("capture "+bits);
        }
        System.out.println("PASS all 8 capture-plan combinations");
    }
}
