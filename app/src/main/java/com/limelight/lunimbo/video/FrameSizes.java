package com.limelight.lunimbo.video;

/**
 * How big each compressed frame was, to tell when little moves: the PC sends what changed, so a still
 * picture makes small frames. The thread that receives the video writes and the renderer thread
 * reads, hence synchronized.
 */
public final class FrameSizes {
    static final int SIZE = 256;
    /** About the last 4 s at 60 fps. */
    private static final double WEIGHT = 1 / 240.0;
    /** A frame counts as still below this part of the usual size. */
    private static final double STILL = 0.5;
    private static final int MIN_FRAMES = 60;

    private final long[] pts = new long[SIZE];
    private final int[] sizes = new int[SIZE];
    private int next, count;
    private double usual;

    public synchronized void add(long ptsUs, int bytes) {
        pts[next] = ptsUs;
        sizes[next] = bytes;
        next = (next + 1) % SIZE;
        // Plain average at first, so that one big first frame does not count for long
        usual += (bytes - usual) * Math.max(WEIGHT, 1.0 / ++count);
    }

    /** 0 if unknown. */
    public synchronized int get(long ptsUs) {
        for (int i = 1; i <= Math.min(count, SIZE); i++) {
            int slot = (next - i + SIZE) % SIZE;
            if (pts[slot] == ptsUs) {
                return sizes[slot];
            }
        }
        return 0;
    }

    public synchronized boolean isStill(long ptsUs) {
        int bytes = get(ptsUs);
        return bytes > 0 && count >= MIN_FRAMES && bytes < usual * STILL;
    }
}
