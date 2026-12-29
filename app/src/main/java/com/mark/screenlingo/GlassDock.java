package com.mark.screenlingo;

import android.content.Context;
import android.graphics.*;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A floating, original glass navigation component. Refracts only this app's layout,
 * never the device screen or another application. */
final class GlassDock extends FrameLayout {
    private final View content;
    private final Backdrop backdrop;
    private int accent=0xff075bc9, surface=0xffffffff, foreground=0xff171b24, selectedInk=0xff2457d6;
    private boolean dark,reduced;
    private boolean sensitive;
    private final DockMotion motion;
    private final Selection callback;
    private final Glyph[] glyphs=new Glyph[3];
    private final TextView[] captions=new TextView[3];
    private final LinearLayout[] items=new LinearLayout[3];
    private final String[] labels={"首页","翻译","设置"};
    private boolean pending, framePending, dragging;
    private long frameTime;
    private float downX, downY, dragOffset, dragVelocity;
    private int activePointer=-1, hovered=-1;
    private android.view.VelocityTracker tracker;
    private final Runnable frame=new Runnable(){
        @Override public void run(){
            framePending=false;
            if(!isAttachedToWindow()||!isShown()){frameTime=0;requestHighRate(false);return;}
            long now=System.nanoTime();
            float dt=frameTime==0?1f/120f:(now-frameTime)/1_000_000_000f;
            frameTime=now;
            boolean more=motion.advance(dt);
            renderMotion();
            if(more)scheduleFrame();else{frameTime=0;requestHighRate(false);}
        }
    };
    private void scheduleFrame(){
        if(framePending||!isAttachedToWindow()||!isShown())return;
        if(frameTime==0)requestHighRate(true);framePending=true;postOnAnimation(frame);
    }
    private void requestHighRate(boolean high){
        if(android.os.Build.VERSION.SDK_INT>=35){
            try {setRequestedFrameRate(high?View.REQUESTED_FRAME_RATE_CATEGORY_HIGH:View.REQUESTED_FRAME_RATE_CATEGORY_DEFAULT);}
            catch(LinkageError|RuntimeException ignored){}
        }
    }
    private float stride(){return Math.max(1,(getWidth()-2f*dp(5))/3f);}
    private float pos(float x){return (x-dp(5))/stride()-.5f;}
    private int nearest(float p){return Math.max(0,Math.min(2,Math.round(p)));}
    private void renderMotion(){
        float pressure=motion.visiblePressure();
        for(int i=0;i<3;i++){
            float amount=Math.max(0,1-Math.abs(motion.position-i));
            float weight=amount*amount*(3-2*amount);
            int color=mix(foreground,selectedInk,weight);
            glyphs[i].setColor(color);
            float scale=1f+.18f*pressure*weight+.045f*weight;
            glyphs[i].setScaleX(scale);glyphs[i].setScaleY(scale);
            captions[i].setTextColor(color);
            captions[i].setScaleX(1f+.075f*pressure*weight);captions[i].setScaleY(1f+.075f*pressure*weight);
        }
        backdrop.invalidate();
    }
    private static int mix(int a,int b,float t){
        return Color.rgb(Math.round(Color.red(a)+(Color.red(b)-Color.red(a))*t),
                         Math.round(Color.green(a)+(Color.green(b)-Color.green(a))*t),
                         Math.round(Color.blue(a)+(Color.blue(b)-Color.blue(a))*t));
    }
    void setSelection(int index){
        index=Math.max(0,Math.min(2,index));
        if(index==motion.target)return;
        if(!isShown()){motion.release(index,0);motion.position=index;motion.velocity=0;motion.pressure=0;motion.pressureVelocity=0;renderMotion();updateAccessibility();return;}
        motion.release(index,0);updateAccessibility();scheduleFrame();
    }
    private void updateAccessibility(){
        for(int i=0;i<3;i++){
            boolean selected=motion.target==i;
            items[i].setSelected(selected);
            items[i].setContentDescription(labels[i]+(selected?"，已选择":""));
        }
    }
    private void choose(int index,float velocity,boolean feedback){
        int old=motion.target;
        motion.release(index,velocity);
        updateAccessibility();renderMotion();scheduleFrame();
        if(index!=old&&feedback)performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
        callback.select(index);
    }
    @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e){
        // One owner for the full gesture, including the first event and rapid direction changes.
        return e.getActionMasked()==android.view.MotionEvent.ACTION_DOWN;
    }
    @Override public boolean onTouchEvent(android.view.MotionEvent e){
        final int action=e.getActionMasked();
        if(action==android.view.MotionEvent.ACTION_DOWN){
            if(tracker!=null)tracker.recycle();
            tracker=android.view.VelocityTracker.obtain();tracker.addMovement(e);
            activePointer=e.getPointerId(0);downX=e.getX();downY=e.getY();
            dragging=false;hovered=nearest(motion.position);dragVelocity=0;
            float finger=pos(downX);
            dragOffset=Math.abs(finger-motion.position)<.6f?motion.position-finger:0;
            motion.hold();renderMotion();scheduleFrame();
            getParent().requestDisallowInterceptTouchEvent(true);return true;
        }
        if(activePointer<0)return true;
        if(tracker!=null)tracker.addMovement(e);
        int index=e.findPointerIndex(activePointer);
        if(action==android.view.MotionEvent.ACTION_POINTER_UP&&e.getPointerId(e.getActionIndex())==activePointer){
            motion.release(motion.target,0);finishGesture();scheduleFrame();return true;
        }
        if(index<0||action==android.view.MotionEvent.ACTION_CANCEL){
            motion.release(motion.target,0);finishGesture();scheduleFrame();return true;
        }
        float x=e.getX(index),y=e.getY(index);
        if(action==android.view.MotionEvent.ACTION_MOVE){
            if(!dragging&&Math.abs(x-downX)>dp(4))dragging=true;
            if(dragging){
                tracker.computeCurrentVelocity(1000);
                dragVelocity=tracker.getXVelocity(activePointer)/stride();
                motion.drag(DockMotion.elastic(pos(x)+dragOffset),dragVelocity);
                int current=nearest(motion.position);
                if(current!=hovered){hovered=current;performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);}
                renderMotion();scheduleFrame();
            }
            return true;
        }
        if(action==android.view.MotionEvent.ACTION_UP){
            int target=dragging?nearest(DockMotion.elastic(pos(x)+dragOffset)):nearest(pos(x));
            if(dragging){tracker.computeCurrentVelocity(1000);dragVelocity=tracker.getXVelocity(activePointer)/stride();motion.drag(DockMotion.elastic(pos(x)+dragOffset),dragVelocity);}
            if(!dragging&&Math.abs(y-downY)>dp(16)){target=motion.target;}
            boolean tap=!dragging;
            finishGesture();if(tap)performClick();choose(target,tap?0:dragVelocity,tap);return true;
        }
        return true;
    }
    private void finishGesture(){
        activePointer=-1;dragging=false;
        if(tracker!=null){tracker.recycle();tracker=null;}
        if(getParent()!=null)getParent().requestDisallowInterceptTouchEvent(false);
    }
    @Override public boolean performClick(){super.performClick();return true;}
    @Override protected void onDetachedFromWindow(){
        removeCallbacks(frame);framePending=false;frameTime=0;pending=false;finishGesture();backdrop.image=null;backdrop.optical=null;super.onDetachedFromWindow();
    }

    @Override protected void onVisibilityChanged(View changedView,int visibility){
        super.onVisibilityChanged(changedView,visibility);
        if(backdrop==null)return;
        if(!isShown()){removeCallbacks(frame);framePending=false;frameTime=0;requestHighRate(false);finishGesture();motion.release(motion.target,0);motion.position=motion.target;motion.pressure=0;motion.pressureVelocity=0;backdrop.image=null;backdrop.optical=null;}
        else{renderMotion();refresh();}
    }
    interface Selection { void select(int page); }
    GlassDock(Context c,View content,int active,Selection selection){
        super(c);this.content=content;this.callback=selection;motion=new DockMotion(active);
        setClipChildren(false);setClipToPadding(false);setClickable(true);
        setOutlineProvider(new ViewOutlineProvider(){
            @Override public void getOutline(View view,Outline outline){
                if(view.getWidth()>0&&view.getHeight()>0)outline.setRoundRect(0,0,view.getWidth(),view.getHeight(),dp(33));
            }
        });
        setElevation(dp(2));setBackgroundColor(Color.TRANSPARENT);
        backdrop=new Backdrop(c);addView(backdrop,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout row=new LinearLayout(c);row.setGravity(Gravity.CENTER);row.setPadding(dp(5),dp(4),dp(5),dp(4));
        addView(row,new FrameLayout.LayoutParams(-1,-1));
        for(int i=0;i<3;i++){
            final int index=i;
            LinearLayout item=new LinearLayout(c);item.setGravity(Gravity.CENTER);item.setOrientation(LinearLayout.VERTICAL);
            item.setClickable(true);item.setFocusable(true);items[i]=item;
            Glyph glyph=new Glyph(c,i);glyphs[i]=glyph;item.addView(glyph,new LinearLayout.LayoutParams(dp(25),dp(25)));
            TextView label=new TextView(c);captions[i]=label;label.setText(labels[i]);label.setTextSize(11.5f);
            label.setGravity(Gravity.CENTER);label.setSingleLine(true);label.setIncludeFontPadding(false);
            label.setTypeface(Typeface.DEFAULT,Typeface.BOLD);label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(3);item.addView(label,lp);
            row.addView(item,new LinearLayout.LayoutParams(0,-1,1));
            item.setOnClickListener(v->choose(index,0,true));
        }
        updateAccessibility();renderMotion();
        addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{renderMotion();refresh();scheduleFrame();});
    }

    void setAppearance(boolean dark,int surface,int accent,int ink,boolean reduced){
        this.dark=dark;this.surface=surface;this.accent=accent;this.foreground=ink;this.reduced=reduced;
        selectedInk=GlassPolicy.foreground(accent,surface,backdrop.selectedColor(),dark,reduced);
        renderMotion();refresh();
    }
    void setSensitive(boolean value){
        sensitive=value;
        if(value){backdrop.image=null;backdrop.optical=null;backdrop.invalidate();}
        else refresh();
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void refresh(){
        if(sensitive||android.os.Build.VERSION.SDK_INT<31||pending||!isAttachedToWindow()||!isShown())return;
        pending=true;
        postOnAnimation(()->{pending=false;if(!sensitive&&isAttachedToWindow()&&isShown())backdrop.sample();});
    }
    /** A single render view owns both the rail and its selected lens. */
    private final class Backdrop extends View {
        private Bitmap image;
        private float pad;
        private int[] pixels,work;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final RectF rail=new RectF(),selected=new RectF(),edge=new RectF();
        private final Path clip=new Path();
                private final int[] loc=new int[2],sourceLoc=new int[2];
        private OpticalShader optical;
        private boolean opticalFailed;
        Backdrop(Context c){super(c);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void sample(){
            int w=getWidth(),h=getHeight();
            if(sensitive||android.os.Build.VERSION.SDK_INT<31||w<1||h<1||content.getWidth()<1||content.getHeight()<1)return;
            pad=dp(18);
            float aw=w+2*pad,ah=h+2*pad;
            float factor=Math.min(.58f,Math.min(480f/aw,180f/ah));
            int ow=Math.max(1,Math.round(aw*factor)),oh=Math.max(1,Math.round(ah*factor));
            try{
                if(image==null||image.getWidth()!=ow||image.getHeight()!=oh)
                    image=Bitmap.createBitmap(ow,oh,Bitmap.Config.ARGB_8888);
                image.eraseColor(surface);
                getLocationInWindow(loc);content.getLocationInWindow(sourceLoc);
                Canvas capture=new Canvas(image);capture.scale(ow/aw,oh/ah);
                capture.translate(sourceLoc[0]-loc[0]+pad,sourceLoc[1]-loc[1]+pad);
                content.draw(capture);
                // Filter the original scene once before any optical warp. This eliminates
                // crisp ghost text in both the rail and the selection, without layering samples.
                int count=ow*oh;
                if(pixels==null||pixels.length!=count){pixels=new int[count];work=new int[count];}
                image.getPixels(pixels,0,ow,0,0,ow,oh);
                int radius=Math.max(1,Math.round(dp(5.5f)*factor));
                for(int pass=0;pass<2;pass++){box(pixels,work,ow,oh,radius,true);box(work,pixels,ow,oh,radius,false);}
                image.setPixels(pixels,0,ow,0,0,ow,oh);
            }catch(RuntimeException ex){image=null;optical=null;}
            invalidate();
        }
        private void box(int[] a,int[] b,int w,int h,int r,boolean horiz){
            int lines=horiz?h:w,n=horiz?w:h,step=horiz?1:w,div=2*r+1;
            for(int line=0;line<lines;line++){
                int base=horiz?line*w:line,rs=0,gs=0,bs=0;
                for(int k=-r;k<=r;k++){int v=a[base+Math.max(0,Math.min(n-1,k))*step];rs+=(v>>16)&255;gs+=(v>>8)&255;bs+=v&255;}
                for(int i=0;i<n;i++){
                    b[base+i*step]=0xff000000|(rs/div<<16)|(gs/div<<8)|(bs/div);
                    int left=a[base+Math.max(0,i-r)*step],right=a[base+Math.min(n-1,i+r+1)*step];
                    rs+=((right>>16)&255)-((left>>16)&255);gs+=((right>>8)&255)-((left>>8)&255);bs+=(right&255)-(left&255);
                }
            }
        }
        private int selectedColor(){return mix(surface,accent,dark?.22f:.18f);}
        private int withAlpha(int color,int alpha){return (color&0xffffff)|(alpha<<24);}
        private final RectF imageRect=new RectF();
        private void drawBlur(Canvas c,Bitmap b,float w,float h){
            clip.reset();clip.addRoundRect(rail,h/2,h/2,Path.Direction.CW);
            int save=c.save();c.clipPath(clip);
            imageRect.set(-pad,-pad,w+pad,h+pad);p.setColor(Color.WHITE);c.drawBitmap(b,null,imageRect,p);
            p.setColor(withAlpha(surface,Math.round(255*GlassPolicy.railAlpha(reduced,dark))));c.drawRoundRect(rail,h/2,h/2,p);
            p.setColor(withAlpha(selectedColor(),Math.round(255*GlassPolicy.lensAlpha(reduced))));c.drawRoundRect(selected,selected.height()/2,selected.height()/2,p);
            c.restoreToCount(save);
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth(),h=getHeight();if(w<2||h<2)return;
            float pressure=motion.visiblePressure(),travel=Math.min(1,Math.abs(motion.velocity)/4f);
            float center=dp(5)+(motion.position+.5f)*stride();
            float halfWidth=Math.min(w*.49f,(stride()-dp(6))*.5f*(1+.16f*pressure+.09f*travel));
            float halfHeight=Math.min(h/2-dp(2),(h-dp(12))*.5f*(1+.17f*pressure-.045f*travel));
            center=Math.max(halfWidth+dp(1),Math.min(w-halfWidth-dp(1),center));
            rail.set(0,0,w,h);selected.set(center-halfWidth,h/2-halfHeight,center+halfWidth,h/2+halfHeight);
            p.setStyle(Paint.Style.FILL);p.setShader(null);
            boolean done=false;
            int tier=GlassPolicy.tier(android.os.Build.VERSION.SDK_INT,c.isHardwareAccelerated());
            boolean refracted=false;
            if(!sensitive&&image!=null&&tier!=GlassPolicy.SOLID){
                if(android.os.Build.VERSION.SDK_INT>=33&&tier==GlassPolicy.REFRACTION&&!opticalFailed){
                    try{
                        if(optical==null)optical=new OpticalShader();
                        p.setShader(optical.configure(image,selected,w,h,pad,getResources().getDisplayMetrics().density,pressure,selectedColor(),surface,GlassPolicy.railAlpha(reduced,dark),GlassPolicy.lensAlpha(reduced),dark));
                        p.setColor(Color.WHITE);c.drawRoundRect(rail,h/2,h/2,p);done=true;refracted=true;
                    }catch(RuntimeException|LinkageError ex){opticalFailed=true;android.util.Log.w("GlassDock","GPU fallback",ex);}
                    finally{p.setShader(null);}
                }
                if(!done){drawBlur(c,image,w,h);done=true;}
            }
            if(!done){
                p.setColor(surface);c.drawRoundRect(rail,h/2,h/2,p);
                p.setColor(selectedColor());c.drawRoundRect(selected,halfHeight,halfHeight,p);
            }
            if(!refracted)return;
            // One subtle outline per physical boundary. No duplicate inner specular strokes.
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1,dp(.8f)));
            edge.set(rail);edge.inset(dp(.6f),dp(.6f));
            p.setShader(new LinearGradient(0,0,0,h,new int[]{dark?0x88ffffff:0xcfffffff,0x22777777,dark?0x28ffffff:0x36777777},null,Shader.TileMode.CLAMP));
            c.drawRoundRect(edge,h/2-dp(.6f),h/2-dp(.6f),p);
            edge.set(selected);edge.inset(dp(.6f),dp(.6f));
            p.setShader(new LinearGradient(0,selected.top,0,selected.bottom,new int[]{dark?0x65ffffff:0x9affffff,0x08777777,dark?0x22ffffff:0x20777777},null,Shader.TileMode.CLAMP));
            c.drawRoundRect(edge,halfHeight-dp(.6f),halfHeight-dp(.6f),p);
            p.setShader(null);p.setStyle(Paint.Style.FILL);
        }
    }
    private final class Glyph extends View {
        private final int icon;private int color=0xff4c5056;
        private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(Context c,int icon){super(c);this.icon=icon;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void setColor(int value){if(color!=value){color=value;invalidate();}}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            int save=canvas.save();canvas.scale(getWidth()/26f,getHeight()/26f);
            p.setColor(color);p.setStrokeWidth(1.8f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);
            if(icon==0){
                Path house=new Path();house.moveTo(3,12);house.lineTo(13,3.8f);house.lineTo(23,12);house.moveTo(5.7f,10.4f);house.lineTo(5.7f,22);house.lineTo(10.5f,22);house.lineTo(10.5f,15.7f);house.lineTo(15.5f,15.7f);house.lineTo(15.5f,22);house.lineTo(20.3f,22);house.lineTo(20.3f,10.4f);canvas.drawPath(house,p);
            }else if(icon==1){
                canvas.drawRoundRect(2.6f,3.3f,15.2f,15.9f,3.5f,3.5f,p);
                canvas.drawRoundRect(12f,11.5f,23.5f,23f,3.5f,3.5f,p);
                p.setStyle(Paint.Style.FILL);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(9.5f);p.setTextAlign(Paint.Align.CENTER);canvas.drawText("A",8.8f,12.7f,p);p.setTextSize(8.2f);canvas.drawText("中",17.8f,20.5f,p);
            }else{
                Path gear=new Path();for(int i=0;i<48;i++){double a=Math.PI*2*i/48;float radius=(i%6<3)?10.6f:8.3f;float x=13+(float)Math.cos(a)*radius,y=13+(float)Math.sin(a)*radius;if(i==0)gear.moveTo(x,y);else gear.lineTo(x,y);}gear.close();canvas.drawPath(gear,p);canvas.drawCircle(13,13,4,p);
            }
            canvas.restoreToCount(save);
        }
    }
}
