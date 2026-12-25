package com.limelight.lunimbo.video;

/**
 * Experimental, for "Prefer lowest latency" (Android 13+): never aim two frames at the same screen
 * refresh. That mode hands over each frame as soon as it is decoded, so when two of them fall in one
 * refresh Android shows the newer one, throws the older one away and repeats an image later. Here
 * the second one is aimed at the next refresh instead. It waits one refresh at most: if that one is
 * also taken, the frame replaces it, as Android would have done.
 *
 * Without a gap in the stream nothing would take that wait away again, so after a while in which
 * every frame could have made the earlier refresh with time to spare, one frame is given up.
 *
 * Pure logic, no Android calls, so it can be unit tested. pick() runs on the renderer thread and
 * the counters are read from others, hence synchronized.
 */
public final class OneFramePerRefresh {
    /** What pick() returns when the frame should just be shown as soon as possible. */
    public static final long NOW = 0;

    /** From the release to the buffer being ready for the system to take. */
    static final long MARGIN_NS = 1_000_000L;
    /** Frames in a row that must have waited, all with time to spare, before giving one up. */
    static final int CATCHUP_FRAMES = 30;
    private static final long CATCHUP_SPARE_NS = 1_000_000L;
    /** If the wait comes back this soon, giving it up was a mistake: be slower next time. */
    private static final long CATCHUP_REGRET_NS = 250_000_000L;
    private static final int CATCHUP_FRAMES_MAX = CATCHUP_FRAMES * 16;

    private final long streamPeriodNs;
    private long lastTargetNs;
    private int waitingStreak;
    private long minSpareNs = Long.MAX_VALUE;
    private int catchupFrames = CATCHUP_FRAMES;
    private long lastCatchupNs;

    private final Counters window = new Counters(), total = new Counters();

    /** Frames handed over, and what was done with them. */
    public static final class Counters {
        /** Moved to the next refresh; replaced the previous frame; given up to win the wait back. */
        public int frames, moved, replaced, catchups;
        /** Time added by the moves, all of them together. */
        public long addedNs;

        void clear() {
            frames = moved = replaced = catchups = 0;
            addedNs = 0;
        }

        Counters copy() {
            Counters c = new Counters();
            c.frames = frames;
            c.moved = moved;
            c.replaced = replaced;
            c.catchups = catchups;
            c.addedNs = addedNs;
            return c;
        }

        /** Average over every frame, not only the moved ones. */
        public float addedMs() {
            return frames > 0 ? addedNs / 1e6f / frames : 0f;
        }

        public float movedPercent() {
            return frames > 0 ? 100f * moved / frames : 0f;
        }
    }

    public OneFramePerRefresh(float streamFps) {
        streamPeriodNs = (long) (1e9 / Math.max(1f, streamFps));
    }

    /** The decoder was flushed: nothing is queued any more. */
    public synchronized void reset() {
        lastTargetNs = 0;
        stopWaiting();
    }

    private void stopWaiting() {
        waitingStreak = 0;
        minSpareNs = Long.MAX_VALUE;
    }

    /**
     * @param presentNs  when the next refresh Choreographer knows about will be on screen
     * @param deadlineNs the deadline to reach it
     * @return the refresh to aim at, or NOW
     */
    public synchronized long pick(long nowNs, long presentNs, long deadlineNs, long periodNs) {
        window.frames++;
        total.frames++;
        if (periodNs > streamPeriodNs + streamPeriodNs / 20) {
            // More frames than refreshes: some have to go, and waiting would only add delay
            reset();
            return NOW;
        }

        final long ready = nowNs + MARGIN_NS;
        final long k = deadlineNs >= ready ? 0 : (ready - deadlineNs + periodNs - 1) / periodNs;
        final long earliest = presentNs + k * periodNs;
        final long spareNs = deadlineNs + k * periodNs - ready;
        // Refreshes from the last frame to this one's. The clock is only good to a fraction of one
        final long ahead = lastTargetNs == 0 ? Long.MAX_VALUE :
                Math.round((double) (earliest - lastTargetNs) / periodNs);

        if (ahead >= 1) {
            stopWaiting();
            lastTargetNs = earliest;
            // With the refresh before empty there is nothing to protect: if the frame is in time
            // for it after all, better
            return ahead == 1 ? earliest : NOW;
        }

        if (ahead < 0) {
            // The next refresh is taken too: replace the frame that was waiting for it
            window.replaced++;
            total.replaced++;
            return added(earliest, lastTargetNs);
        }

        waitingStreak++;
        minSpareNs = Math.min(minSpareNs, spareNs);
        if (waitingStreak == 1 && lastCatchupNs != 0) {
            catchupFrames = nowNs - lastCatchupNs < CATCHUP_REGRET_NS ?
                    Math.min(CATCHUP_FRAMES_MAX, catchupFrames * 2) :
                    Math.max(CATCHUP_FRAMES, catchupFrames / 2);
            lastCatchupNs = 0;
        }
        if (waitingStreak > catchupFrames) {
            if (minSpareNs >= CATCHUP_SPARE_NS) {
                stopWaiting();
                lastCatchupNs = nowNs;
                window.catchups++;
                total.catchups++;
                return earliest;
            }
            // Not safe yet: look at the next stretch on its own
            waitingStreak = 1;
            minSpareNs = spareNs;
        }
        window.moved++;
        total.moved++;
        lastTargetNs = earliest + periodNs;
        return added(earliest, lastTargetNs);
    }

    private long added(long earliest, long target) {
        window.addedNs += target - earliest;
        total.addedNs += target - earliest;
        return target;
    }

    /** Since the last call, for the log. */
    public synchronized Counters takeWindow() {
        Counters c = window.copy();
        window.clear();
        return c;
    }

    /** Whole stream. */
    public synchronized Counters total() {
        return total.copy();
    }
}
