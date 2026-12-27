package com.limelight.lunimbo.video;

/** Notices that the screen no longer shows every frame of the stream, and says when to ask again. */
public final class HzWatch {
    private final float fps;
    // Written by the ScreenHz thread, read at the end of the stream
    private volatile float lowHz = -1f;
    private volatile float afterHz = -1f;

    public HzWatch(float fps) {
        this.fps = fps;
    }

    /** With each measure of the screen. True, once per stream, if its rate has to be asked for again. */
    public boolean onSample(float hz) {
        if (hz <= 0) {
            return false;
        }
        if (lowHz > 0) {
            if (afterHz < 0) {
                afterHz = hz;
            }
            return false;
        }
        if (hz < fps * 0.9f) {
            lowHz = hz;
            return true;
        }
        return false;
    }

    /** For the report; empty if the screen never went below the stream. */
    public String text() {
        if (lowHz <= 0) {
            return "";
        }
        return "it was at " + Math.round(lowHz) + " Hz and was asked for more: " +
                (afterHz > 0 ? Math.round(afterHz) + " Hz in the next measure" : "not measured again");
    }
}
