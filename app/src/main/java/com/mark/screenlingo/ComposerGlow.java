package com.mark.screenlingo;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;

/** Cached, feathered glow surrounding the input; no work on translation threads. */
final class ComposerGlow extends View {
    private final RectF drawBounds=new RectF();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private Bitmap[] layers;
    private ValueAnimator pulse,fade;
    private float intensity=.16f,phase;
    private boolean busy,focused,active=true;
    ComposerGlow(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    @Override protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);clear();
        if(w<=dp(50)||h<=dp(48))return;
        // Half-resolution cached blur, interpolated by GPU on draw.
        int bw=Math.max(1,w/2),bh=Math.max(1,h/2);layers=new Bitmap[2];
        int[] colors={0xff569bff,0xffa587ff,0xfff4a2ce};
        for(int i=0;i<2;i++){
            Bitmap b=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888);
            Canvas c=new Canvas(b);Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            float pad=dp(18)/2f,hpad=dp(16)/2f;
            RectF card=new RectF(hpad,pad,bw-hpad,bh-pad);
            p.setShader(new LinearGradient(0,0,bw,bh,i==0?colors:new int[]{colors[2],colors[0],colors[1]},null,Shader.TileMode.CLAMP));
            p.setMaskFilter(new BlurMaskFilter(dp(12)/2f,BlurMaskFilter.Blur.NORMAL));
            c.drawRoundRect(card,dp(28)/2f,dp(28)/2f,p);
            p.setMaskFilter(null);p.setShader(null);p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            c.drawRoundRect(card,dp(28)/2f,dp(28)/2f,p);layers[i]=b;
        }
    }
    void state(boolean focus,boolean working){if(focused==focus&&busy==working)return;focused=focus;busy=working;refresh();}
    void setActive(boolean value){active=value;refresh();}
    private void refresh(){
        float goal=busy?.57f:focused?.42f:.16f;
        boolean motion=active&&isAttachedToWindow()&&ValueAnimator.areAnimatorsEnabled();
        if(fade!=null)fade.cancel();
        if(motion&&Math.abs(intensity-goal)>.01f){fade=ValueAnimator.ofFloat(intensity,goal);fade.setDuration(280);fade.addUpdateListener(a->{intensity=(float)a.getAnimatedValue();invalidate();});fade.start();}
        else{intensity=goal;invalidate();}
        if(motion&&busy){if(pulse==null){pulse=ValueAnimator.ofFloat(0,1);pulse.setDuration(3200);pulse.setRepeatMode(ValueAnimator.REVERSE);pulse.setRepeatCount(ValueAnimator.INFINITE);pulse.addUpdateListener(a->{phase=(float)a.getAnimatedValue();invalidate();});pulse.start();}}
        else{if(pulse!=null){pulse.cancel();pulse=null;}phase=0;invalidate();}
    }
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();refresh();}
    @Override protected void onDetachedFromWindow(){if(pulse!=null){pulse.cancel();pulse=null;}if(fade!=null){fade.cancel();fade=null;}super.onDetachedFromWindow();}
    private void clear(){layers=null;} // Let the runtime release bitmaps after queued GPU draws.
    @Override protected void onDraw(Canvas c){super.onDraw(c);if(layers==null)return;drawBounds.set(0,0,getWidth(),getHeight());paint.setAlpha(Math.round(255*intensity*(1-phase)));c.drawBitmap(layers[0],null,drawBounds,paint);paint.setAlpha(Math.round(255*intensity*phase));c.drawBitmap(layers[1],null,drawBounds,paint);}
}
