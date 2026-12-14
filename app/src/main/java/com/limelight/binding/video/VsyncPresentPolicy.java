package com.limelight.binding.video;

/**
 * Picks the screen refresh each decoded frame is aimed at (Balanced pacing, Android 13+). Pure
 * logic, no Android calls, so it can be unit tested. The caller passes what Choreographer says
 * about the next refresh: when it will be on screen, the deadline to reach it and the period.
 *
 * Two ways of working:
 *
 * - Smooth ("Always"): when two frames fall on the same refresh, the second one moves to the next.
 *   From then on every frame waits one extra refresh until a late frame uses that slack up, or
 *   until 1200 frames in a row (20 s at 60 fps) have waited. A shorter wait gives the slack up
 *   between two network hiccups, and each time costs a skipped frame now and a repeated one later.
 *
 * - Intermediate ("Less delay", automatic on Realtek): the same, with one frame waiting at most,
 *   and two things that take the extra wait away sooner:
 *   1. After a few frames that would all have made the earlier refresh with time to spare, one
 *      frame replaces the waiting one. If they would only just have made it, the wait stays:
 *      removing it would bring back the stutter of "Prefer lowest latency".
 *   2. The safety margin before the deadline is learned from what was really shown, because the
 *      deadline Android gives is earlier than needed on some TVs.
 *
 * pick() runs on the renderer thread and onShown() on the listener's, hence synchronized.
 */
final class VsyncPresentPolicy {
    static final long SMOOTH_MARGIN_NS = 2_000_000L;
    private static final int SMOOTH_CATCHUP_FRAMES = 1200;
    /** Frames may wait this many refreshes at most, so a burst does not pile up delay. */
    private static final int SMOOTH_MAX_WAIT = 2;

    private static final int FAST_CATCHUP_FRAMES = 3;
    /** Every waiting frame must have had this much time to spare, on top of the margin. */
    private static final long FAST_GUARD_NS = 1_000_000L;
    /** Each catch-up skips one frame, so never more than four per second. */
    private static final long FAST_CATCHUP_GAP_NS = 250_000_000L;
    private static final long MARGIN_MIN_NS = -2_000_000L;
    private static final long MARGIN_MAX_NS = 3_000_000L;
    private static final long MARGIN_DOWN_NS = 30_000L;
    private static final long MARGIN_UP_NS = 500_000L;
    /** Frames this close to the margin tell us whether the margin can shrink. */
    private static final long PROBE_WINDOW_NS = 2_000_000L;
    /** Frames with at least this much time to spare give the normal target -> shown offset. */
    private static final long REFERENCE_SLACK_NS = 6_000_000L;
    private static final int REFERENCE_MIN_FRAMES = 30;

    private final boolean fast;
    private long marginNs = SMOOTH_MARGIN_NS;
    private long lastTargetNs;
    private int behindStreak;
    private long minSpareNs = Long.MAX_VALUE;
    private long lastCatchupNs;
    private int deferred, catchups;

    // One frame at a time is followed to the screen: either a probe or a reference
    private long watchedPtsUs = -1, watchedTargetNs, watchedPeriodNs;
    private boolean watchedIsProbe;
    private double offsetNs;
    private int offsetFrames;

    VsyncPresentPolicy(boolean fast) {
        this.fast = fast;
    }

    /** The decoder was flushed: nothing is queued any more. What was learned about the screen stays. */
    synchronized void reset() {
        lastTargetNs = 0;
        behindStreak = 0;
        minSpareNs = Long.MAX_VALUE;
        watchedPtsUs = -1;
    }

    boolean isFast() {
        return fast;
    }

    /** Time the frame should be on screen. */
    synchronized long pick(long ptsUs, long nowNs, long presentNs, long deadlineNs, long periodNs) {
        final long minDeadline = nowNs + marginNs;
        long k = 0;
        if (deadlineNs < minDeadline) {
            k = (minDeadline - deadlineNs + periodNs - 1) / periodNs;
        }
        final long earliest = presentNs + k * periodNs;
        final long spareNs = deadlineNs + k * periodNs - minDeadline;
        final boolean taken = lastTargetNs != 0 && earliest < lastTargetNs + periodNs / 2;

        long target = earliest;
        boolean replaced = false;
        if (taken) {
            // That refresh already has a frame queued for it
            minSpareNs = Math.min(minSpareNs, spareNs);
            if (shouldCatchUp(nowNs)) {
                // Let this frame replace the previous one to get back to the earliest refresh
                behindStreak = 0;
                minSpareNs = Long.MAX_VALUE;
                lastCatchupNs = nowNs;
                catchups++;
                replaced = true;
                if (!fast) {
                    // Never before a frame that is already queued
                    target = Math.max(earliest, lastTargetNs);
                }
            } else {
                // The refresh after the last one taken: with a burst, the next one may be taken too
                target = fast ? earliest + periodNs
                        : Math.min(lastTargetNs + periodNs, earliest + SMOOTH_MAX_WAIT * periodNs);
                deferred++;
                behindStreak++;
            }
        } else {
            behindStreak = 0;
            minSpareNs = Long.MAX_VALUE;
        }
        lastTargetNs = target;

        if (fast) {
            if (replaced) {
                // The frame it replaces may never be shown, and that says nothing about the margin
                watchedPtsUs = -1;
            } else if (watchedPtsUs < 0 && target == earliest) {
                boolean probe = offsetFrames >= REFERENCE_MIN_FRAMES && spareNs < PROBE_WINDOW_NS;
                if (probe || spareNs >= REFERENCE_SLACK_NS) {
                    watchedPtsUs = ptsUs;
                    watchedTargetNs = target;
                    watchedPeriodNs = periodNs;
                    watchedIsProbe = probe;
                }
            }
        }
        return target;
    }

    private boolean shouldCatchUp(long nowNs) {
        if (!fast) {
            return behindStreak >= SMOOTH_CATCHUP_FRAMES;
        }
        return behindStreak >= FAST_CATCHUP_FRAMES && minSpareNs >= FAST_GUARD_NS
                && (lastCatchupNs == 0 || nowNs - lastCatchupNs >= FAST_CATCHUP_GAP_NS);
    }

    /** A frame was on screen at shownNs. Frames the system drops are never reported. */
    synchronized void onShown(long ptsUs, long shownNs) {
        if (watchedPtsUs < 0 || ptsUs < watchedPtsUs) {
            return;
        }
        // A newer frame came out without the watched one: it was too late and got dropped
        final boolean dropped = ptsUs > watchedPtsUs;
        final long offset = shownNs - watchedTargetNs;
        if (watchedIsProbe) {
            if (dropped || offset - offsetNs > watchedPeriodNs / 2.0) {
                marginNs = Math.min(MARGIN_MAX_NS, marginNs + MARGIN_UP_NS);
            } else {
                marginNs = Math.max(MARGIN_MIN_NS, marginNs - MARGIN_DOWN_NS);
            }
        } else if (!dropped) {
            offsetNs = offsetFrames == 0 ? offset : offsetNs + (offset - offsetNs) / 16;
            offsetFrames++;
        }
        watchedPtsUs = -1;
    }

    synchronized long getMarginNs() {
        return marginNs;
    }

    /** {deferred, catch-ups} since the last call, for the log. */
    synchronized int[] takeCounters() {
        int[] c = {deferred, catchups};
        deferred = 0;
        catchups = 0;
        return c;
    }
}
