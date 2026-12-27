package com.limelight.fluidity;

import android.view.Surface;

/** When each OpenGL frame reached the screen, according to the system. See timestamps.c. */
final class FrameTimestamps {
    static final int AVAILABLE = 1, PRESENT = 2, LATCH = 4;
    static final long NEVER = -1, PENDING = -2, FORGOTTEN = -3;

    static {
        System.loadLibrary("fluidity");
    }

    private FrameTimestamps() {}

    static native int enable();

    /** 0 if the surface accepted it. */
    static native int setBuffers(Surface surface, int count);

    static native long nextFrameId();

    /** latch: when the system took it for the screen, for TVs that don't tell when it was shown. */
    static native long time(long frameId, boolean latch);
}
