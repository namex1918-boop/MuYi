package com.mark.screenlingo;

import android.content.Context;
import android.view.View;
import android.widget.FrameLayout;

/** A wrap-content capsule. Only foreground content decides its height.
 * In particular the match-parent halo must NEVER participate in wrap-content sizing. */
// Programmatically constructed with required child views or theme parameters.
@android.annotation.SuppressLint("ViewConstructor")
final class ComposerContainer extends FrameLayout {
    private final View halo,surface,content;
    private final int xPad,yPad;
    ComposerContainer(Context context,View halo,FrameLayout surface,View content,int xPad,int yPad){
        super(context);this.halo=halo;this.surface=surface;this.content=content;this.xPad=xPad;this.yPad=yPad;
        setClipChildren(false);setClipToPadding(false);
        addView(halo,new FrameLayout.LayoutParams(-1,-1));
        addView(surface,new FrameLayout.LayoutParams(-1,-2));
        surface.addView(content,new FrameLayout.LayoutParams(-1,-1));
    }
    @Override protected void onMeasure(int ws,int hs){
        int width=MeasureSpec.getSize(ws);
        int maxH=MeasureSpec.getMode(hs)==MeasureSpec.UNSPECIFIED?getResources().getDisplayMetrics().heightPixels:MeasureSpec.getSize(hs);
        int innerWidth=Math.max(0,width-2*xPad);
        int innerMax=Math.max(0,maxH-2*yPad);
        content.measure(MeasureSpec.makeMeasureSpec(innerWidth,MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(innerMax,MeasureSpec.AT_MOST));
        int height=Math.min(maxH,content.getMeasuredHeight()+2*yPad);
        int surfaceHeight=Math.max(0,height-2*yPad);
        surface.measure(MeasureSpec.makeMeasureSpec(innerWidth,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(surfaceHeight,MeasureSpec.EXACTLY));
        halo.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(height,MeasureSpec.EXACTLY));
        setMeasuredDimension(width,height);
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        halo.layout(0,0,getMeasuredWidth(),getMeasuredHeight());
        surface.layout(xPad,yPad,xPad+surface.getMeasuredWidth(),yPad+surface.getMeasuredHeight());
    }
}
