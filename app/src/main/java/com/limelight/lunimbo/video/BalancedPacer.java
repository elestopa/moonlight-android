package com.limelight.lunimbo.video;

import java.util.Arrays;

/**
 * Tells at which refreshes of the screen "Balanced" may show the next frame.
 *
 * The rule from Moonlight is to wait 80% of a stream frame since the last one shown. It keeps
 * 60 fps even on a 120 Hz screen (one refresh yes, one no), but where the screen isn't a multiple
 * of the stream it rounds the wait up to too many refreshes: 60 fps on 90 Hz showed 45, and
 * 90 fps on 120 Hz showed 60. Only there, this follows the times at which the stream's frames are
 * due instead, so all of them fit: 60 on 90 Hz stays one refresh and two in turns. There are
 * refreshes to spare there, so a frame that is always left waiting in the queue is caught up with.
 *
 * Used from the Choreographer thread only.
 */
public final class BalancedPacer {
    /** Refreshes looked at to know how long one lasts; the screen may change rate halfway. */
    private static final int PERIODS = 9;
    /** 119.88 Hz with 60 fps is still two refreshes per frame. */
    private static final double TOLERANCE = 0.98;

    private final long frameNs;
    private final long waitNs;

    private final long[] periods = new long[PERIODS];
    private int seen;
    private long lastRefreshNs;
    private long refreshNs; // 0 until known

    private long lastShownNs;
    private final int catchUpAfter; // Frames, about half a second
    private int alwaysWaiting; // Frames shown in a row that left another one waiting
    private long dueNs; // Of the next frame; 0 if there's no schedule to follow

    public BalancedPacer(int fps) {
        int rate = Math.max(fps, 1);
        frameNs = 1_000_000_000L / rate;
        waitNs = 800_000_000L / rate;
        catchUpAfter = Math.max(rate / 2, 1);
    }

    /** To call once at each refresh, with its time. True if a frame may be shown in it. */
    public boolean isDue(long nowNs) {
        measure(nowNs);
        if (!waitLosesFrames()) {
            dueNs = 0;
            alwaysWaiting = 0;
            return nowNs - lastShownNs >= waitNs;
        }
        // The refresh closest to the time the frame is due
        return dueNs == 0 || nowNs >= dueNs - refreshNs / 2;
    }

    /**
     * A frame was shown at the refresh just asked about.
     * @param waiting how many are left in the queue
     */
    public void onShown(long nowNs, int waiting) {
        lastShownNs = nowNs;
        if (!waitLosesFrames()) {
            return;
        }
        // More than a refresh late: it wasn't here in time. Count from now on, so that the next
        // ones don't come in a row behind it.
        boolean late = dueNs == 0 || nowNs - dueNs > refreshNs;
        dueNs = (late ? nowNs : dueNs) + frameNs;

        alwaysWaiting = waiting > 0 ? alwaysWaiting + 1 : 0;
        if (alwaysWaiting >= catchUpAfter) {
            // Delay for nothing: win back a bit, showing the next one in the very next refresh
            alwaysWaiting = 0;
            dueNs = nowNs + refreshNs;
        }
    }

    private void measure(long nowNs) {
        long period = nowNs - lastRefreshNs;
        lastRefreshNs = nowNs;
        if (period <= 0 || period > 1_000_000_000L) {
            seen = 0; // The first one, or after a stop
            refreshNs = 0;
            return;
        }
        periods[seen++ % PERIODS] = period;
        if (seen >= PERIODS) {
            // A refresh missed now and then doesn't move the middle one
            long[] sorted = periods.clone();
            Arrays.sort(sorted);
            refreshNs = sorted[PERIODS / 2];
        }
    }

    /** With the plain wait, the screen would show fewer frames than it can and than there are. */
    private boolean waitLosesFrames() {
        if (refreshNs == 0) {
            return false;
        }
        // A bit under the wait still counts: refresh times are never exact
        long refreshes = Math.max(1, (long) Math.ceil((double) waitNs / refreshNs - 0.02));
        return refreshes > 1 && refreshes * refreshNs * TOLERANCE > frameNs;
    }
}
