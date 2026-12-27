package com.limelight.fluidity;

import java.util.Random;

/**
 * When each simulated frame comes out of the decoder. Always the same irregularity, so every mode
 * gets the same frames. The amount is an assumption, not a measurement: 1 ms of spread, and 1 % of
 * the frames 3 to 8 ms late.
 *
 * The stream is slower than the screen by exactly one refresh in the whole measurement, so each run
 * goes through every alignment between both clocks. Otherwise the result would depend on luck.
 */
final class Arrivals {
    static final double SPREAD_NS = 1_000_000;
    private static final long MIN_GAP_NS = 200_000;

    private Arrivals() {}

    /** Offsets from the start, growing. */
    static long[] offsets(int count, int measured, long periodNs, long seed) {
        Random random = new Random(seed);
        double streamPeriod = periodNs * (1 + 1.0 / measured);
        long[] at = new long[count];
        long previous = Long.MIN_VALUE / 2;
        for (int i = 0; i < count; i++) {
            double late = Math.max(-3, Math.min(3, random.nextGaussian())) * SPREAD_NS;
            if (random.nextInt(100) == 0) {
                late += 3_000_000 + random.nextInt(5_000_000);
            }
            at[i] = Math.max(previous + MIN_GAP_NS, (long) (i * streamPeriod + late) + 5_000_000);
            previous = at[i];
        }
        return at;
    }
}
