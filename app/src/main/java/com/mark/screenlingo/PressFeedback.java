package com.mark.screenlingo;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.View;
import androidx.appcompat.widget.AppCompatButton;
import android.widget.LinearLayout;
import androidx.appcompat.widget.AppCompatRadioButton;
import androidx.dynamicanimation.animation.FloatValueHolder;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;

/** Observe native pressed/disabled state; never consume touches or replace click handlers. */
final class PressFeedback {
    private final View view;
    private final FloatValueHolder value=new FloatValueHolder(1f);
    private SpringAnimation spring;
    private float target=1f;
    PressFeedback(View view){this.view=view;}
    private SpringAnimation createSpring(){
        SpringAnimation motion=new SpringAnimation(value);
        motion.setSpring(new SpringForce(1f).setStiffness(MotionSpec.PRESS_STIFFNESS)
            .setDampingRatio(MotionSpec.PRESS_DAMPING));
        motion.setMinimumVisibleChange(.001f);
        motion.addUpdateListener((animation,scale,velocity)->{
            if(animation!=spring)return;
            if(!ValueAnimator.areAnimatorsEnabled()||!view.isEnabled()||!view.isAttachedToWindow())reset();
            else apply(scale);
        });
        motion.addEndListener((animation,canceled,scale,velocity)->{
            if(!canceled&&animation==spring)apply(target);
        });
        return motion;
    }
    private void apply(float scale){
        view.setScaleX(scale);view.setScaleY(scale);
    }
    void stateChanged(){
        if(!view.isAttachedToWindow()||!view.isEnabled()||!ValueAnimator.areAnimatorsEnabled()){
            reset();return;
        }
        float next=view.isPressed()?MotionSpec.PRESS_SCALE:1f;
        if(next==target)return;
        target=next;
        // Keep current position and velocity for reversals; only seed a stopped spring.
        if(spring==null)spring=createSpring();
        if(!spring.isRunning())spring.setStartValue(view.getScaleX());
        spring.animateToFinalPosition(next);
    }
    void reset(){
        target=1f;
        SpringAnimation previous=spring;spring=null;
        if(previous!=null&&previous.isRunning())previous.cancel();
        value.setValue(1f);apply(1f);
    }
    static final class AnimatedButton extends AppCompatButton {
        private final PressFeedback feedback;
        AnimatedButton(Context c){super(c);feedback=new PressFeedback(this);}
        @Override protected void drawableStateChanged(){super.drawableStateChanged();if(feedback!=null)feedback.stateChanged();}
        @Override protected void onDetachedFromWindow(){if(feedback!=null)feedback.reset();super.onDetachedFromWindow();}
        @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(feedback!=null&&!focused)feedback.reset();}
    }
    static final class AnimatedRadioButton extends AppCompatRadioButton {
        private final PressFeedback feedback;
        AnimatedRadioButton(Context c){super(c);feedback=new PressFeedback(this);}
        @Override protected void drawableStateChanged(){super.drawableStateChanged();if(feedback!=null)feedback.stateChanged();}
        @Override protected void onDetachedFromWindow(){if(feedback!=null)feedback.reset();super.onDetachedFromWindow();}
        @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(feedback!=null&&!focused)feedback.reset();}
    }
    static final class AnimatedRow extends LinearLayout {
        private final PressFeedback feedback;
        AnimatedRow(Context c){super(c);feedback=new PressFeedback(this);}
        @Override protected void drawableStateChanged(){super.drawableStateChanged();if(feedback!=null)feedback.stateChanged();}
        @Override protected void onDetachedFromWindow(){if(feedback!=null)feedback.reset();super.onDetachedFromWindow();}
        @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(feedback!=null&&!focused)feedback.reset();}
    }
}
