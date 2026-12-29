package com.mark.screenlingo;

import android.graphics.Bitmap;
import android.graphics.Color;

/** Lightweight, wallpaper-derived tonal palette; no dependencies or network. */
final class WallpaperAppearance {
    final int accent,surface,soft,outline,ink,muted;
    WallpaperAppearance(int a,int s,int so,int o,int i,int m){accent=a;surface=s;soft=so;outline=o;ink=i;muted=m;}
    static WallpaperAppearance blue(){return new WallpaperAppearance(0xff0864dc,0xfff2f8ff,0xffedf3f9,0xffdbe5ee,0xff182437,0xff526379);}
    static WallpaperAppearance from(Bitmap image,int fallback){
        float[] hsv=new float[3];Color.colorToHSV(fallback,hsv);
        float hue=hsv[0],sat=hsv[1];
        if(image!=null&&!image.isRecycled()){
            int w=image.getWidth(),h=image.getHeight(),bins=36;
            double[] weights=new double[bins],sin=new double[bins],cos=new double[bins],saturations=new double[bins];
            for(int row=0;row<48;row++)for(int col=0;col<48;col++){
                int px=image.getPixel(Math.min(w-1,col*w/48),Math.min(h-1,row*h/48));
                Color.colorToHSV(px,hsv);
                // Ignore near-white, near-black and gray; avoid selecting a single tiny vivid pixel.
                if(hsv[1]<.17f||hsv[2]<.18f)continue;
                double weight=hsv[1]*hsv[1]*(.35+.65*hsv[2]);
                int bin=Math.min(bins-1,(int)(hsv[0]/10));
                double rad=Math.toRadians(hsv[0]);weights[bin]+=weight;
                sin[bin]+=Math.sin(rad)*weight;cos[bin]+=Math.cos(rad)*weight;saturations[bin]+=hsv[1]*weight;
            }
            int best=0;double score=0;
            for(int i=0;i<bins;i++){double v=weights[i]+.55*(weights[(i+1)%bins]+weights[(i+bins-1)%bins]);if(v>score){best=i;score=v;}}
            double sx=0,cy=0,sw=0,ss=0;
            for(int k=-1;k<=1;k++){int i=(best+k+bins)%bins;sx+=sin[i];cy+=cos[i];sw+=weights[i];ss+=saturations[i];}
            if(sw>0){hue=(float)((Math.toDegrees(Math.atan2(sx,cy))+360)%360);sat=(float)(ss/sw);}
        }
        sat=Math.max(.35f,Math.min(.84f,sat));
        int accent=tone(hue,sat,.66f);
        // Darken saturated yellow/green seeds until white button labels reach WCAG 4.5:1.
        float value=.66f;while(contrastWhite(accent)<4.5&&value>.22f){value-=.025f;accent=tone(hue,sat,value);}
        return new WallpaperAppearance(accent,tone(hue,.055f,.985f),tone(hue,.10f,.955f),tone(hue,.13f,.86f),tone(hue,.25f,.20f),tone(hue,.20f,.36f));
    }
    private static int tone(float h,float s,float v){return Color.HSVToColor(new float[]{h,s,v});}
    private static double channel(int v){double f=v/255.;return f<=.04045?f/12.92:Math.pow((f+.055)/1.055,2.4);}
    static double contrastWhite(int c){return 1.05/(.05+.2126*channel(Color.red(c))+.7152*channel(Color.green(c))+.0722*channel(Color.blue(c)));}
    /** Separable real Gaussian convolution on a bounded wallpaper texture, only executed off UI thread. */
    static Bitmap gaussian(Bitmap input,int level){
        if(input==null||level<=0)return input;
        float scale=Math.min(1f,720f/Math.max(input.getWidth(),input.getHeight()));
        int w=Math.max(1,Math.round(input.getWidth()*scale)),h=Math.max(1,Math.round(input.getHeight()*scale));
        Bitmap sample=Bitmap.createScaledBitmap(input,w,h,true);
        int[] a=new int[w*h],b=new int[w*h];sample.getPixels(a,0,w,0,0,w,h);
        if(sample!=input)sample.recycle();
        float sigma=.65f+level*.23f;
        int radius=Math.min(72,(int)Math.ceil(sigma*3));float[] kernel=new float[radius*2+1];float sum=0;
        for(int i=-radius;i<=radius;i++){float x=(float)Math.exp(-(i*i)/(2*sigma*sigma));kernel[i+radius]=x;sum+=x;}
        for(int i=0;i<kernel.length;i++)kernel[i]/=sum;
        pass(a,b,w,h,kernel,radius,true);pass(b,a,w,h,kernel,radius,false);
        return Bitmap.createBitmap(a,w,h,Bitmap.Config.ARGB_8888);
    }
    private static void pass(int[] source,int[] target,int w,int h,float[] kernel,int radius,boolean horizontal){
        for(int y=0;y<h;y++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            for(int x=0;x<w;x++){
                float r=0,g=0,b=0;
                for(int k=-radius;k<=radius;k++){
                    int px=horizontal?source[y*w+Math.max(0,Math.min(w-1,x+k))]:source[Math.max(0,Math.min(h-1,y+k))*w+x];
                    float f=kernel[k+radius];r+=((px>>16)&255)*f;g+=((px>>8)&255)*f;b+=(px&255)*f;
                }
                target[y*w+x]=0xff000000|(Math.round(r)<<16)|(Math.round(g)<<8)|Math.round(b);
            }
        }
    }
}
