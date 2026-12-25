package com.limelight.lunimbo.video;

/**
 * Bytes per second out of a counter that may lag. Recent Android versions keep the TrafficStats
 * counters for about a second, so two readings in a row can be equal while data flows: the rate
 * then stays as it was instead of showing 0. No Android calls, so it can be unit tested.
 */
public final class NetRate {
    /** With no change for this long nothing is arriving. */
    static final long STALE_MS = 3000;

    private long lastBytes = -1, lastMs;
    private float rate = -1;

    /** @return bytes per second, or -1 until there is something to compare with */
    public float update(long bytes, long nowMs) {
        if (lastBytes < 0 || bytes < lastBytes) {
            lastBytes = bytes;
            lastMs = nowMs;
        } else if (nowMs > lastMs && (bytes > lastBytes || nowMs - lastMs >= STALE_MS)) {
            rate = (bytes - lastBytes) * 1000f / (nowMs - lastMs);
            lastBytes = bytes;
            lastMs = nowMs;
        }
        return rate;
    }
}
