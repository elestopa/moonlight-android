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
 * - Patient (automatic on Realtek): like intermediate, but the wait stays for about 2 s before one
 *   frame is skipped to take it away. Most of the delay of "Always" goes, with fewer skips than
 *   intermediate, because late frames often come close together. The size of the compressed frames
 *   does not help to skip while little moves: with the constant bitrate of the PC they all measure
 *   about the same (tried on a TCL: 0.8% of the frames looked still).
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
    private static final int SMOOTH_HISTORY_MIN = 60;
    /** Late frames this close together count as one. Also the least time before giving up a wait. */
    private static final int SMOOTH_LATE_GAP = 10;
    private static final int SMOOTH_LATE_ALLOWED = 1;
    /** Frames may wait this many refreshes at most, so a burst does not pile up delay. */
    private static final int SMOOTH_MAX_WAIT = 2;

    private static final int FAST_CATCHUP_FRAMES = 3;
    /**
     * Patient: waiting frames before skipping one. 2 s at 60 fps. Replaying 2 minutes of a game on a
     * TCL: 60 frames gave 49.0 ms and 27 skipped or repeated frames a minute; 120, 50.8 and 19; 240,
     * 52.3 and 14. "Always" gives 56.8 and 8; intermediate, 44.3 and 113.
     */
    private static final int PATIENT_FRAMES = 120;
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

    private final boolean fast, patient;
    /** Time to spare of the last waiting frames, for the patient one. */
    private final long[] lastSpares = new long[FAST_CATCHUP_FRAMES + 1];
    private long marginNs = SMOOTH_MARGIN_NS;
    private long lastTargetNs;
    private int behindStreak;
    private long minSpareNs = Long.MAX_VALUE;
    private long lastCatchupNs;
    private int deferred, catchups;
    private int totalFrames, totalWaited, totalSkipped;

    // Smooth. The slot goes up one every time a refresh is left without a frame, and down one every
    // time a frame is skipped. For each frame, the lowest slot that would have shown it on time.
    private int slot;
    private final int[] neededSlots = new int[SMOOTH_HISTORY];
    private int neededCount, neededNext;

    // One frame at a time is followed to the screen: either a probe or a reference
    private long watchedPtsUs = -1, watchedTargetNs, watchedPeriodNs;
    private boolean watchedIsProbe;
    private double offsetNs;
    private int offsetFrames;

    public VsyncPresentPolicy(boolean fast) {
        this(fast, false);
    }

    private VsyncPresentPolicy(boolean fast, boolean patient) {
        this.fast = fast;
        this.patient = patient;
    }

    /** Intermediate that keeps the wait for two seconds. */
    public static VsyncPresentPolicy patient() {
        return new VsyncPresentPolicy(true, true);
    }

    public boolean isPatient() {
        return patient;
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
        final long previousNs = lastTargetNs;
        final long target = fast ?
                pickFast(ptsUs, nowNs, earliest, deadlineNs + k * periodNs - minDeadline, periodNs) :
                pickSmooth(earliest, periodNs);
        count(target, earliest, previousNs, periodNs);
        return target;
    }

    private void count(long target, long earliest, long previousNs, long periodNs) {
        totalFrames++;
        if (target - earliest > periodNs / 2) {
            totalWaited++;
        }
        // Counted here and not where it gives the wait up: two frames can also share a refresh
        // because they came together
        if (previousNs != 0 && target - previousNs < periodNs / 2) {
            totalSkipped++;
        }
    }

    private long pickFast(long ptsUs, long nowNs, long earliest, long spareNs, long periodNs) {
        final boolean taken = lastTargetNs != 0 && earliest < lastTargetNs + periodNs / 2;

        long target = earliest;
        boolean replaced = false;
        if (taken) {
            // That refresh already has a frame queued for it
            minSpareNs = Math.min(minSpareNs, spareNs);
            lastSpares[behindStreak % lastSpares.length] = spareNs;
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
        neededNext = (neededNext + 1) % SMOOTH_HISTORY;
        neededCount = Math.min(neededCount + 1, SMOOTH_HISTORY);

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
            if (neededSlots[(neededNext - 1 - age + SMOOTH_HISTORY) % SMOOTH_HISTORY] < slot) {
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
        if (patient) {
            if (behindStreak < PATIENT_FRAMES) {
                return false;
            }
            // A streak this long would always have some frame without time to spare: only the last ones count
            for (long spareNs : lastSpares) {
                if (spareNs < FAST_GUARD_NS) {
                    return false;
                }
            }
            return true;
        }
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

    /**
     * Whole stream: frames, those that waited for a later refresh than the earliest they could make,
     * and those aimed at the refresh of the one before, so only one of the two is seen.
     */
    public synchronized int[] totals() {
        return new int[]{totalFrames, totalWaited, totalSkipped};
    }

    /** {deferred, catch-ups} since the last call, for the log. */
    public synchronized int[] takeCounters() {
        int[] c = {deferred, catchups};
        deferred = 0;
        catchups = 0;
        return c;
    }
}
