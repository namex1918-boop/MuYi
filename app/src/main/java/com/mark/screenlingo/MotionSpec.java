package com.mark.screenlingo;

/** Shared, testable motion policy. No reference to the translation pipeline. */
final class MotionSpec {
    static final float PRESS_SCALE=0.96f;
    static final float PRESS_STIFFNESS=900f;
    static final float PRESS_DAMPING=0.82f;
    static final int PAGE_DISTANCE_DP=24;
    static final int PAGE_DURATION_MS=250;
    private MotionSpec(){}
    static int direction(int fromTab,int fromDepth,int toTab,int toDepth){
        int tab=Integer.compare(toTab,fromTab);
        return tab!=0?tab:Integer.compare(toDepth,fromDepth);
    }
    static boolean animatePage(boolean enabled,boolean hasPrevious,int from,int to){
        return enabled&&hasPrevious&&from!=to;
    }
    static boolean preserveOutgoing(boolean oldSensitive,boolean newSensitive){
        return !oldSensitive&&!newSensitive;
    }
}
