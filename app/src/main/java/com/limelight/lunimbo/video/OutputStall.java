package com.limelight.lunimbo.video;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Notices a decoder that takes video in and gives nothing back, without raising any error. The
 * decoder only asks while it has no free input buffer, so a decoder that is merely slow or idle
 * doesn't get here. A decoder that keeps taking video in never runs out of them, so what goes in
 * and what comes out are also compared every few seconds ({@link #onInput}). Input is reported
 * from the video thread and output from the renderer thread. No Android calls, so it can be unit
 * tested.
 */
public final class OutputStall {
    static final long STALL_NS = 1_500_000_000L;
    /** Restarts without a single frame before trying the stronger reset, and before telling the person. */
    static final int RESTARTS = 2, SILENT = 4;

    /** How often what went in and what came out are compared, and with how many frames at least. */
    static final long WINDOW_NS = 3_000_000_000L;
    static final int WINDOW_MIN_INPUTS = 60;
    /** A slow decoder also takes less in, so a gap this big is not slowness. An Amlogic box gave 4 of 55 fps. */
    static final int STARVED_RATIO = 4;
    /** Two hangs this close are not a one-off. */
    static final long AGAIN_NS = 60_000_000_000L;

    public enum Action { WAIT, RESTART, RESET, RESET_AND_TELL }

    private volatile long startedNs, lastOutputNs;
    // When the oldest video still without an answer went in. The last output doesn't tell: after
    // a pause of the PC it is old, and the decoder has had no time to answer yet.
    private volatile long waitingSinceNs;
    private volatile int attempts;

    private long windowStartNs;
    private int windowInputs;
    private final AtomicInteger windowOutputs = new AtomicInteger();

    // Unlike the attempts, these don't start again with the first frame: that box gave some after
    // every restart and hung again seconds later
    private volatile int hangs;
    private volatile boolean keepsHanging;
    private long lastHangNs;
    private boolean hangCounted, optionsDropped;

    /** Also after each restart, which throws away what was inside. */
    public void onStarted(long nowNs) {
        startedNs = nowNs;
        waitingSinceNs = 0;
        startWindow(nowNs);
        hangCounted = false;
    }

    /** True if the decoder has been swallowing video for seconds: nearly nothing of it came out. */
    public boolean onInput(long nowNs) {
        if (waitingSinceNs == 0 || waitingSinceNs <= lastOutputNs) {
            waitingSinceNs = nowNs;
        }
        windowInputs++;
        if (nowNs - windowStartNs < WINDOW_NS) {
            return false;
        }
        boolean enough = windowInputs >= WINDOW_MIN_INPUTS;
        boolean starved = enough && windowOutputs.get() * STARVED_RATIO < windowInputs;
        startWindow(nowNs);
        if (starved) {
            countHang(nowNs);
        } else if (enough) {
            hangCounted = false;
        }
        return starved;
    }

    private void startWindow(long nowNs) {
        windowStartNs = nowNs;
        windowInputs = 0;
        windowOutputs.set(0);
    }

    /** Once for each time it hangs, however it was noticed. */
    private void countHang(long nowNs) {
        if (hangCounted) {
            return;
        }
        hangCounted = true;
        if (optionsDropped || hangs > 0 && nowNs - lastHangNs <= AGAIN_NS) {
            keepsHanging = true;
        }
        hangs++;
        lastHangNs = nowNs;
    }

    /** It hung again soon after the last time, or after {@link #onOptionsDropped}. */
    public boolean keepsHanging() {
        return keepsHanging;
    }

    public int hangs() {
        return hangs;
    }

    /** It goes on with plainer options: what happened before doesn't count, but one more hang is enough. */
    public void onOptionsDropped() {
        optionsDropped = true;
        keepsHanging = false;
    }

    public void onOutput(long nowNs) {
        lastOutputNs = nowNs;
        windowOutputs.incrementAndGet();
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
        countHang(nowNs);
        int attempt = ++attempts;
        // Told once each time the picture freezes, not on every attempt
        return attempt <= RESTARTS ? Action.RESTART : attempt == SILENT + 1 ? Action.RESET_AND_TELL : Action.RESET;
    }
}
