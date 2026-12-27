package com.limelight.lunimbo.video;

/**
 * Picks the screen refresh each decoded frame is aimed at (Balanced pacing, Android 13+). Pure
 * logic, no Android calls, so it can be unit tested. The caller passes what Choreographer says
 * about the next refresh: when it will be on screen, the deadline to reach it and the period.
 *
 * Three ways of working:
 *
 * - Smooth ("Always"): one frame per refresh. When a frame comes late, every frame after it waits
 *   one refresh more, so the next late one is not seen. That wait is delay, so it is given up (one
 *   skipped frame) as soon as the last 20 s say that it would have hidden one late frame at most.
 *
 * - Short wait (automatic on Realtek): the same, looking at the last 2 s only. On a TCL with Realtek
 *   the 20 s rule kept nine frames in ten waiting, and the delay was noticeable with the gamepad.
 *
 * - Intermediate: the same, with one frame waiting at most,
 *   and two things that take the extra wait away sooner:
 *   1. After a few frames that would all have made the earlier refresh with time to spare, one
 *      frame replaces the waiting one. If they would only just have made it, the wait stays:
 *      removing it would bring back the stutter of "Prefer lowest latency".
 *   2. The safety margin before the deadline is learned from what was really shown, because the
 *      deadline Android gives is earlier than needed on some TVs.
 *
 * pick() runs on the renderer thread and onShown() on the listener's, hence synchronized.
 */
public final class VsyncPresentPolicy {
    static final long SMOOTH_MARGIN_NS = 2_000_000L;
    /** How many frames are remembered to decide whether the extra wait is needed. 20 s at 60 fps. */
    private static final int SMOOTH_HISTORY = 1200;
    /** The same for the short wait. 2 s at 60 fps. */
    private static final int SHORT_HISTORY = 120;
    private static final int SMOOTH_HISTORY_MIN = 60;
    /** Late frames this close together count as one. Also the least time before giving up a wait. */
    private static final int SMOOTH_LATE_GAP = 10;
    private static final int SMOOTH_LATE_ALLOWED = 1;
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

    // Smooth. The slot goes up one every time a refresh is left without a frame, and down one every
    // time a frame is skipped. For each frame, the lowest slot that would have shown it on time.
    private int slot;
    private final int[] neededSlots;
    private int neededCount, neededNext;

    // One frame at a time is followed to the screen: either a probe or a reference
    private long watchedPtsUs = -1, watchedTargetNs, watchedPeriodNs;
    private boolean watchedIsProbe;
    private double offsetNs;
    private int offsetFrames;

    public VsyncPresentPolicy(boolean fast) {
        this(fast, SMOOTH_HISTORY);
    }

    private VsyncPresentPolicy(boolean fast, int history) {
        this.fast = fast;
        neededSlots = new int[history];
    }

    /** One frame per refresh, but the extra wait is given up after about 2 s instead of 20 s. */
    public static VsyncPresentPolicy shortWait() {
        return new VsyncPresentPolicy(false, SHORT_HISTORY);
    }

    /** The decoder was flushed: nothing is queued any more. What was learned about the screen stays. */
    public synchronized void reset() {
        lastTargetNs = 0;
        neededCount = neededNext = 0;
        behindStreak = 0;
        minSpareNs = Long.MAX_VALUE;
        watchedPtsUs = -1;
    }

    public boolean isFast() {
        return fast;
    }

    /** Time the frame should be on screen. */
    public synchronized long pick(long ptsUs, long nowNs, long presentNs, long deadlineNs, long periodNs) {
        final long minDeadline = nowNs + marginNs;
        long k = 0;
        if (deadlineNs < minDeadline) {
            k = (minDeadline - deadlineNs + periodNs - 1) / periodNs;
        }
        final long earliest = presentNs + k * periodNs;
        if (!fast) {
            return pickSmooth(earliest, periodNs);
        }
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
            } else {
                target = earliest + periodNs;
                deferred++;
                behindStreak++;
            }
        } else {
            behindStreak = 0;
            minSpareNs = Long.MAX_VALUE;
        }
        lastTargetNs = target;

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
        return target;
    }

    private long pickSmooth(long earliest, long periodNs) {
        if (lastTargetNs == 0) {
            lastTargetNs = earliest;
            return earliest;
        }
        final long next = lastTargetNs + periodNs;
        int wait = (int) Math.round((double) (next - earliest) / periodNs);
        long target = next;
        if (wait <= 0) {
            // On time, or too late for the next refresh
            slot -= wait;
            wait = 0;
            target = earliest;
        } else {
            deferred++;
        }

        neededSlots[neededNext] = slot - wait;
        neededNext = (neededNext + 1) % neededSlots.length;
        neededCount = Math.min(neededCount + 1, neededSlots.length);

        if (wait > SMOOTH_MAX_WAIT || (wait > 0 && canGiveUpWait())) {
            // This frame replaces the previous one, and everything after it comes one refresh sooner
            slot--;
            catchups++;
            target = lastTargetNs;
        }
        lastTargetNs = target;
        return target;
    }

    private boolean canGiveUpWait() {
        if (neededCount < SMOOTH_HISTORY_MIN) {
            return false;
        }
        int late = 0;
        int lastLateAge = Integer.MAX_VALUE;
        for (int age = 0; age < neededCount; age++) {
            if (neededSlots[(neededNext - 1 - age + neededSlots.length) % neededSlots.length] < slot) {
                continue;
            }
            if (age < SMOOTH_LATE_GAP) {
                return false;
            }
            if (lastLateAge == Integer.MAX_VALUE || age - lastLateAge > SMOOTH_LATE_GAP) {
                if (++late > SMOOTH_LATE_ALLOWED) {
                    return false;
                }
            }
            lastLateAge = age;
        }
        return true;
    }

    private boolean shouldCatchUp(long nowNs) {
        return behindStreak >= FAST_CATCHUP_FRAMES && minSpareNs >= FAST_GUARD_NS
                && (lastCatchupNs == 0 || nowNs - lastCatchupNs >= FAST_CATCHUP_GAP_NS);
    }

    /** A frame was on screen at shownNs. Frames the system drops are never reported. */
    public synchronized void onShown(long ptsUs, long shownNs) {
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

    public synchronized long getMarginNs() {
        return marginNs;
    }

    /** {deferred, catch-ups} since the last call, for the log. */
    public synchronized int[] takeCounters() {
        int[] c = {deferred, catchups};
        deferred = 0;
        catchups = 0;
        return c;
    }
}
