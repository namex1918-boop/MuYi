package com.mark.screenlingo;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;

/** Accessible, frame-driven three-dot indicator; no timer or worker to leak. */
// Programmatically constructed with required child views or theme parameters.
@android.annotation.SuppressLint("ViewConstructor")
final class TranslationActivityIndicator extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int color;
    private final float density;
    private final long start=SystemClock.uptimeMillis();
    TranslationActivityIndicator(Context context,int color){
        super(context);this.color=color;density=context.getResources().getDisplayMetrics().density;
        setContentDescription("翻译处理中");setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        boolean animated=ValueAnimator.areAnimatorsEnabled();
        float cycle=(SystemClock.uptimeMillis()-start)%1200L/1200f;
        paint.setColor(color);
        for(int i=0;i<3;i++){
            float wave=animated?(float)(.5+.5*Math.sin((cycle-i*.17)*Math.PI*2)):.5f;
            paint.setAlpha(Math.round(100+155*wave));
            canvas.drawCircle((8+14*i)*density,getHeight()*.5f-(wave-.5f)*3*density,(3+wave)*density,paint);
        }
        if(animated&&isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE)postInvalidateOnAnimation();
    }
    @Override protected void onWindowVisibilityChanged(int visibility){super.onWindowVisibilityChanged(visibility);if(visibility==VISIBLE)invalidate();}
}
