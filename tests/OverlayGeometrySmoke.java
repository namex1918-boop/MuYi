package com.mark.screenlingo;
public final class OverlayGeometrySmoke {
    public static void main(String[] args){
        int cases=0;
        for(int[] dim:new int[][]{{1080,2350},{2350,1080},{320,160},{160,320},{1,1}})
            for(int width:new int[]{0,40,75,100,200})
                for(int x:new int[]{-10,0,50,100,110})
                    for(int y:new int[]{-10,0,50,100,110}){
                        int h=Math.min(70,dim[1]);OverlayGeometry g=OverlayGeometry.place(dim[0],dim[1],12,100,h,width,x,y);
                        if(g.width<1||g.x<0||g.y<0||g.x+g.width>dim[0]||g.y>=dim[1])throw new AssertionError("out of bounds");
                        if(dim[1]>24+h&&g.y+h>dim[1])throw new AssertionError("vertical bounds");
                        cases++;
                    }
        OverlayGeometry landscape=OverlayGeometry.place(2200,1000,12,100,70,75,50,100);
        if(Math.abs(landscape.x-(2200-landscape.width)/2)>1||landscape.y+70!=988)throw new AssertionError("bottom centered");
        System.out.println("PASS "+cases+" overlay geometry cases and bottom-center landscape");
    }
}
