package com.limelight.fluidity;

/** When each OpenGL frame reached the screen, according to the system. See timestamps.c. */
final class FrameTimestamps {
    static final int AVAILABLE = 1, PRESENT = 2;
    static final long NEVER = -1, PENDING = -2, FORGOTTEN = -3;

    static {
        System.loadLibrary("fluidity");
    }

    private FrameTimestamps() {}

    static native int enable();

    static native long nextFrameId();

    static native long presentTime(long frameId);
}
