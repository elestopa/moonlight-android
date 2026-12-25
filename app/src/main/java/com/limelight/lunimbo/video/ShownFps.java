package com.limelight.lunimbo.video;

/**
 * Frames per second shown, for the overlay. Android tells which frames it showed in batches, so
 * counting what it told in each second gives false jumps (79 and 45 with a steady 62). Each frame
 * comes with the time it was shown, so the count is divided by the time up to the last one told
 * instead. Every moment is counted exactly once, so a real drop still lowers the figure. Like the
 * other overlay lines, it covers the last two windows. Not thread safe: the caller locks.
 */
public class ShownFps {
    /** With no news for longer than this, the frames are missing and not just told late. */
    static final long MAX_BATCH_DELAY_NS = 500_000_000L;

    private int frames, prevFrames;
    private long lastShownNs, prevNs;
    private long coveredUntilNs;

    public void onShown(long shownNs) {
        frames++;
        lastShownNs = Math.max(lastShownNs, shownNs);
    }

    /** About once a second. Returns -1 until there is a whole window. */
    public float onWindow(long nowNs) {
        // Never past now, in case a device tells times in the future or in another clock
        long untilNs = Math.min(nowNs, Math.max(lastShownNs, nowNs - MAX_BATCH_DELAY_NS));
        float fps = -1f;
        if (coveredUntilNs != 0) {
            long ns = Math.max(0, untilNs - coveredUntilNs);
            if (ns + prevNs > 0) {
                fps = (frames + prevFrames) * 1e9f / (ns + prevNs);
            }
            prevFrames = frames;
            prevNs = ns;
        }
        coveredUntilNs = Math.max(coveredUntilNs, untilNs);
        frames = 0;
        lastShownNs = 0;
        return fps;
    }
}
