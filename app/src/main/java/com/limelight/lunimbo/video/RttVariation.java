package com.limelight.lunimbo.video;

/**
 * How much the round trip to the PC usually varies during a stream, from a sample a second.
 * The median and not the average: ENet's figure jumps to over 100 ms after a single stop and an
 * average of a one-minute stream keeps that, so five bad seconds passed for an uneven network and
 * "Balanced" was suggested, which adds delay to every stream after that. Not thread safe.
 */
public final class RttVariation {
    /** Fewer seconds than this say nothing about what is usual. */
    static final int MIN_SAMPLES = 10;
    private static final int MAX_MS = 500;

    private final int[] seconds = new int[MAX_MS + 1];
    private int count;

    public void add(int ms) {
        seconds[Math.max(0, Math.min(MAX_MS, ms))]++;
        count++;
    }

    /** Half of the seconds varied this much or more; -1 if unknown. */
    public float usualMs() {
        if (count < MIN_SAMPLES) {
            return -1;
        }
        int left = (count + 1) / 2, ms = 0;
        while ((left -= seconds[ms]) > 0) {
            ms++;
        }
        return ms;
    }
}
