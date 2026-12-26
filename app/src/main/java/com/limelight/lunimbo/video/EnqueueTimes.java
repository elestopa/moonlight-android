package com.limelight.lunimbo.video;

/**
 * When each frame went into the decoder, to know how long it took to come out. Frames that never
 * come out are simply overwritten later. The thread that receives the video writes and the renderer
 * thread reads, hence synchronized.
 */
public final class EnqueueTimes {
    static final int SIZE = 256;

    private final long[] pts = new long[SIZE];
    private final long[] times = new long[SIZE]; // 0: free
    private int next;

    public synchronized void add(long ptsUs, long nowNs) {
        pts[next] = ptsUs;
        times[next] = nowNs;
        next = (next + 1) % SIZE;
    }

    /** 0 if unknown. */
    public synchronized long get(long ptsUs) {
        int slot = find(ptsUs);
        return slot < 0 ? 0 : times[slot];
    }

    /** Like {@link #get}, but only once per frame. */
    public synchronized long take(long ptsUs) {
        int slot = find(ptsUs);
        if (slot < 0) {
            return 0;
        }
        long ns = times[slot];
        times[slot] = 0;
        return ns;
    }

    /** Newest first. */
    private int find(long ptsUs) {
        for (int i = 1; i <= SIZE; i++) {
            int slot = (next - i + SIZE) % SIZE;
            if (times[slot] != 0 && pts[slot] == ptsUs) {
                return slot;
            }
        }
        return -1;
    }
}
