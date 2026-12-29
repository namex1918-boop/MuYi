package com.mark.screenlingo;

/** Frame-rate-independent press and snap simulation shared by the dock and JVM tests. */
final class DockMotion {
    float position, velocity, pressure, pressureVelocity;
    int target;
    boolean held;
    DockMotion(int initial) { target=initial; position=initial; }
    void hold() { held=true; velocity=0; }
    void drag(float next, float speed) {
        position=next;
        velocity=Math.max(-5,Math.min(5,speed));
    }
    void release(int next, float speed) {
        held=false; target=Math.max(0,Math.min(2,next));
        velocity=Math.max(-4,Math.min(4,speed));
    }
    boolean advance(float elapsed) {
        // Fixed small steps make the spring stable across 60/90/120 Hz and long frames.
        float dt=Math.max(0,Math.min(.048f,elapsed));
        while(dt>.000001f){
            float step=Math.min(dt,1f/240f);dt-=step;
            if(held)velocity*=Math.max(0,1f-12f*step);
            else{
                velocity+=(350f*(target-position)-30f*velocity)*step;
                position+=velocity*step;
            }
            pressureVelocity+=(600f*((held?1f:0f)-pressure)-43f*pressureVelocity)*step;
            pressure+=pressureVelocity*step;
        }
        if(held&&Math.abs(velocity)<.01f)velocity=0;
        if(!held&&Math.abs(target-position)<.001f&&Math.abs(velocity)<.012f){position=target;velocity=0;}
        if(Math.abs((held?1:0)-pressure)<.001f&&Math.abs(pressureVelocity)<.012f){pressure=held?1:0;pressureVelocity=0;}
        return (held?pressure!=1||velocity!=0:position!=target||velocity!=0||pressure!=0||pressureVelocity!=0);
    }
    float visiblePressure(){return Math.max(0,Math.min(1,pressure));}
    static float elastic(float p){
        if(p<0)return -.10f*(1f-1f/(1f-p*4f));
        if(p>2)return 2+.10f*(1f-1f/(1f+(p-2)*4f));
        return p;
    }
}
