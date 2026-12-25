package com.limelight.lunimbo.video;

/**
 * Notices a decoder that takes video in and gives nothing back, without raising any error. The
 * decoder only asks while it has no free input buffer, so a decoder that is merely slow or idle
 * doesn't get here. Input is reported from the video thread and output from the renderer thread.
 * No Android calls, so it can be unit tested.
 */
public final class OutputStall {
    static final long STALL_NS = 1_500_000_000L;
    /** Restarts without a single frame before trying the stronger reset, and before telling the person. */
    static final int RESTARTS = 2, SILENT = 4;

    public enum Action { WAIT, RESTART, RESET, RESET_AND_TELL }

    private volatile long startedNs, lastOutputNs;
    // When the oldest video still without an answer went in. The last output doesn't tell: after
    // a pause of the PC it is old, and the decoder has had no time to answer yet.
    private volatile long waitingSinceNs;
    private volatile int attempts;

    /** Also after each restart, which throws away what was inside. */
    public void onStarted(long nowNs) {
        startedNs = nowNs;
        waitingSinceNs = 0;
    }

    public void onInput(long nowNs) {
        if (waitingSinceNs == 0 || waitingSinceNs <= lastOutputNs) {
            waitingSinceNs = nowNs;
        }
    }

    public void onOutput(long nowNs) {
        lastOutputNs = nowNs;
        if (attempts != 0) {
            attempts = 0;
        }
    }

    public boolean hadOutput() {
        return lastOutputNs != 0;
    }

    /** No free input buffer right now: what to do. Anything but WAIT counts as an attempt. */
    public Action check(long nowNs) {
        long since = Math.max(Math.max(lastOutputNs, startedNs), waitingSinceNs);
        if (since == 0 || nowNs - since < STALL_NS) {
            return Action.WAIT;
        }
        // Not again until the restarted decoder has had time to answer
        startedNs = nowNs;
        int attempt = ++attempts;
        // Told once each time the picture freezes, not on every attempt
        return attempt <= RESTARTS ? Action.RESTART : attempt == SILENT + 1 ? Action.RESET_AND_TELL : Action.RESET;
    }
}
