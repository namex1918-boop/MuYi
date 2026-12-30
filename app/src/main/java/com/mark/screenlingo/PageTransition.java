package com.mark.screenlingo;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/** At most one outgoing, non-interactive View overlay. No screenshots or layout animation. */
final class PageTransition {
    private final FrameLayout host;
    private View incoming,outgoing;
    private ValueAnimator active;
    PageTransition(FrameLayout host){this.host=host;}
    void replace(View next,int from,int to,int direction,boolean retainOutgoing){
        finish();
        View previous=host.getChildCount()>0?host.getChildAt(0):null;
        boolean animate=MotionSpec.animatePage(ValueAnimator.areAnimatorsEnabled(),previous!=null,from,to);
        if(!animate){
            host.removeAllViews();host.addView(next,new FrameLayout.LayoutParams(-1,-1));return;
        }
        if(direction==0)direction=1;
        final float offset=MotionSpec.PAGE_DISTANCE_DP*host.getResources().getDisplayMetrics().density*direction;
        if(retainOutgoing){
            // Overlay children draw above normal content but do not participate in focus/touch dispatch.
            previous.clearFocus();previous.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            outgoing=previous;host.getOverlay().add(previous);
        }
        host.removeAllViews();
        incoming=next;
        next.setTranslationX(offset);next.setAlpha(0f);
        host.addView(next,new FrameLayout.LayoutParams(-1,-1));
        final View old=outgoing;
        ValueAnimator animator=ValueAnimator.ofFloat(0f,1f);
        active=animator;animator.setDuration(MotionSpec.PAGE_DURATION_MS);
        animator.setInterpolator(new PathInterpolator(.2f,0f,.2f,1f));
        animator.addUpdateListener(a->{
            if(active!=a)return;
            if(!ValueAnimator.areAnimatorsEnabled()){finish();return;}
            float f=(float)a.getAnimatedValue();
            next.setTranslationX(offset*(1f-f));next.setAlpha(f);
            if(old!=null){old.setTranslationX(-offset*f);old.setAlpha(1f-f);}
        });
        animator.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){if(active==a){active=null;clearViews();}}
        });
        animator.start();
    }
    void finish(){
        ValueAnimator old=active;active=null;
        if(old!=null)old.cancel();
        clearViews();
    }
    private void clearViews(){
        if(incoming!=null){incoming.setAlpha(1f);incoming.setTranslationX(0f);incoming=null;}
        if(outgoing!=null){host.getOverlay().remove(outgoing);outgoing.setAlpha(1f);outgoing.setTranslationX(0f);outgoing=null;}
    }
}
