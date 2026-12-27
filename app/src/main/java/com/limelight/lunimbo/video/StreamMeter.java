package com.limelight.lunimbo.video;

import com.limelight.lunimbo.stats.SessionStats;

/**
 * Counts the frames of a stream on their way to the screen: received, handed to the system, dropped
 * by the app and really shown, with the time each step takes. "Handed over" only says we released a
 * buffer; the system can still drop it, and OnFrameRenderedListener (Android 6+) tells which ones it
 * showed and when. The figures come in three spans: about a second for the overlay, five for the log
 * and the whole stream for the statistics and the report.
 *
 * The video thread reports what arrives and closes the windows, the renderer thread what is released
 * or dropped, and the listener's what is shown. Hence synchronized, except what only one thread writes.
 */
public class StreamMeter {
    /** Fewer frames than this say nothing about the whole stream. */
    static final int MIN_FRAMES = 60;
    private static final long LOG_NS = 5_000_000_000L;
    private static final long MAX_DELAY_NS = 1_000_000_000L;
    private static final int FPS_HIST_MAX = 240;

    /** Five seconds of the stream, for the log. */
    public static final class LogWindow {
        public float secs;
        public int received, dropped, released, shown;
        /** Times that Choreographer had said nothing lately and the frame was released without a target. */
        public int vsyncFallbacks;
        /** Average from arriving, and from being released, to the screen; -1 if unknown. */
        public float arrivalToScreenMs, releaseToScreenMs;
    }

    private final FrameFlow frameFlow;
    // On many devices the listener only repeats the time we asked for: this tells
    private final ScreenTime screenTime = new ScreenTime();
    private final ShownFps shownFps = new ShownFps();
    private final DeliveryStats delivery = new DeliveryStats();

    // Overlay window
    private int winShown;
    private long winArrivalSumNs, winStartNs;
    private int winReceived; // Video thread only
    private volatile float displayedFps = -1f, arrivalToDisplayMs = -1f;
    private volatile boolean screenTimeUnknown;

    // Log window
    private int logShown, logWaits, logReleased, logDropped, logReceived;
    private long logArrivalSumNs, logWaitSumNs, logStartNs;
    private volatile int vsyncFallbacks;

    // Whole stream
    private int shownFrames, arrivalFrames;
    private long arrivalSumNs, firstShownNs, lastShownNs;
    // Frames that reached the client whole. Compared with the frames shown it says whether missing
    // fps come from the PC/network (few arrive) or from this device (they arrive but are dropped or
    // not shown). Only the video thread writes.
    private volatile int rxFrames;
    private volatile long rxFirstNs, rxLastNs;
    // Network round trip, sampled about once a second on the video thread
    private volatile long rttSumMs;
    private volatile int rttSamples, rttMaxMs;
    private final RttVariation rttVariation = new RttVariation(); // Guarded by itself
    // Per-second histograms (1 fps bins) of the frames received and shown. The averages of the whole
    // stream include menus and still scenes, where the PC sends little; the 90th percentile of the
    // one-second windows says what the PC and the screen really reach while the game moves. A screen
    // stuck at 60 Hz shows ~60 here even when 120 arrive.
    private final int[] rxHist = new int[FPS_HIST_MAX + 1];
    private final int[] shownHist = new int[FPS_HIST_MAX + 1];

    /** Each closed window is also passed on to frameFlow. */
    public StreamMeter(FrameFlow frameFlow) {
        this.frameFlow = frameFlow;
    }

    /** A new frame has arrived whole. Video thread only. */
    public void onReceived(long nowNs) {
        if (rxFrames++ == 0) {
            rxFirstNs = nowNs;
        }
        rxLastNs = nowNs;
        winReceived++;
    }

    /** Round trip to the PC and its variation, about once a second. Video thread only. */
    public void onRtt(int ms, int variationMs) {
        rttSumMs += ms;
        rttMaxMs = Math.max(rttMaxMs, ms);
        synchronized (rttVariation) {
            rttVariation.add(variationMs);
        }
        rttSamples++;
    }

    /** Just before releasing the frame. askedNs: the timestamp it is released with. */
    public synchronized void onRelease(long ptsUs, long nowNs, long askedNs) {
        screenTime.onRelease(ptsUs, nowNs, askedNs);
        logReleased++;
    }

    /** A decoded frame that this app discarded instead of handing it to the screen. */
    public synchronized void onDropped() {
        logDropped++;
    }

    /** A frame released without a target because there was no recent vsync. Renderer thread only. */
    public void onVsyncFallback() {
        vsyncFallbacks++;
    }

    /** What the system told about a frame. steps gets it too if the time is real; null if not in use. */
    public synchronized void onShown(long ptsUs, long shownNs, EvenSteps steps) {
        winShown++;
        logShown++;
        shownFps.onShown(shownNs);
        // PTS is the monotonic time the frame was fully received, same clock as nanoTime
        long reachedNs = screenTime.reached(ptsUs, shownNs);
        if (steps != null && reachedNs == shownNs && !screenTimeUnknown) {
            steps.onShown(ptsUs, shownNs);
        }
        long arrival = reachedNs - ptsUs * 1000L;
        if (arrival > 0 && arrival < MAX_DELAY_NS) {
            winArrivalSumNs += arrival;
            logArrivalSumNs += arrival;
            arrivalSumNs += arrival;
            arrivalFrames++;
        }
        if (shownFrames++ == 0) {
            firstShownNs = shownNs;
        }
        lastShownNs = shownNs;
        long wait = screenTime.waited(ptsUs, reachedNs);
        if (wait > 0 && wait < MAX_DELAY_NS) {
            logWaitSumNs += wait;
            logWaits++;
        }
    }

    /** About every second, on the video thread. Returns what to log every five seconds, or null. */
    public synchronized LogWindow onWindow(long nowNs) {
        displayedFps = shownFps.onWindow(nowNs);
        screenTimeUnknown = screenTime.unknown();
        // 0 seconds: the first window has no known start, so it is only cleared
        float secs = winStartNs != 0 ? (nowNs - winStartNs) / 1e9f : 0f;
        if (winStartNs != 0 && nowNs > winStartNs) {
            arrivalToDisplayMs = winShown > 0 ? (winArrivalSumNs / 1e6f) / winShown : -1f;
            // Only windows where the PC really sent video (not idle menus or a paused game)
            if (secs <= 2f && winReceived >= 10) {
                rxHist[Math.min(FPS_HIST_MAX, Math.round(winReceived / secs))]++;
                shownHist[Math.min(FPS_HIST_MAX, Math.round(winShown / secs))]++;
            }
        }
        frameFlow.onWindow(secs, winShown);
        logReceived += winReceived;
        winReceived = 0;
        winStartNs = nowNs;
        winShown = 0;
        winArrivalSumNs = 0;

        if (logStartNs == 0) {
            // The frames before the first window have no known duration
            logStartNs = nowNs;
            clearLogWindow();
            return null;
        }
        if (nowNs - logStartNs < LOG_NS) {
            return null;
        }
        LogWindow w = new LogWindow();
        w.secs = (nowNs - logStartNs) / 1e9f;
        w.received = logReceived;
        w.dropped = logDropped;
        w.released = logReleased;
        w.shown = logShown;
        w.vsyncFallbacks = vsyncFallbacks;
        w.arrivalToScreenMs = logShown > 0 ? (logArrivalSumNs / 1e6f) / logShown : -1f;
        w.releaseToScreenMs = logWaits > 0 ? (logWaitSumNs / 1e6f) / logWaits : -1f;
        delivery.onWindow(w.secs, logReceived, logReleased, logDropped);
        logStartNs = nowNs;
        clearLogWindow();
        return w;
    }

    private void clearLogWindow() {
        logShown = logWaits = logReleased = logDropped = logReceived = 0;
        logArrivalSumNs = logWaitSumNs = 0;
        vsyncFallbacks = 0;
    }

    /** Frames per second shown in the last two windows, for the overlay; -1 if unknown. */
    public float displayedFps() {
        return displayedFps;
    }

    /** Average from arriving to the screen in the last window; -1 if unknown. */
    public float arrivalToDisplayMs() {
        return arrivalToDisplayMs;
    }

    /** Android repeats the requested time: those times don't include the wait for the screen. */
    public boolean isScreenTimeUnknown() {
        return screenTimeUnknown;
    }

    // --- Whole stream ---

    /** Whether {@link #sessionArrivalToDisplayMs} includes the wait for the screen. */
    public synchronized boolean isSessionTimeToScreen() {
        return arrivalFrames >= MIN_FRAMES && !screenTime.unknown();
    }

    /**
     * Average time from a frame fully arriving to it being on screen or, if {@link #isSessionTimeToScreen}
     * is false, handed to the system; -1 if unknown.
     */
    public synchronized float sessionArrivalToDisplayMs() {
        return arrivalFrames >= MIN_FRAMES ? (arrivalSumNs / 1e6f) / arrivalFrames : -1f;
    }

    /** Frames per second the system really showed; -1 if unknown. */
    public synchronized float sessionDisplayedFps() {
        if (frameFlow.shownUnknown()) {
            return -1f;
        }
        long ns = lastShownNs - firstShownNs;
        return shownFrames >= MIN_FRAMES && ns > 0 ? (shownFrames - 1) * 1e9f / ns : -1f;
    }

    /** Frames per second that arrived from the PC; -1 if unknown. */
    public float sessionReceivedFps() {
        int n = rxFrames;
        long ns = rxLastNs - rxFirstNs;
        return n >= MIN_FRAMES && ns > 0 ? (n - 1) * 1e9f / ns : -1f;
    }

    /** 90th percentile of the per-second received fps while video flows; -1 if too few windows. */
    public synchronized float sessionPeakReceivedFps() {
        return SessionStats.histPercentile(rxHist, 0.9f);
    }

    /** 90th percentile of the per-second shown fps, same windows; -1 if too few. */
    public synchronized float sessionPeakDisplayedFps() {
        return frameFlow.shownUnknown() ? -1f : SessionStats.histPercentile(shownHist, 0.9f);
    }

    /** Average network round trip to the PC; -1 if unknown. */
    public int sessionRttMs() {
        int n = rttSamples;
        return n > 0 ? Math.round((float) rttSumMs / n) : -1;
    }

    /** Highest of the once-a-second round trip samples; -1 if unknown. */
    public int sessionMaxRttMs() {
        return rttSamples > 0 ? rttMaxMs : -1;
    }

    /** Usual variation of that round trip; -1 if unknown. A few bad seconds don't change it. */
    public float sessionRttVarMs() {
        synchronized (rttVariation) {
            return rttVariation.usualMs();
        }
    }

    /** Frames handed to the screen of those received, and the worst stretch. Empty if too short. */
    public synchronized String deliveryText() {
        return delivery.text();
    }
}
