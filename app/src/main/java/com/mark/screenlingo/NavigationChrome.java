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
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.navigation.NavigationBarView;

/** Two visual implementations of a single navigation controller. The glass
 * overlay is a separate sibling layer, and only contentHost is sampled. */
final class NavigationChrome {
    static final int MATERIAL=0, GLASS=1;
    private final Context context;
    private final FrameLayout root, overlay;
    private final LinearLayout column;
    private final BottomNavigationView material;
    private final GlassDock glass;
    private final View gestureSurface;
    private final Selection selection;
    private final Runnable layoutChanged;
    private Insets safe=Insets.NONE, ime=Insets.NONE;
    private boolean keyboard, floating, isGlass, updating, sensitive;
    private int surface=Color.WHITE;
    interface Selection { void select(int index); }

    NavigationChrome(Context context, FrameLayout root, LinearLayout column,
                     FrameLayout contentHost, int initial, Selection selection, Runnable layoutChanged){
        this.context=context;this.root=root;this.column=column;this.selection=selection;this.layoutChanged=layoutChanged;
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
        glass=new GlassDock(context,contentHost,Math.max(0,Math.min(2,initial)),selection::select);
        overlay.addView(glass,new FrameLayout.LayoutParams(dp(320),dp(64),Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL));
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
        glass.setAppearance(dark,surface,accent,ink,reduceTransparency);
        updateGeometry();refresh();
    }
    void setInsets(Insets safe,Insets ime,boolean keyboard){
        this.safe=safe;this.ime=ime;this.keyboard=keyboard;updateGeometry();refresh();
    }
    private void updateGeometry(){
        int width=Math.max(1,(root.getWidth()>0?root.getWidth():context.getResources().getDisplayMetrics().widthPixels)-safe.left-safe.right);
        column.setPadding(safe.left,safe.top,safe.right,keyboard?Math.max(safe.bottom,ime.bottom):0);
        material.setVisibility(!isGlass&&!keyboard?View.VISIBLE:View.GONE);
        overlay.setVisibility(isGlass&&!keyboard?View.VISIBLE:View.GONE);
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
        int bottom=keyboard?0:safe.bottom;
        if(gestureSurface.getLayoutParams().height!=bottom){gestureSurface.getLayoutParams().height=bottom;gestureSurface.requestLayout();}
        gestureSurface.setBackgroundColor(isGlass||floating?Color.TRANSPARENT:surface);
        layoutChanged.run();
    }
    /** Extra scrollable padding, not reserved viewport: content may pass beneath the glass. */
    int scrollClearance(){return isGlass&&!keyboard?dp(80):0;}
    void setSelected(int index){
        index=Math.max(0,Math.min(2,index));
        updating=true;material.setSelectedItemId(901+index);updating=false;
        glass.setSelection(index);
    }
    void setSensitive(boolean value){sensitive=value;glass.setSensitive(value);}
    void refresh(){if(isGlass&&!keyboard&&!sensitive)glass.refresh();}
    private int dp(float value){return Math.round(value*context.getResources().getDisplayMetrics().density);}
    private static int mix(int a,int b,float t){return Color.rgb(Math.round(Color.red(a)+(Color.red(b)-Color.red(a))*t),Math.round(Color.green(a)+(Color.green(b)-Color.green(a))*t),Math.round(Color.blue(a)+(Color.blue(b)-Color.blue(a))*t));}
}
