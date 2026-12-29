package com.mark.screenlingo;
public final class GlassPolicySmoke {
    private static void check(boolean value,String why){if(!value)throw new AssertionError(why);}
    public static void main(String[] args){
        for(int api=29;api<=36;api++){
            check(GlassPolicy.tier(api,true)==(api>=33?2:api>=31?1:0),"hardware "+api);
            check(GlassPolicy.tier(api,false)==(api>=31?1:0),"software "+api);
        }
        int[] surfaces={0xffffffff,0xff1d222c};
        for(int theme=0;theme<2;theme++)for(boolean reduced:new boolean[]{false,true}){
            boolean dark=theme==1;
            int surface=surfaces[theme],accent=dark?0xff9bb4ff:0xff2457d6,ink=dark?0xffeef1f6:0xff171b24;
            int lens=GlassPolicy.blend(surface,accent,dark?.22f:.18f);
            int selected=GlassPolicy.foreground(accent,surface,lens,dark,reduced);
            for(int backdrop:new int[]{0xff000000,0xffffffff}){
                int rail=GlassPolicy.blend(backdrop,surface,GlassPolicy.railAlpha(reduced,dark)-.08f);
                int selectedBackground=GlassPolicy.blend(rail,lens,GlassPolicy.lensAlpha(reduced)-.10f);
                check(GlassPolicy.contrast(ink,rail)>=4.5,"rail contrast "+theme+" "+reduced);
                check(GlassPolicy.contrast(selected,selectedBackground)>=4.5,"selected contrast "+theme+" "+reduced);
            }
        }
        System.out.println("PASS 16 capability tier checks and 16 foreground contrast checks");
    }
}
