package com.limelight.preferences;

import android.os.Handler;
import android.os.Looper;
import android.view.Choreographer;

import java.util.Arrays;

/**
 * Measures how often the screen really refreshes, from the time between vsyncs. What Android
 * declares isn't enough: a Honor Pad X9a declares 120 Hz, stays at 60 while a 120 fps video plays
 * and the test still took every frame as shown.
 */
final class ScreenRateMeter implements Choreographer.FrameCallback {
    /** Not counted: the screen needs a moment to change its rate after setFrameRate() */
    private static final long WARM_UP_NS = 2_000_000_000L;
    private static final int MIN_SAMPLES = 30;

    private final long[] periods = new long[4096];
    private int count;
    private long firstNs, lastNs;
    private boolean running;

    void start() {
        synchronized (periods) {
            running = true;
        }
        new Handler(Looper.getMainLooper()).post(() -> Choreographer.getInstance().postFrameCallback(this));
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        synchronized (periods) {
            if (!running) {
                return;
            }
            if (firstNs == 0) {
                firstNs = frameTimeNanos;
            } else if (frameTimeNanos - firstNs > WARM_UP_NS && count < periods.length) {
                periods[count++] = frameTimeNanos - lastNs;
            }
            lastNs = frameTimeNanos;
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    /** Refresh rate in Hz, or -1 if there was too little to tell. */
    float stop() {
        synchronized (periods) {
            running = false;
            return rate(Arrays.copyOf(periods, count));
        }
    }

    /** From the median, so a busy main thread that misses some vsyncs doesn't change the result. */
    static float rate(long[] periodsNs) {
        if (periodsNs.length < MIN_SAMPLES) {
            return -1;
        }
        Arrays.sort(periodsNs);
        long median = periodsNs[periodsNs.length / 2];
        return median > 0 ? 1e9f / median : -1;
    }
}
