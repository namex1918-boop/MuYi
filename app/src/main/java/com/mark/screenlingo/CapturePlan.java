package com.mark.screenlingo;

/** Immutable capture requirements, independent of engine and UI. */
final class CapturePlan {
    final boolean screen, voice, microphone;
    CapturePlan(boolean screen, boolean voice, boolean microphone) {
        this.screen=screen; this.voice=voice; this.microphone=voice&&microphone;
    }
    boolean valid(){return screen||voice;}
    boolean needsProjection(){return screen||(voice&&!microphone);}
}
