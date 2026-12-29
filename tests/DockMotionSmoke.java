package com.mark.screenlingo;
public final class DockMotionSmoke {
    private static void check(boolean p,String m){if(!p)throw new AssertionError(m);}
    public static void main(String[] args){
        for(int hz:new int[]{30,60,90,120,144}){
            float step=1f/hz;
            for(int from=0;from<3;from++)for(int to=0;to<3;to++){
                DockMotion m=new DockMotion(from);m.hold();
                for(int i=0;i<hz/4;i++)m.advance(step);
                check(m.visiblePressure()>.93f,"pressure");
                m.drag(to,3.5f);check(m.position==to,"immediate direct tracking");
                m.release(to,3.5f);
                for(int i=0;i<hz;i++){m.advance(step);check(Float.isFinite(m.position),"finite");}
                check(m.position==to&&m.pressure==0,"settled "+hz);
                m.release(from,-1.0f);
                for(int i=0;i<hz;i++)m.advance(step);
                check(m.position==from,"tap spring");
                m.hold();m.drag(1.42f,-2f);m.release(1,-2);
                for(int i=0;i<hz;i++)m.advance(step);
                check(m.position==1,"rapid interruption");
            }
        }
        check(DockMotion.elastic(-100)>-.101f,"left elastic");
        check(DockMotion.elastic(100)<2.101f,"right elastic");
        System.out.println("PASS 45 spring cases at 30–144 Hz (tracking, snapping, rapid changes, cancellation-safe bounds)");
    }
}
