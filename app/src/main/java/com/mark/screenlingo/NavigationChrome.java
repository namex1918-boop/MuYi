package com.mark.screenlingo;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import androidx.core.graphics.Insets;
import androidx.core.content.ContextCompat;
import com.example.liquidglass.LiquidGlassTabBar;
import com.example.liquidglass.LiquidGlassView;
import com.example.liquidglass.GlassMaterial;
import com.example.liquidglass.GlassAccessibility;
import com.example.liquidglass.GlassAccessibilityMode;
import java.util.Arrays;
import kotlin.Unit;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationBarView;

/** Two visual implementations of a single navigation controller. The glass
 * overlay is a separate sibling layer, and only the full-window backdropHost is sampled. */
final class NavigationChrome {
    static final int MATERIAL=0, GLASS=1;
    private final Context context;
    private final FrameLayout root, overlay;
    private final LinearLayout column;
    private final BottomNavigationView material;
    private final StyledGlassTabBar glass;
    private final FrameLayout contentHost,backdropHost;
    private final View gestureSurface;
    private final Selection selection;
    private final Runnable layoutChanged;
    private Insets safe=Insets.NONE, ime=Insets.NONE;
    private boolean keyboard, floating, isGlass, updating, sensitive, homeMode;
    private int surface=Color.WHITE;
    interface Selection { void select(int index); }

    NavigationChrome(Context context, FrameLayout root, LinearLayout column,
                     FrameLayout contentHost,FrameLayout backdropHost, int initial, Selection selection, Runnable layoutChanged){
        this.context=context;this.root=root;this.column=column;this.contentHost=contentHost;this.backdropHost=backdropHost;this.selection=selection;this.layoutChanged=layoutChanged;
        material=new BottomNavigationView(context);
        material.getMenu().add(0,901,0,"首页").setIcon(R.drawable.ic_nav_home);
        material.getMenu().add(0,902,1,"翻译").setIcon(R.drawable.ic_nav_translate);
        material.getMenu().add(0,903,2,"设置").setIcon(R.drawable.ic_nav_settings);
        material.setLabelVisibilityMode(NavigationBarView.LABEL_VISIBILITY_LABELED);
        material.setItemActiveIndicatorEnabled(true);material.setElevation(0);
        material.setOnItemSelectedListener(item->{if(!updating)selection.select(item.getItemId()-901);return true;});
        material.setOnItemReselectedListener(item->{if(!updating)selection.select(item.getItemId()-901);});
        column.addView(material,new LinearLayout.LayoutParams(-1,-2));
        gestureSurface=new View(context);column.addView(gestureSurface,new LinearLayout.LayoutParams(-1,0));
        overlay=new FrameLayout(context);overlay.setClipChildren(false);overlay.setClipToPadding(false);
        overlay.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        root.addView(overlay,new FrameLayout.LayoutParams(-1,-1));
        glass=new StyledGlassTabBar(context);
        glass.setTabs(Arrays.asList(
            new LiquidGlassTabBar.TabItem("首页",ContextCompat.getDrawable(context,R.drawable.ic_nav_home)),
            new LiquidGlassTabBar.TabItem("翻译",ContextCompat.getDrawable(context,R.drawable.ic_nav_translate)),
            new LiquidGlassTabBar.TabItem("设置",ContextCompat.getDrawable(context,R.drawable.ic_nav_settings))));
        glass.setSelectedIndex(Math.max(0,Math.min(2,initial)));
        glass.setOnTabSelected(index->{glass.applyForeground();if(!updating&&glassActive())selection.select(index);return Unit.INSTANCE;});
        glass.setLayoutParams(new FrameLayout.LayoutParams(dp(320),-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
        glass.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(b-t!=ob-ot)layoutChanged.run();
        });
        overlay.setVisibility(View.GONE);
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol||b-t!=ob-ot){updateGeometry();refresh();}
        });
        contentHost.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->refresh());
        contentHost.getViewTreeObserver().addOnGlobalLayoutListener(this::refresh);
    }
    void apply(int style,boolean materialFloating,boolean reduceTransparency,boolean dark,int surface,int accent,int muted,int ink){
        isGlass=style==GLASS;floating=materialFloating;this.surface=surface;
        ColorStateList tint=new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent,muted});
        material.setItemIconTintList(tint);material.setItemTextColor(tint);
        material.setItemActiveIndicatorColor(ColorStateList.valueOf(mix(surface,accent,.14f)));
        GradientDrawable background=new GradientDrawable();background.setColor(surface);background.setCornerRadius(floating?dp(24):0);
        material.setBackground(background);
        glass.applyAppearance(dark,reduceTransparency,accent,muted);
        updateGeometry();refresh();
    }
    void setInsets(Insets safe,Insets ime,boolean keyboard){
        this.safe=safe;this.ime=ime;this.keyboard=keyboard;updateGeometry();refresh();
    }
    void setHomeMode(boolean value){if(homeMode!=value){homeMode=value;updateGeometry();refresh();}}
    private boolean glassActive(){return isGlass&&!keyboard&&!sensitive&&!homeMode;}
    private void updateGeometry(){
        int width=Math.max(1,(root.getWidth()>0?root.getWidth():context.getResources().getDisplayMetrics().widthPixels)-safe.left-safe.right);
        column.setPadding(safe.left,safe.top,safe.right,keyboard||homeMode?Math.max(safe.bottom,ime.bottom):0);
        boolean active=glassActive();
        material.setVisibility(!active&&!keyboard&&!homeMode?View.VISIBLE:View.GONE);
        overlay.setVisibility(active?View.VISIBLE:View.GONE);
        // Detach while off-screen or on a secure page: stops library capture, sensors and callbacks.
        if(active&&glass.getParent()==null){
            // The full-window plane includes wallpaper and scrolling content, but never the overlay.
            glass.setBackdropSource(backdropHost);
            glass.setEnableDynamicBackground(true);
            overlay.addView(glass);
        }else if(!active&&glass.getParent()==overlay){
            glass.setEnableDynamicBackground(false);
            glass.setEnableAdaptiveTint(false);
            overlay.removeView(glass);
            glass.setBackdropSource(null);
        }
        overlay.setPadding(safe.left,safe.top,safe.right,safe.bottom);
        LinearLayout.LayoutParams mp=(LinearLayout.LayoutParams)material.getLayoutParams();
        int mw=floating?Math.max(1,Math.min(dp(360),width-dp(32))):-1;
        int margin=floating?dp(8):0;
        if(mp.width!=mw||mp.topMargin!=margin||mp.leftMargin!=(floating?dp(16):0)){
            mp.width=mw;mp.gravity=Gravity.CENTER_HORIZONTAL;mp.setMargins(floating?dp(16):0,margin,floating?dp(16):0,margin);material.setLayoutParams(mp);
        }
        FrameLayout.LayoutParams gp=(FrameLayout.LayoutParams)glass.getLayoutParams();
        int gw=Math.max(1,Math.min(dp(336),width-dp(32)));
        if(gp.width!=gw||gp.bottomMargin!=dp(8)){gp.width=gw;gp.bottomMargin=dp(8);glass.setLayoutParams(gp);}
        int bottom=keyboard||active||homeMode?0:safe.bottom;
        if(gestureSurface.getLayoutParams().height!=bottom){gestureSurface.getLayoutParams().height=bottom;gestureSurface.requestLayout();}
        gestureSurface.setBackgroundColor(active||floating?Color.TRANSPARENT:surface);
        layoutChanged.run();
    }
    /** Extra scrollable padding, not reserved viewport: content may pass beneath the glass. */
    int scrollClearance(){return glassActive()?Math.max(dp(80),glass.getHeight()+dp(16))+safe.bottom:0;}
    void setSelected(int index){
        index=Math.max(0,Math.min(2,index));
        updating=true;
        try{
            if(material.getSelectedItemId()!=901+index)material.setSelectedItemId(901+index);
            if(glass.getSelectedIndex()!=index)glass.setSelectedIndex(index);
            glass.applyForeground();
        }finally{updating=false;}
    }
    void setSensitive(boolean value){
        if(sensitive==value)return;
        sensitive=value;updateGeometry();refresh();
    }
    void refresh(){if(glassActive()&&glass.getParent()==overlay)glass.invalidate();}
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
    private int dp(float value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
    private static int mix(int a,int b,float t){return Color.rgb(Math.round(Color.red(a)+(Color.red(b)-Color.red(a))*t),Math.round(Color.green(a)+(Color.green(b)-Color.green(a))*t),Math.round(Color.blue(a)+(Color.blue(b)-Color.blue(a))*t));}
}
