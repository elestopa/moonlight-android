package com.limelight.lunimbo.video;

/**
 * Tells a device that can't keep up from a network that loses frames. A decoder that falls behind
 * fills the queue of received frames; the queue is then emptied and what was in it counts as lost,
 * exactly like frames that never arrived. On a Realtek TCL at 1080p120 over cable that was 22-26 %
 * "lost" with a round trip of 1 ms that never moved, 188 ms to decode and 246 ms to the screen.
 * No Android calls, so it can be unit tested.
 */
public final class DecoderLoad {
    private DecoderLoad() {}

    /** Arrival to screen, or decoding alone, that no device that keeps up reaches. */
    static final float BEHIND_MS = 100;
    /** The same in frames: at 30 fps a few buffered ones already add up to 100 ms. */
    static final float BEHIND_FRAMES = 6;
    /** Share of the time between frames that a steady round trip may vary. */
    static final float UNEVEN_SHARE = 0.6f;

    /** The round trip moves enough for frames to arrive in bunches. False if unknown (-1). */
    public static boolean networkUneven(float rttVarMs, float fps) {
        return rttVarMs >= 0 && fps > 0 && rttVarMs >= 1000f / fps * UNEVEN_SHARE;
    }

    /** The delay alone, whatever the network does. */
    public static boolean slow(float delayMs, float fps) {
        return fps > 0 && delayMs >= Math.max(BEHIND_MS, 1000f / fps * BEHIND_FRAMES);
    }

    /**
     * @param delayMs  arrival to screen or decode time, the higher one
     * @param rttVarMs variation of the round trip, -1 if unknown: then the network isn't ruled out
     */
    public static boolean fallingBehind(float delayMs, float fps, float rttVarMs) {
        return slow(delayMs, fps) &&
                rttVarMs >= 0 && !networkUneven(rttVarMs, fps);
    }
}
