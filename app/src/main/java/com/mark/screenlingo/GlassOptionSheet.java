package com.mark.screenlingo;

import android.content.Context;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/** Sheet foreground controls are measured first; the glass plane never determines height. */
// Programmatically constructed with required child views or theme parameters.
@android.annotation.SuppressLint("ViewConstructor")
final class GlassOptionSheet extends FrameLayout {
    private final FrameLayout surface;
    private final ScrollView content;
    private final Runnable dismiss;
    private final int slop;
    private int limit;
    private float downX,downY;
    private boolean dragging,closing;
    private SpringAnimation motion;
    GlassOptionSheet(Context context,FrameLayout surface,ScrollView content,int limit,Runnable dismiss){
        super(context);this.surface=surface;this.content=content;this.limit=limit;this.dismiss=dismiss;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setClickable(true);addView(surface,new LayoutParams(-1,-1));surface.addView(content,new LayoutParams(-1,-1));
    }
    void setHeightLimit(int limit){if(this.limit!=limit){this.limit=limit;requestLayout();}}
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=Math.max(0,Math.min(limit,MeasureSpec.getSize(hs)));
        content.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(h,MeasureSpec.AT_MOST));
        int chosen=content.getMeasuredHeight();
        surface.measure(MeasureSpec.makeMeasureSpec(w,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(chosen,MeasureSpec.EXACTLY));
        setMeasuredDimension(w,chosen);
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){surface.layout(0,0,getMeasuredWidth(),getMeasuredHeight());}
    private boolean animations(){return android.animation.ValueAnimator.areAnimatorsEnabled();}
    void open(){if(!animations())return;setTranslationY(getHeight()+getResources().getDisplayMetrics().density*16);settle();}
    private void stopSpring(){if(motion!=null){motion.cancel();motion=null;}}
    private void settle(){
        stopSpring();if(!animations()){setTranslationY(0);return;}
        motion=new SpringAnimation(this,DynamicAnimation.TRANSLATION_Y,0f);
        motion.setSpring(new SpringForce(0f).setDampingRatio(.88f).setStiffness(440f));motion.start();
    }
    void close(Runnable done){
        closing=true;stopSpring();animate().cancel();
        if(!animations()){done.run();return;}
        animate().translationY(getHeight()+getResources().getDisplayMetrics().density*24).setDuration(180).withEndAction(done).start();
    }
    void dispose(){closing=true;stopSpring();animate().cancel();}
    @Override public boolean onInterceptTouchEvent(MotionEvent e){
        if(closing)return true;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN: downX=e.getRawX();downY=e.getRawY();dragging=false;break;
            case MotionEvent.ACTION_MOVE:
                float dy=e.getRawY()-downY;
                if(dy>slop&&dy>Math.abs(e.getRawX()-downX)*1.2f&&!content.canScrollVertically(-1)){stopSpring();dragging=true;return true;}
                break;
        }
        return super.onInterceptTouchEvent(e);
    }
    // This is a drag-to-dismiss surface, not a tap action. The scrim and Android Back provide accessible dismissal.
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    @Override public boolean onTouchEvent(MotionEvent e){
        if(closing)return true;
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN){downX=e.getRawX();downY=e.getRawY();return true;}
        if(e.getActionMasked()==MotionEvent.ACTION_MOVE){
            float dy=e.getRawY()-downY;if(dragging||dy>slop){dragging=true;stopSpring();setTranslationY(Math.max(0,dy));}return true;
        }
        if(e.getActionMasked()==MotionEvent.ACTION_UP||e.getActionMasked()==MotionEvent.ACTION_CANCEL){
            if(dragging&&e.getActionMasked()==MotionEvent.ACTION_UP&&getTranslationY()>Math.min(getHeight()*.32f,getResources().getDisplayMetrics().density*96)){dismiss.run();}
            else settle();dragging=false;return true;
        }
        return true;
    }
}
