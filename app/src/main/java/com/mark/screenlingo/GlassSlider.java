package com.mark.screenlingo;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.SeekBar;
import androidx.appcompat.widget.AppCompatSeekBar;
import androidx.dynamicanimation.animation.DynamicAnimation;
import androidx.dynamicanimation.animation.SpringAnimation;
import androidx.dynamicanimation.animation.SpringForce;
import com.example.liquidglass.GlassAccessibility;
import com.example.liquidglass.GlassMaterial;
import com.example.liquidglass.LiquidGlassView;

/** Native SeekBar input and accessibility with a separate track and optical thumb. */
@SuppressLint("ViewConstructor")
final class GlassSlider extends FrameLayout {
    private final View track, whiteThumb;
    private final SeekBar input;
    private final int inset, width, height;
    private final boolean reduceTransparency;
    private final int surfaceColor;
    private final int[] lensLocation = new int[2], layerLocation = new int[2];
    private final SpringAnimation spring;
    private SeekBar.OnSeekBarChangeListener listener;
    private LiquidGlassView lens;

    GlassSlider(Context context, String label, int activeColor, int inactiveColor, int surfaceColor, boolean reduceTransparency) {
        super(context);
        this.reduceTransparency = reduceTransparency;
        this.surfaceColor = surfaceColor | 0xff000000;
        inset = dp(26);
        width = dp(38);
        height = dp(24);
        setMinimumHeight(dp(48));
        track = new View(context) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override protected void onDraw(Canvas canvas) {
                float start = Math.min(inset, getWidth() / 2f);
                float end = getWidth() - start;
                float center = getHeight() / 2f;
                float radius = dp(6) / 2f;
                float position = thumbCenter();
                paint.setColor(inactiveColor);
                canvas.drawRoundRect(start, center - radius, end, center + radius, radius, radius, paint);
                paint.setColor(activeColor);
                if (input.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) start = position;
                else end = position;
                if (end > start) canvas.drawRoundRect(start, center - radius, end, center + radius, radius, radius, paint);
            }
        };
        addDecor(track, new FrameLayout.LayoutParams(-1, -1));

        whiteThumb = new View(context);
        GradientDrawable capsule = new GradientDrawable();
        capsule.setColor(Color.WHITE);
        capsule.setCornerRadius(height / 2f);
        whiteThumb.setBackground(capsule);
        whiteThumb.setElevation(dp(3));
        addDecor(whiteThumb, new FrameLayout.LayoutParams(width, height, Gravity.TOP | Gravity.START));
        spring = new SpringAnimation(whiteThumb, DynamicAnimation.SCALE_X)
                .setSpring(new SpringForce(1f).setStiffness(SpringForce.STIFFNESS_MEDIUM).setDampingRatio(.62f));
        spring.addUpdateListener((animation, scale, velocity) -> whiteThumb.setScaleY(scale));

        input = new AppCompatSeekBar(context) {
            @Override public boolean performClick() { return super.performClick(); }

            @Override public boolean onTouchEvent(MotionEvent event) {
                int action = event.getActionMasked();
                if (!isEnabled()) return super.onTouchEvent(event);
                if (action == MotionEvent.ACTION_DOWN) showLens();
                boolean handled = super.onTouchEvent(event);
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL || !handled) hideLens();
                return handled;
            }
        };
        input.setContentDescription(label);
        input.setThumb(null);
        input.setProgressDrawable(null);
        input.setBackground(null);
        input.setSplitTrack(false);
        input.setPadding(inset, 0, inset, 0);
        input.setMinimumHeight(dp(48));
        addView(input, new FrameLayout.LayoutParams(-1, -1));
        input.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seek, int progress, boolean fromUser) {
                positionThumb();
                if (listener != null) listener.onProgressChanged(seek, progress, fromUser);
            }
            @Override public void onStartTrackingTouch(SeekBar seek) {
                if (listener != null) listener.onStartTrackingTouch(seek);
            }
            @Override public void onStopTrackingTouch(SeekBar seek) {
                if (listener != null) listener.onStopTrackingTouch(seek);
            }
        });
    }

    private void addDecor(View view, FrameLayout.LayoutParams params) {
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addView(view, params);
    }

    void setMax(int maximum) { input.setMax(maximum); }
    void setProgress(int progress) { input.setProgress(progress); }
    void setOnSeekBarChangeListener(SeekBar.OnSeekBarChangeListener listener) { this.listener = listener; }

    @Override public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        if (input == null) return;
        input.setEnabled(enabled);
        track.setAlpha(enabled ? 1f : .55f);
        whiteThumb.setAlpha(enabled ? 1f : .7f);
        if (!enabled) hideLens();
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        positionThumb();
    }

    private float thumbCenter() {
        float fraction = input.getMax() == 0 ? 0f : (float) input.getProgress() / input.getMax();
        if (input.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) fraction = 1f - fraction;
        float start = Math.min(inset, getWidth() / 2f);
        return start + fraction * (getWidth() - 2f * start);
    }

    private void positionThumb() {
        float x = thumbCenter(), y = getHeight() / 2f;
        whiteThumb.setX(x - width / 2f);
        whiteThumb.setTranslationY(y - height / 2f);
        if (lens != null) {
            lens.setX(x - lens.getLayoutParams().width / 2f);
            lens.setTranslationY(y - lens.getLayoutParams().height / 2f);
            lens.invalidate();
        }
        track.invalidate();
    }

    private void showLens() {
        if (lens != null || reduceTransparency || Build.VERSION.SDK_INT < 33
                || GlassAccessibility.INSTANCE.prefersReducedTransparency(getContext())) return;
        spring.cancel();
        int lensWidth = Math.round(width * 1.3f);
        int lensHeight = Math.round(height * 1.3f);
        lens = new LiquidGlassView(getContext());
        lens.setMaterial(GlassMaterial.CLEAR);
        lens.setEnableAdaptiveTint(false);
        lens.setGlassTint(0x2effffff);
        lens.setCornerRadius(lensHeight / 2f);
        lens.setRefractionHeight(dp(6));
        lens.setEnableBackdropBlur(false);
        lens.setEnableChromaticAberration(false);
        lens.setEnableChromaticDispersion(true);
        lens.setDispersionThickness(dp(3));
        lens.setDispersionGain(1.5f);
        lens.setGlobalDownsampleFactor(1f);
        lens.setEnableEdgeHighlight(true);
        lens.setEnableShadow(false);
        lens.setEnablePressEffect(false);
        lens.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        addView(lens, indexOfChild(input), new FrameLayout.LayoutParams(lensWidth, lensHeight, Gravity.TOP | Gravity.START));
        lens.setCustomBackdropCapture(this::captureLensBackdrop);
        positionThumb();
        whiteThumb.setVisibility(INVISIBLE);
    }

    private Bitmap captureLensBackdrop(RectF bounds) {
        LiquidGlassView currentLens = lens;
        if (currentLens == null) return null;
        Bitmap sample = Bitmap.createBitmap(Math.max(1, Math.round(bounds.width())),
                Math.max(1, Math.round(bounds.height())), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(sample);
        // Transparent pixels outside the bare track were read as black by the lens.
        // Sample the visible wallpaper and card backgrounds before drawing the track.
        canvas.drawColor(surfaceColor);
        currentLens.getLocationInWindow(lensLocation);
        canvas.translate(-bounds.left - lensLocation[0], -bounds.top - lensLocation[1]);
        drawAncestorBackgrounds(canvas, this);
        track.getLocationInWindow(layerLocation);
        canvas.translate(layerLocation[0], layerLocation[1]);
        track.draw(canvas);
        return sample;
    }

    private void drawAncestorBackgrounds(Canvas canvas, View view) {
        if (view.getParent() instanceof View) drawAncestorBackgrounds(canvas, (View) view.getParent());
        if (view.getBackground() == null) return;
        view.getLocationInWindow(layerLocation);
        int state = canvas.save();
        canvas.translate(layerLocation[0], layerLocation[1]);
        canvas.clipRect(0, 0, view.getWidth(), view.getHeight());
        view.getBackground().draw(canvas);
        canvas.restoreToCount(state);
    }

    private void hideLens() {
        if (lens == null) return;

        removeView(lens);
        lens = null;
        boolean animate = isAttachedToWindow() && ValueAnimator.areAnimatorsEnabled();
        float scale = animate ? 1.3f : 1f;
        whiteThumb.setScaleX(scale);
        whiteThumb.setScaleY(scale);
        whiteThumb.setVisibility(VISIBLE);
        if (animate) spring.start();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        hideLens();
        spring.cancel();
        whiteThumb.setScaleX(1f);
        whiteThumb.setScaleY(1f);
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
