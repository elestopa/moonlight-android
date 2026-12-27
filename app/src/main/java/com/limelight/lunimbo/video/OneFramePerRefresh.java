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
 * Aiming at later refreshes keeps the decoder's output buffers busy for longer. If it runs out of
 * them it can only decode as fast as the screen frees them, so whatever was late, or any frame above
 * the screen's rate, stays queued behind and the delay grows without pick() ever seeing two frames
 * in one refresh. It does show in the decode time: when that rises, this steps aside for a while and
 * the frames go out as they would without the option, which empties the queue.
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

    /** Frames to learn the normal decode time from, with this out of the way. */
    static final int LEARN_FRAMES = 60;
    /** Frames to step aside for when the decoder is held up; doubled each time it happens again. */
    static final int PAUSE_FRAMES = 240;
    private static final int PAUSE_FRAMES_MAX = PAUSE_FRAMES * 32;
    /** Working this long without trouble, the next pause is a short one again. */
    private static final int CALM_FRAMES = 7200;
    /** Decode time over the normal one, in screen refreshes, that means it is held up. */
    private static final double HELD_UP = 0.35;
    private static final double SMOOTHING = 1 / 16.0;

    private final long streamPeriodNs;
    private int pausedFrames, pauseFrames = PAUSE_FRAMES, framesSincePause;
    private double decodeNs, normalDecodeNs;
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
        /** Times it stepped aside because the decoder was held up. */
        public int pauses;
        /** Out of its reach: the stream has more fps than the screen has Hz. */
        public int tooFast;
        /** Time added by the moves, all of them together. */
        public long addedNs;

        void clear() {
            frames = moved = replaced = catchups = pauses = tooFast = 0;
            addedNs = 0;
        }

        Counters copy() {
            Counters c = new Counters();
            c.frames = frames;
            c.moved = moved;
            c.replaced = replaced;
            c.catchups = catchups;
            c.pauses = pauses;
            c.tooFast = tooFast;
            c.addedNs = addedNs;
            return c;
        }

        /** Average over every frame, not only the moved ones. */
        public float addedMs() {
            return frames > 0 ? addedNs / 1e6f / frames : 0f;
        }

        /** addedMs() for the stats: -1 if there were too few frames it could act on, as in SharedRefreshes. */
        public float knownAddedMs() {
            return frames - tooFast >= SharedRefreshes.Count.MIN_FRAMES ? addedMs() : -1;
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

    /** How long the decoder took with the frame that pick() is about to be asked for. */
    public synchronized void decoded(long ns, long periodNs) {
        if (ns <= 0) {
            return;
        }
        if (decodeNs == 0) {
            decodeNs = ns;
            pausedFrames = LEARN_FRAMES;
            return;
        }
        decodeNs += (ns - decodeNs) * SMOOTHING;
        if (pausedFrames > 0) {
            if (--pausedFrames == 0) {
                // Without this in the way: if it is still high, it is the decoder's own pace
                normalDecodeNs = decodeNs;
                framesSincePause = 0;
                reset();
            }
            return;
        }
        if (framesSincePause < CALM_FRAMES && ++framesSincePause == CALM_FRAMES) {
            pauseFrames = PAUSE_FRAMES;
        }
        if (decodeNs > normalDecodeNs + HELD_UP * periodNs) {
            pausedFrames = pauseFrames;
            pauseFrames = Math.min(PAUSE_FRAMES_MAX, pauseFrames * 2);
            window.pauses++;
            total.pauses++;
        }
    }

    /**
     * @param presentNs  when the next refresh Choreographer knows about will be on screen
     * @param deadlineNs the deadline to reach it
     * @return the refresh to aim at, or NOW
     */
    public synchronized long pick(long nowNs, long presentNs, long deadlineNs, long periodNs) {
        window.frames++;
        total.frames++;
        final boolean tooFast = periodNs > streamPeriodNs + streamPeriodNs / 20;
        if (tooFast) {
            window.tooFast++;
            total.tooFast++;
        }
        if (pausedFrames > 0) {
            return NOW;
        }
        if (tooFast) {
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
