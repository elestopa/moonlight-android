package com.limelight.lunimbo.video;

import java.util.Locale;

/**
 * When each decoded frame was ready, written to the log every few seconds so that a real session can be
 * replayed on a computer. Tenths of a millisecond: "gaps" from one frame to the next and "age" from
 * being received to being ready. start is the ready time of the first one, the clock SurfaceFlinger uses.
 * No Android calls, so it can be unit tested.
 */
public final class ArrivalLog {
    /** 5 s at 120 fps, with room to spare. */
    private static final int MAX = 700;
    /** Android cuts log lines at about 4000 characters. */
    private static final int FRAMES_PER_LINE = 350;

    private long[] pts = new long[MAX], ready = new long[MAX];
    private int count;

    public synchronized void add(long ptsUs, long readyNs) {
        if (count < MAX) {
            pts[count] = ptsUs;
            ready[count++] = readyNs;
        }
    }

    /** What came since the last call. */
    public String[] takeLines() {
        long[] p, r;
        int n;
        synchronized (this) {
            p = pts;
            r = ready;
            n = count;
            pts = new long[MAX];
            ready = new long[MAX];
            count = 0;
        }
        String[] lines = new String[(n + FRAMES_PER_LINE - 1) / FRAMES_PER_LINE];
        for (int l = 0; l < lines.length; l++) {
            int from = l * FRAMES_PER_LINE, to = Math.min(n, from + FRAMES_PER_LINE);
            StringBuilder gaps = new StringBuilder(), ages = new StringBuilder();
            for (int i = from; i < to; i++) {
                if (i > from) {
                    gaps.append(',').append((r[i] - r[i - 1] + 50_000) / 100_000);
                    ages.append(',');
                }
                ages.append((r[i] - p[i] * 1000 + 50_000) / 100_000);
            }
            lines[l] = String.format(Locale.US, "FrameArrivals: n=%d start=%d gaps=%s age=%s", to - from, r[from],
                    gaps.length() > 0 ? gaps.substring(1) : "", ages);
        }
        return lines;
    }
}
