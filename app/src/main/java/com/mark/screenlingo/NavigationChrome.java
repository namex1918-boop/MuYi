package com.mark.screenlingo;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import com.example.liquidglass.LiquidGlassTabBar;
import com.example.liquidglass.LiquidGlassView;
import com.example.liquidglass.GlassMaterial;
import com.example.liquidglass.GlassAccessibility;
import com.example.liquidglass.GlassAccessibilityMode;

/** Retains the native glass segmented control; the retired bottom navigation is not allocated. */
final class NavigationChrome {
    static final int MATERIAL=0, GLASS=1;
    /** Styling only. Library v2.0.11 has a nested glass droplet but no public droplet
     * appearance property. Discover its direct child by type, never by index or reflection.
     * The library continues to own the rendering, touch handling and animation. */
    static final class StyledGlassTabBar extends LiquidGlassTabBar {
        private int selectedColor=0xff2457d6,normalColor=0xff5f6775;
        private boolean dark,segmentMode;
        StyledGlassTabBar(Context c){super(c);}
        void setSegmentMode(boolean enabled){segmentMode=enabled;setClipChildren(!enabled);setClipToPadding(!enabled);applyForeground();}
        @Override public boolean dispatchTouchEvent(android.view.MotionEvent event){
            if(segmentMode&&event.getActionMasked()==android.view.MotionEvent.ACTION_DOWN&&getParent()!=null)getParent().requestDisallowInterceptTouchEvent(true);
            boolean handled=super.dispatchTouchEvent(event);
            if(segmentMode&&(event.getActionMasked()==android.view.MotionEvent.ACTION_UP||event.getActionMasked()==android.view.MotionEvent.ACTION_CANCEL)&&getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
            return handled;
        }
        void applyAppearance(boolean dark,boolean reduce,int accent,int muted){
            this.dark=dark;selectedColor=accent;normalColor=muted;
            boolean opaque=reduce||GlassAccessibility.INSTANCE.prefersReducedTransparency(getContext());
            GlassAccessibilityMode mode=opaque?GlassAccessibilityMode.FORCE_OPAQUE:GlassAccessibilityMode.AUTO;
            setEnableAdaptiveTint(false);
            setMaterial(dark?GlassMaterial.REGULAR:GlassMaterial.CLEAR);
            // v2.0.11 adds an extra black 20% tint when overLight=true, even with
            // adaptive tint off. Keep its normal optical surface light; use the
            // actual light/dark flag for opaque accessibility fallback only.
            setOverLight(!dark&&opaque);
            setGlassTint(dark?0x29232936:0x4DFFFFFF);
            setEnableEdgeHighlight(true);setEnableShadow(false);
            setAccessibilityMode(mode);
            setSelectedTintColor(accent);
            for(int i=0;i<getChildCount();i++)if(getChildAt(i) instanceof LiquidGlassView){
                LiquidGlassView drop=(LiquidGlassView)getChildAt(i);
                // REGULAR without blur or adaptive tint avoids a second CLEAR dim layer.
                drop.setMaterial(GlassMaterial.REGULAR);drop.setEnableAdaptiveTint(false);
                drop.setOverLight(!dark&&opaque);drop.setGlassTint(segmentMode?(dark?0x405779b5:0x332457d6):(dark?0x18374761:0x20FFFFFF));
                drop.setEnableBackdropBlur(false);drop.setEnableEdgeHighlight(true);
                drop.setEnableShadow(false);drop.setAccessibilityMode(mode);
            }
            applyForeground();invalidate();
        }
        void applyForeground(){
            // Tab containers are a direct LinearLayout child in the pinned library version.
            for(int i=0;i<getChildCount();i++)if(getChildAt(i) instanceof LinearLayout){
                LinearLayout row=(LinearLayout)getChildAt(i);
                for(int j=0;j<row.getChildCount();j++){
                    View tab=row.getChildAt(j);if(!(tab instanceof LinearLayout))continue;
                    LinearLayout item=(LinearLayout)tab;
                    if(segmentMode)item.setGravity(Gravity.CENTER);
                    int color=j==getSelectedIndex()?selectedColor:normalColor;
                    for(int k=0;k<item.getChildCount();k++){
                        View view=item.getChildAt(k);
                        if(view instanceof android.widget.ImageView)((android.widget.ImageView)view).setImageTintList(ColorStateList.valueOf(color));
                        else if(view instanceof android.widget.TextView){android.widget.TextView label=(android.widget.TextView)view;label.setTextColor(color);if(segmentMode){label.setGravity(Gravity.CENTER);label.setEllipsize(android.text.TextUtils.TruncateAt.END);}}
                    }
                }
            }
        }
    }
}
