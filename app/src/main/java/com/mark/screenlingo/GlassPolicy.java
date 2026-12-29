package com.mark.screenlingo;

/** Pure rendering policy: capability fallback and readable glass foregrounds. */
final class GlassPolicy {
    static final int SOLID=0, BLUR=1, REFRACTION=2;
    static int tier(int sdk,boolean hardware){return sdk>=33&&hardware?REFRACTION:sdk>=31?BLUR:SOLID;}
    static float railAlpha(boolean reduced,boolean dark){return reduced?.91f:dark?.77f:.69f;}
    static float lensAlpha(boolean reduced){return reduced?.97f:.83f;}
    static int blend(int a,int b,float t){
        int r=Math.round(((a>>16)&255)*(1-t)+((b>>16)&255)*t);
        int g=Math.round(((a>>8)&255)*(1-t)+((b>>8)&255)*t);
        int v=Math.round((a&255)*(1-t)+(b&255)*t);
        return 0xff000000|(r<<16)|(g<<8)|v;
    }
    static double lum(int color){
        return .2126*channel((color>>16)&255)+.7152*channel((color>>8)&255)+.0722*channel(color&255);
    }
    private static double channel(int x){double s=x/255d;return s<=.04045?s/12.92:Math.pow((s+.055)/1.055,2.4);}
    static double contrast(int a,int b){double x=lum(a),y=lum(b);return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);}
    static int foreground(int preferred,int surface,int lens,boolean dark,boolean reduced){
        int low=blend(0xff000000,surface,railAlpha(reduced,dark)-.08f);
        int high=blend(0xffffffff,surface,railAlpha(reduced,dark)-.08f);
        int lowLens=blend(low,lens,lensAlpha(reduced)-.10f);
        int highLens=blend(high,lens,lensAlpha(reduced)-.10f);
        int safe=dark?0xffffffff:0xff11151e;
        for(int i=0;i<=20;i++){
            int candidate=blend(preferred,safe,i/20f);
            if(contrast(candidate,lowLens)>=4.5&&contrast(candidate,highLens)>=4.5&&contrast(candidate,low)>=4.5&&contrast(candidate,high)>=4.5)return candidate;
        }
        return safe;
    }
}
