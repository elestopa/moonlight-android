package com.limelight.lunimbo.video;

import android.annotation.TargetApi;
import android.os.Handler;
import android.view.Choreographer;

import com.limelight.LimeLog;

import java.util.Locale;

/**
 * When the next refresh of the screen is and until when a frame can still make it, from Choreographer
 * (Android 13+). Everything runs on the thread it is started on, except {@link #latest} and
 * {@link #fresh}, which the renderer thread asks.
 *
 * SurfaceFlinger predicts the refreshes from a few samples of the real vsync. On TVs whose display
 * driver gives no present fences it never corrects that estimate while somebody keeps asking for
 * vsyncs: on a TCL (Realtek) a panel at 60.00 Hz was predicted at anything from 59.93 to 60.08 Hz,
 * different in each session, and the error is one skipped or repeated frame every 1/error seconds.
 * It only samples again after 750 ms with no vsync requests, so when a session starts we stop asking
 * for a moment until the estimate is close to the display mode.
 */
public final class VsyncClock {
    private static final long MAX_AGE_NS = 100_000_000L;
    private static final long REMEASURE_PAUSE_MS = 900;
    private static final long REMEASURE_MAX_AGE_NS = 1_500_000_000L;

    public interface Listener {
        /** False once the stream is ending: no more refreshes are asked for. */
        boolean active();

        /** Used if Choreographer gives a period that can't be. */
        long fallbackPeriodNs();

        /** At each refresh, once {@link #latest} is up to date. */
        void onVsync(long frameTimeNs);
    }

    public static final class Refresh {
        /** Expected presentation time of the earliest refresh. */
        public final long presentNs;
        /** Latch deadline for that presentation. */
        public final long deadlineNs;
        public final long periodNs;
        final long capturedNs;

        Refresh(long presentNs, long deadlineNs, long periodNs, long capturedNs) {
            this.presentNs = presentNs;
            this.deadlineNs = deadlineNs;
            this.periodNs = periodNs;
            this.capturedNs = capturedNs;
        }
    }

    private final Listener listener;
    private volatile Refresh latest;
    private volatile boolean remeasuring;
    private Object callback; // Choreographer.VsyncCallback, API 33+

    public VsyncClock(Listener listener) {
        this.listener = listener;
    }

    /** Null before the first refresh. */
    public Refresh latest() {
        return latest;
    }

    /** Null if Choreographer has said nothing lately. */
    public Refresh fresh(long nowNs) {
        Refresh r = latest;
        return r == null || nowNs - r.capturedNs > (remeasuring ? REMEASURE_MAX_AGE_NS : MAX_AGE_NS) ? null : r;
    }

    /** On the thread of handler. remeasure: this device may need the pauses explained above. */
    @TargetApi(33)
    public void start(Handler handler, boolean remeasure, double displayModeHz) {
        Callback c = new Callback(handler, new Estimate(remeasure, displayModeHz));
        callback = c;
        Choreographer.getInstance().postVsyncCallback(c);
    }

    /** On the same thread. Nothing happens if it wasn't started. */
    @TargetApi(33)
    public void stop() {
        if (callback != null) {
            Choreographer.getInstance().removeVsyncCallback((Choreographer.VsyncCallback) callback);
        }
    }

    static long periodNs(long firstNs, long secondNs, long fallbackNs) {
        long period = secondNs - firstNs;
        return period < 4_000_000L || period > 50_000_000L ? fallbackNs : period;
    }

    /** Decides whether the system's estimate of the refresh rate has to be measured again. */
    static final class Estimate {
        static final int SETTLE = 40;
        static final int ATTEMPTS = 14;

        private final double modeHz;
        private boolean done;
        private int callbacks, attempts;

        Estimate(boolean needed, double modeHz) {
            this.modeHz = modeHz;
            done = !needed;
        }

        /** At each refresh: whether it is time to look at the estimate. */
        boolean due() {
            if (done || ++callbacks < SETTLE) {
                return false;
            }
            callbacks = 0;
            return true;
        }

        /** With the first and the last of the refreshes predicted. True to measure again. */
        boolean wrong(int refreshes, long firstNs, long lastNs) {
            if (refreshes < 2 || modeHz <= 0) {
                done = true;
                return false;
            }
            double hz = 1e9 * (refreshes - 1) / (lastNs - firstNs);
            double allowed = attempts < ATTEMPTS / 2 ? 0.008 : 0.02;
            done = Math.abs(hz - modeHz) <= allowed || attempts >= ATTEMPTS;
            LimeLog.info(String.format((Locale) null, "Vsync estimate: %.4f Hz, display mode %.4f Hz, attempt %d%s",
                    hz, modeHz, attempts, done ? ", keeping it" : ""));
            if (done) {
                return false;
            }
            attempts++;
            return true;
        }
    }

    @TargetApi(33)
    private final class Callback implements Choreographer.VsyncCallback {
        private final Handler handler;
        private final Estimate estimate;

        Callback(Handler handler, Estimate estimate) {
            this.handler = handler;
            this.estimate = estimate;
        }

        @Override
        public void onVsync(Choreographer.FrameData frameData) {
            if (!listener.active()) {
                return;
            }
            try {
                Choreographer.FrameTimeline[] tl = frameData.getFrameTimelines();
                if (tl != null && tl.length > 0) {
                    long first = tl[0].getExpectedPresentationTimeNanos();
                    long second = tl.length > 1 ? tl[1].getExpectedPresentationTimeNanos() : first;
                    latest = new Refresh(first, tl[0].getDeadlineNanos(),
                            periodNs(first, second, listener.fallbackPeriodNs()), System.nanoTime());
                }
            } catch (Throwable ignored) {}

            listener.onVsync(frameData.getFrameTimeNanos());

            if (!pauseToRemeasure(frameData)) {
                Choreographer.getInstance().postVsyncCallback(this);
            }
        }

        // True if the next callback has been put off so that the system measures the vsync again
        private boolean pauseToRemeasure(Choreographer.FrameData frameData) {
            if (!estimate.due()) {
                return false;
            }
            remeasuring = false;
            Choreographer.FrameTimeline[] tl = frameData.getFrameTimelines();
            int n = tl != null ? tl.length : 0;
            if (!estimate.wrong(n, n > 0 ? tl[0].getExpectedPresentationTimeNanos() : 0,
                    n > 0 ? tl[n - 1].getExpectedPresentationTimeNanos() : 0)) {
                return false;
            }
            remeasuring = true;
            handler.postDelayed(() -> {
                if (listener.active()) {
                    Choreographer.getInstance().postVsyncCallback(this);
                }
            }, REMEASURE_PAUSE_MS);
            return true;
        }
    }
}
