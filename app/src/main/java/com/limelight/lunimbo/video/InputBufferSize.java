package com.limelight.lunimbo.video;

/**
 * Room for one compressed frame in the decoder. Normally the decoder decides, and that is enough. At
 * very high bitrates a full frame can be bigger than that, which used to end the stream: now the
 * decoder is restarted once with more room and the stream goes on after a short stop.
 *
 * The problem and its fix by asking for a bigger buffer come from Moonlight TCL, by Pavel Bragin
 * (github.com/pabragin/moonlight-tcl), and growing only when it happens from Moonlight V+, by qiin2333
 * (github.com/qiin2333/moonlight-vplus). Both GPLv3. This code is Lunimbo's own.
 *
 * Only used from the video thread, or while it waits for the restart. No Android calls, so it can be
 * unit tested.
 */
public final class InputBufferSize {
    static final int MAX_BYTES = 32 << 20;
    /** A decoder that ignores what it is asked for won't change its mind. */
    static final int MAX_ATTEMPTS = 3;

    private int requested, attempts;

    /**
     * A frame didn't fit. True if it is worth restarting the decoder with {@link #requested()} bytes.
     *
     * @param needed   bytes of the frame, with the parameter sets that go in front
     * @param capacity bytes that fit now
     */
    public boolean grow(long needed, int capacity) {
        if (needed > MAX_BYTES || attempts >= MAX_ATTEMPTS) {
            return false;
        }
        attempts++;
        // Half as much again: the next frame may be somewhat bigger
        requested = (int) Math.min(MAX_BYTES, Math.max(needed + needed / 2, 2L * Math.max(0, capacity)));
        return true;
    }

    /** Bytes to ask the decoder for; 0 to let it decide. */
    public int requested() {
        return requested;
    }

    /** The decoder doesn't start with that size: back to its own, and don't try again. */
    public void rejected() {
        requested = 0;
        attempts = MAX_ATTEMPTS;
    }
}
