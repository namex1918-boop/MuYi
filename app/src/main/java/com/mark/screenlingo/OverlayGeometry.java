package com.mark.screenlingo;

/** Calculate position in the safe window, independent of orientation or pixel density. */
final class OverlayGeometry {
    final int width,x,y;
    private OverlayGeometry(int width,int x,int y){this.width=width;this.x=x;this.y=y;}
    static OverlayGeometry place(int safeW,int safeH,int margin,int minWidth,int measuredHeight,int widthPct,int xPct,int yPct){
        safeW=Math.max(1,safeW);safeH=Math.max(1,safeH);
        int mx=Math.min(Math.max(0,margin),Math.max(0,(safeW-1)/2));
        int my=Math.min(Math.max(0,margin),Math.max(0,(safeH-1)/2));
        int innerW=Math.max(1,safeW-2*mx),innerH=Math.max(1,safeH-2*my);
        int width=Math.min(innerW,Math.max(minWidth,Math.round(innerW*Math.max(40,Math.min(100,widthPct))/100f)));
        int h=Math.max(1,Math.min(innerH,measuredHeight));
        int x=mx+Math.round((innerW-width)*clamp(xPct)/100f);
        int y=my+Math.round((innerH-h)*clamp(yPct)/100f);
        return new OverlayGeometry(width,x,y);
    }
    private static int clamp(int n){return Math.max(0,Math.min(100,n));}
}
