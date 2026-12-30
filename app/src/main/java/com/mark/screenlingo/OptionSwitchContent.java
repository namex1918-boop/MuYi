package com.mark.screenlingo;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/** Keep the segment bar's geometry stable at selection time; smoothly resize
 * the content only after the droplet starts its library-owned spring motion. */
final class OptionSwitchContent extends FrameLayout {
    private ValueAnimator heightMotion;
    private int selected=-1;
    OptionSwitchContent(Context context){super(context);}
    void replace(View next,int index){
        if(index==selected&&getChildCount()>0)return;
        int previous=selected,oldHeight=getHeight(),width=getWidth();
        boolean motion=previous>=0&&isAttachedToWindow()&&oldHeight>0&&width>0&&ValueAnimator.areAnimatorsEnabled();
        stopMotion();
        selected=index;
        if(motion){
            // Measure the natural height before constraining the visible region.
            next.measure(MeasureSpec.makeMeasureSpec(width,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(0,MeasureSpec.UNSPECIFIED));
        }
        int target=motion?next.getMeasuredHeight():0;
        removeAllViews();
        setHeight(motion?oldHeight:ViewGroup.LayoutParams.WRAP_CONTENT);
        addView(next,new FrameLayout.LayoutParams(-1,-2));
        if(!motion)return;
        float offset=getResources().getDisplayMetrics().density*8f*(index>previous?1:-1);
        next.setAlpha(.15f);next.setTranslationX(offset);
        next.animate().alpha(1f).translationX(0f).setDuration(250).setInterpolator(new PathInterpolator(.2f,0f,.2f,1f)).start();
        if(oldHeight==target){setHeight(ViewGroup.LayoutParams.WRAP_CONTENT);return;}
        ValueAnimator animator=ValueAnimator.ofInt(oldHeight,target);heightMotion=animator;
        animator.setStartDelay(160);animator.setDuration(220);animator.setInterpolator(new PathInterpolator(.2f,0f,.2f,1f));
        animator.addUpdateListener(a->{if(heightMotion==a)setHeight((Integer)a.getAnimatedValue());});
        animator.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){if(heightMotion==a){heightMotion=null;setHeight(ViewGroup.LayoutParams.WRAP_CONTENT);}}
        });
        animator.start();
    }
    private void setHeight(int height){
        ViewGroup.LayoutParams lp=getLayoutParams();if(lp!=null&&lp.height!=height){lp.height=height;setLayoutParams(lp);}
    }
    private void stopMotion(){
        ValueAnimator old=heightMotion;heightMotion=null;if(old!=null)old.cancel();
        if(getChildCount()>0){View child=getChildAt(0);child.animate().cancel();child.setAlpha(1f);child.setTranslationX(0f);}
    }
    @Override protected void onDetachedFromWindow(){
        stopMotion();setHeight(ViewGroup.LayoutParams.WRAP_CONTENT);super.onDetachedFromWindow();
    }
}
