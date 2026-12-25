package com.limelight.lunimbo.video;

/**
 * Tells a real "this frame was shown at" from Android repeating the time the app asked for. Some Codec2
 * decoders do the second (c2.mtk on a Poco X6 Pro; not c2.realtek on a TCL): it said ~8 ms from arrival to screen, about 30
 * less than what SurfaceFlinger measured, because the wait for the screen wasn't in it.
 * With a repeated time, the frame counts up to when it was handed to the system. That leaves the wait
 * for the screen out in every "Frame pacing" alike, whatever refresh the app aimed at.
 * Not thread safe.
 */
public final class ScreenTime {
    /** A real time doesn't fall this close to the requested one, frame after frame. */
    private static final long SAME_NS = 1_000;
    private static final int RING = 64;

    private final long[] pts = new long[RING];
    private final long[] released = new long[RING];
    private final long[] asked = new long[RING];
    private int pos;
    private int real, repeated;

    /** Before releasing the frame, since the answer can come at once. */
    public void onRelease(long ptsUs, long nowNs, long askedNs) {
        pts[pos] = ptsUs;
        released[pos] = nowNs;
        asked[pos] = askedNs;
        pos = (pos + 1) % RING;
    }

    /** When the frame was shown or, if Android only repeats what it was asked, when it was handed over. */
    public long reached(long ptsUs, long shownNs) {
        int i = find(ptsUs);
        if (i < 0) {
            return shownNs;
        }
        if (Math.abs(shownNs - asked[i]) <= SAME_NS) {
            repeated++;
            return released[i];
        }
        real++;
        return shownNs;
    }

    /** From handing the frame over to the time given by {@link #reached}, once per frame; 0 if unknown. */
    public long waited(long ptsUs, long reachedNs) {
        int i = find(ptsUs);
        if (i < 0) {
            return 0;
        }
        long wait = reachedNs - released[i];
        released[i] = 0;
        return Math.max(0, wait);
    }

    private int find(long ptsUs) {
        for (int i = 0; i < RING; i++) {
            if (released[i] != 0 && pts[i] == ptsUs) {
                return i;
            }
        }
        return -1;
    }

    /** Android repeats the requested time: how long the frames wait for the screen is unknown. */
    public boolean unknown() {
        return repeated > real;
    }
}
