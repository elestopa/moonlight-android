package com.limelight.lunimbo.video;

import android.os.Handler;
import android.os.HandlerThread;
import android.view.Choreographer;

import com.limelight.LimeLog;

import java.util.Arrays;

/**
 * How often the screen really refreshes during a stream. Reading it once at the end isn't enough:
 * some phones change it halfway, and others declare 120 Hz and stay at 60. Every few seconds it
 * times a handful of vsyncs on a thread of its own, away from the video ones, and rests in between.
 */
public final class ScreenHz {
    private static final long FIRST_SAMPLE_MS = 3000;
    private static final long SAMPLE_EVERY_MS = 10_000;
    /** Vsyncs per sample: a third of a second at 120 Hz */
    private static final int PERIODS = 40;
    private static final int HZ_MAX = 480;

    private HandlerThread thread;
    private Handler handler;

    // Under the lock
    private final int[] hist = new int[HZ_MAX + 1];
    private int samples;

    private volatile float last = -1f;

    /** Told of each measure, from the thread that takes them. */
    public interface Listener {
        void onScreenHz(float hz);
    }

    private volatile Listener listener;

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public synchronized void start() {
        if (thread != null) {
            return;
        }
        thread = new HandlerThread("ScreenHz");
        thread.start();
        handler = new Handler(thread.getLooper());
        handler.postDelayed(this::sample, FIRST_SAMPLE_MS);
    }

    /** What was measured stays available. */
    public synchronized void stop() {
        if (thread != null) {
            thread.quit();
            thread = null;
            handler = null;
        }
    }

    private void sample() {
        final long[] periods = new long[PERIODS];
        final Choreographer choreographer;
        try {
            choreographer = Choreographer.getInstance();
        } catch (Throwable t) {
            LimeLog.warning("ScreenHz: " + t);
            return;
        }
        choreographer.postFrameCallback(new Choreographer.FrameCallback() {
            private long lastNs;
            private int count;

            @Override
            public void doFrame(long frameTimeNanos) {
                if (lastNs != 0) {
                    periods[count++] = frameTimeNanos - lastNs;
                }
                lastNs = frameTimeNanos;
                if (count < PERIODS) {
                    choreographer.postFrameCallback(this);
                    return;
                }
                float hz = rate(periods);
                add(hz);
                Listener l = listener;
                if (l != null) {
                    l.onScreenHz(hz);
                }
                synchronized (ScreenHz.this) {
                    if (handler != null) {
                        handler.postDelayed(ScreenHz.this::sample, SAMPLE_EVERY_MS);
                    }
                }
            }
        });
    }

    /** From the lower quartile: a missed vsync only makes a period longer, never shorter. */
    static float rate(long[] periodsNs) {
        long[] sorted = periodsNs.clone();
        Arrays.sort(sorted);
        long period = sorted[sorted.length / 4];
        return period > 0 ? 1e9f / period : -1f;
    }

    synchronized void add(float hz) {
        if (hz <= 0 || hz > HZ_MAX) {
            return;
        }
        last = hz;
        hist[Math.round(hz)]++;
        samples++;
    }

    /** The latest measure, or -1. */
    public float current() {
        return last;
    }

    /** Where the screen was for most of the stream, or -1. */
    public synchronized float usual() {
        int seen = 0;
        for (int hz = 0; hz <= HZ_MAX; hz++) {
            seen += hist[hz];
            if (seen > 0 && seen * 2 >= samples) {
                return hz;
            }
        }
        return -1f;
    }

    /** The lowest rate it went down to, or -1. Seen once doesn't count: it may be a bad sample. */
    public synchronized float lowest() {
        for (int hz = 0; hz <= HZ_MAX; hz++) {
            // 59 and 60 are the same rate measured twice
            if (hist[hz] + (hz < HZ_MAX ? hist[hz + 1] : 0) >= 2) {
                return hist[hz] > 0 ? hz : hz + 1;
            }
        }
        return usual();
    }

    /** Frames the person can really see: Android may count more than the screen refreshes. */
    public static float visibleFps(float shownFps, float hz) {
        return hz > 0 ? Math.min(shownFps, hz) : shownFps;
    }
}
