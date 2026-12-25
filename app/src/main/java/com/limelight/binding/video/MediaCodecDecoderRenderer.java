package com.limelight.binding.video;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicInteger;

import org.jcodec.codecs.h264.H264Utils;
import org.jcodec.codecs.h264.io.model.SeqParameterSet;
import org.jcodec.codecs.h264.io.model.VUIParameters;

import com.limelight.BuildConfig;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.video.DecoderLoad;
import com.limelight.lunimbo.stats.AnonymousStats;
import com.limelight.lunimbo.video.ArrivalLog;
import com.limelight.lunimbo.video.DeliveryStats;
import com.limelight.lunimbo.video.EvenSteps;
import com.limelight.lunimbo.video.FrameFlow;
import com.limelight.lunimbo.video.InputBufferSize;
import com.limelight.lunimbo.video.OneFramePerRefresh;
import com.limelight.lunimbo.video.OutputStall;
import com.limelight.lunimbo.video.RttVariation;
import com.limelight.lunimbo.video.ScreenHz;
import com.limelight.lunimbo.video.ScreenTime;
import com.limelight.lunimbo.video.ShownFps;
import com.limelight.lunimbo.video.VsyncPresentPolicy;
import com.limelight.nvstream.av.video.VideoDecoderRenderer;
import com.limelight.nvstream.jni.MoonBridge;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.utils.TrafficStatsHelper;

import android.annotation.SuppressLint;
import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.media.MediaCodec;
import android.os.Bundle;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.media.MediaCodec.BufferInfo;
import android.media.MediaCodec.CodecException;
import android.net.TrafficStats;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.os.SystemClock;
import android.util.Range;
import android.view.Choreographer;
import android.view.Surface;
import android.widget.Toast;

public class MediaCodecDecoderRenderer extends VideoDecoderRenderer implements Choreographer.FrameCallback {


    // --- Sticky CPU affinity (keep pin alive for whole streaming session) ---
    // We periodically verify that the allowed CPU mask didn't shrink/flip due to cpusets
    // and re-apply pinning to big cores if needed. Lightweight, runs every few seconds.
    private static final long AFFINITY_REFRESH_NS = 2_000_000_000L; // 2s
    private volatile long lastAffinityRefreshNs = 0L;
    private volatile String lastAllowedMask = null;
    private volatile boolean affinityPinned = false;
    // Async codec runtime flag from preferences
    private boolean useAsyncCodec = false;
    private android.os.HandlerThread codecCallbackThread;
    private final java.util.concurrent.LinkedBlockingQueue<Integer> asyncInputQueue = new java.util.concurrent.LinkedBlockingQueue<>(); // Never drop one: the decoder would lose that buffer
    private final java.util.concurrent.LinkedBlockingQueue<Integer> asyncOutputQueue = new java.util.concurrent.LinkedBlockingQueue<>(OUTPUT_BUFFER_QUEUE_LIMIT);
    private final BufferInfoLite[] outInfoByIndex = new BufferInfoLite[BUFFER_INFO_SLOTS];
    private static android.media.MediaCodec.BufferInfo cloneInfo(android.media.MediaCodec.BufferInfo s) { android.media.MediaCodec.BufferInfo d = new android.media.MediaCodec.BufferInfo(); try { d.set(s.offset, s.size, s.presentationTimeUs, s.flags); } catch (Throwable ignored) {} return d; }
    private static final long DEFAULT_VSYNC_NS = 16_666_667L; // 60 Hz
    private volatile long vsyncPeriodNsCached = DEFAULT_VSYNC_NS;

    // ADPF (Android 12+): performance hint session for the renderer thread (and, on Android 14+,
    // the native thread that submits decode units). We report the real decode time of each frame
    // (enqueue -> dequeue) against a target of one stream frame period, so the scheduler raises
    // CPU clocks when MediaTek/low-power decoders fall behind instead of letting them idle down.
    private volatile android.os.PerformanceHintManager.Session hintSession;
    private volatile int hintRendererTid = -1;
    private volatile boolean hintSubmitThreadAdded = false;
    private volatile long streamPeriodNsCached = DEFAULT_VSYNC_NS;
    // Latency profile: favor minimal end-to-end delay over absolute smoothness.
    // Set true to enable a 'latest-only' fast path in the render loop.
    private boolean preferLowerDelays = false;


    // Force tight thresholds regardless of device refresh (use vsyncPeriodNs always)
    private volatile boolean forceTightThresholds = false;
    /** Toggle tight frame pacing thresholds globally. */
    public void setForceTightThresholds(boolean v) { this.forceTightThresholds = v; }
    // Toggle at runtime if needed
    // Decode latency tracking: map PTS(us) -> enqueue time (ns)
    // Written by the receive thread and read by the renderer thread. Frames that never come out of
    // the decoder are simply overwritten later. An enqueue time of 0 means the slot is free.
    private static final int ENQUEUE_TIMES = 256;
    private final long[] enqueuePtsUs = new long[ENQUEUE_TIMES];
    private final long[] enqueueNs = new long[ENQUEUE_TIMES];
    private int enqueueNext;

    private void rememberEnqueueTime(long ptsUs, long nowNs) {
        synchronized (enqueueNs) {
            enqueuePtsUs[enqueueNext] = ptsUs;
            enqueueNs[enqueueNext] = nowNs;
            enqueueNext = (enqueueNext + 1) % ENQUEUE_TIMES;
        }
    }

    // Returns 0 if this frame's enqueue time is unknown
    private long takeEnqueueTime(long ptsUs) {
        synchronized (enqueueNs) {
            for (int i = 1; i <= ENQUEUE_TIMES; i++) {
                int slot = (enqueueNext - i + ENQUEUE_TIMES) % ENQUEUE_TIMES;
                if (enqueueNs[slot] != 0 && enqueuePtsUs[slot] == ptsUs) {
                    long ns = enqueueNs[slot];
                    enqueueNs[slot] = 0;
                    return ns;
                }
            }
        }
        return 0;
    }

    // When preferLowerDelays=false we use this configurable timeout (µs) for output dequeue.
    // When preferLowerDelays=true we force 0µs (non-blocking, latest-frame rendering).
    private volatile int preferLowerDelaysTimeoutUs = 2000;
    public void setPreferLowerDelaysTimeoutUs(int us) { this.preferLowerDelaysTimeoutUs = Math.max(0, us); }

    private int getOutputDequeueTimeoutUs(){
        // Avoid busy-spin on some stacks when using latest-only
        if (preferLowerDelays) {
            int us = preferLowerDelaysTimeoutUs;
            // floor to a tiny non-zero to prevent spin; adaptive code will tune this further
            if (us <= 0) us = 250; // 0.25 ms
            return Math.min(3000, Math.max(0, us));
        } else {
            return Math.max(0, preferLowerDelaysTimeoutUs);
        }
    }
    private void refreshTimingSafely(android.content.Context context) {
        long vsyncPeriodNs;
        float displayHz = 60f;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 17 && context != null) {
                android.view.Display d =
                        ((android.view.WindowManager) context.getSystemService(android.content.Context.WINDOW_SERVICE))
                                .getDefaultDisplay();
                if (d != null) displayHz = d.getRefreshRate();
            }
        } catch (Throwable ignored) {}
        if (displayHz <= 0f) displayHz = 60f;
        vsyncPeriodNs = (long) (1_000_000_000L / displayHz);

        // Stream cadence (targetFps set in setup(...))
        final int tfps = (targetFps > 0 ? targetFps : 60);
        final long streamPeriodNs = (long) (1_000_000_000L / Math.max(1, tfps));

        // publish (visibile da tutti i thread)
        vsyncPeriodNsCached = (vsyncPeriodNs > 0 ? vsyncPeriodNs : DEFAULT_VSYNC_NS);
        streamPeriodNsCached = (streamPeriodNs > 0 ? streamPeriodNs : DEFAULT_VSYNC_NS);
    }

    // Update stats using real decode time: enqueue->dequeue, instead of uptime - PTS
    private void updateDecodeLatencyStats(long presentationTimeUs) {
        long enqNs = takeEnqueueTime(presentationTimeUs);
        if (enqNs != 0) {
            long decNs = System.nanoTime() - enqNs;
            long decMs = decNs / 1_000_000L;
            reportHintWorkDuration(decNs);
            if (decMs >= 0 && decMs < 1000) {
                activeWindowVideoStats.decoderTimeMs += decMs;
                if (!USE_FRAME_RENDER_TIME) {
                    activeWindowVideoStats.totalTimeMs += decMs;
                }
            }
        }
    }

    private void reportHintWorkDuration(long actualNs) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return;
        }
        android.os.PerformanceHintManager.Session hs = hintSession;
        if (hs != null && actualNs > 0 && actualNs < 1_000_000_000L) {
            try { hs.reportActualWorkDuration(actualNs); } catch (Throwable ignored) {}
        }
    }

    /**
     * Frames arrive on the native thread that reads the video socket, created with normal priority.
     * On a busy TV it can wait tens of ms for a core in the middle of a frame, and the frame is late.
     */
    private void boostReceiveThread() {
        final int tid = android.os.Process.myTid();
        if (tid == boostedReceiveTid) {
            return;
        }
        boostedReceiveTid = tid;
        try {
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY - 2);
            LimeLog.info("Video receive thread priority: " + android.os.Process.getThreadPriority(tid));
        } catch (Throwable t) {
            LimeLog.warning("Could not raise the video receive thread priority: " + t);
        }
    }

    // Called on the native decode-unit submit thread. Android 14+ can add a thread to an
    // existing hint session; on older versions only the renderer thread is covered.
    private void addSubmitThreadToHintSession() {
        if (hintSubmitThreadAdded || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return;
        }
        android.os.PerformanceHintManager.Session hs = hintSession;
        int rendererTid = hintRendererTid;
        if (hs == null || rendererTid <= 0) {
            return;
        }
        hintSubmitThreadAdded = true;
        int submitTid = android.os.Process.myTid();
        if (submitTid == rendererTid) {
            return;
        }
        try {
            hs.setThreads(new int[]{ rendererTid, submitTid });
            LimeLog.info("PHM: added submit thread tid=" + submitTid);
        } catch (Throwable t) {
            LimeLog.info("PHM: setThreads failed: " + t);
        }
    }

    // Present helper: choose render timestamp based on pacing policy.
    private void releaseWithPolicy(int index, long nowNs) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                // In max smoothness or cap FPS, render at TS=0 to avoid Surface-side drops.
                if (prefs != null && (prefs.framePacing == PreferenceConfiguration.FRAME_PACING_MAX_SMOOTHNESS ||
                        prefs.framePacing == PreferenceConfiguration.FRAME_PACING_CAP_FPS)) {
                    videoDecoder.releaseOutputBuffer(index, true);
                } else {
                    videoDecoder.releaseOutputBuffer(index, nowNs);
                }
            } else {
                videoDecoder.releaseOutputBuffer(index, true);
            }
        } catch (Throwable ignored) {}
    }

    public void setPreferLowerDelays(boolean v) { this.preferLowerDelays = v; }


    // Unified entry point for latency profile selection
    // TRUE = latest-only (0 µs); FALSE = managed (timeout)
    public void applyLatencyProfile(boolean latestOnly) {
        try {
            setPreferLowerDelays(latestOnly);
            setPreferLowerDelaysTimeoutUs(latestOnly ? 0 : 2000);
        } catch (Throwable ignored) {}
    }


    private static final boolean USE_FRAME_RENDER_TIME = false;
    private static final boolean FRAME_RENDER_TIME_ONLY = USE_FRAME_RENDER_TIME && false;

    // Used on versions < 5.0
    private ByteBuffer[] legacyInputBuffers;

    private MediaCodecInfo avcDecoder;
    private MediaCodecInfo hevcDecoder;
    private MediaCodecInfo av1Decoder;

    private final ArrayList<byte[]> vpsBuffers = new ArrayList<>();
    private final ArrayList<byte[]> spsBuffers = new ArrayList<>();
    private final ArrayList<byte[]> ppsBuffers = new ArrayList<>();
    private boolean submittedCsd;
    private byte[] currentHdrMetadata;

    private int nextInputBufferIndex = -1;
    private ByteBuffer nextInputBuffer;

    private Context context;
    private Activity activity;
    private MediaCodec videoDecoder;
    private String activeDecoderName;
    private Thread rendererThread;
    private boolean needsSpsBitstreamFixup, isExynos4;
    private boolean adaptivePlayback, directSubmit, fusedIdrFrame;
    private boolean constrainedHighProfile;
    private boolean refFrameInvalidationAvc, refFrameInvalidationHevc, refFrameInvalidationAv1;
    private byte optimalSlicesPerFrame;
    private boolean refFrameInvalidationActive;
    private int boostedReceiveTid;
    private int initialWidth, initialHeight;
    private boolean invertResolution;
    private int videoFormat;
    private Surface renderTarget;
    private volatile boolean stopping;
    private CrashListener crashListener;
    private boolean reportedCrash;
    private int consecutiveCrashCount;
    private String glRenderer;
    private boolean foreground = true;
    private PerfOverlayListener perfListener;

    private static final int CR_MAX_TRIES = 10;
    private static final int CR_RECOVERY_TYPE_NONE = 0;
    private static final int CR_RECOVERY_TYPE_FLUSH = 1;
    private static final int CR_RECOVERY_TYPE_RESTART = 2;
    private static final int CR_RECOVERY_TYPE_RESET = 3;
    private AtomicInteger codecRecoveryType = new AtomicInteger(CR_RECOVERY_TYPE_NONE);
    private final Object codecRecoveryMonitor = new Object();

    // Each thread that touches the MediaCodec object or any associated buffers must have a flag
    // here and must call doCodecRecoveryIfRequired() on a regular basis.
    private static final int CR_FLAG_INPUT_THREAD = 0x1;
    private static final int CR_FLAG_RENDER_THREAD = 0x2;
    private static final int CR_FLAG_CHOREOGRAPHER = 0x4;
    private static final int CR_FLAG_ALL = CR_FLAG_INPUT_THREAD | CR_FLAG_RENDER_THREAD | CR_FLAG_CHOREOGRAPHER;
    private int codecRecoveryThreadQuiescedFlags = 0;
    private int codecRecoveryAttempts = 0;

    // Output stall watchdog. Some TV decoders (c2.realtek HEVC on a TCL G10) stop returning
    // output shortly after start: input buffers are never freed and no error is raised, so the
    // normal recovery never runs and the picture freezes while audio continues. When that happens
    // while we're waiting for an input buffer, restart it through the usual codec recovery path
    // (which also requests an IDR frame).
    private final OutputStall outputStall = new OutputStall();

    private MediaFormat inputFormat;
    private MediaFormat outputFormat;
    private MediaFormat configuredFormat;

    private boolean needsBaselineSpsHack;
    private SeqParameterSet savedSps;

    private RendererException initialException;
    private long initialExceptionTimestamp;
    private static final int EXCEPTION_REPORT_DELAY_MS = 3000;

    private VideoStats activeWindowVideoStats;
    private VideoStats lastWindowVideoStats;
    private VideoStats globalVideoStats;

    private long lastTimestampUs;
    private int lastFrameNumber;
    private int refreshRate;
    private PreferenceConfiguration prefs;

    private volatile float minDecodeTime = Float.MAX_VALUE;
    private volatile String minDecodeTimeFullLog = "";

    private final com.limelight.lunimbo.video.NetRate netRate = new com.limelight.lunimbo.video.NetRate();
    private LinkedBlockingQueue<Integer> outputBufferQueue = new LinkedBlockingQueue<>();
    private static final int OUTPUT_BUFFER_QUEUE_LIMIT = 3;
    private static final int BUFFER_INFO_SLOTS = 128;
    private static final class BufferInfoLite {
        int offset;
        int size;
        long ptsUs;
        int flags;
        void set(android.media.MediaCodec.BufferInfo s) {
            if (s != null) { this.offset = s.offset; this.size = s.size; this.ptsUs = s.presentationTimeUs; this.flags = s.flags; }
        }
    }

    private long lastRenderedFrameTimeNanos;
    private HandlerThread choreographerHandlerThread;
    private Handler choreographerHandler;
    private Handler choreographerQuitHandler; // The one we already asked to quit

    private int numSpsIn;
    private int numPpsIn;
    private int numVpsIn;
    private int numFramesIn;
    private int numFramesOut;

    private int targetFps = 0;

    // --- Vsync-targeted presentation (Balanced pacing, Android 13+) ---
    // Releasing a decoded frame with a timestamp that is already in the past (what Balanced did
    // with the Choreographer frame time) makes every queued buffer "due" for SurfaceFlinger. If
    // two buffers reach the BufferQueue before one latch, SurfaceFlinger silently drops the older
    // one, and the next refresh has nothing new: a repeated frame that our own counters never
    // see. Measured on a TCL Google TV (Realtek): 60 frames released per second, ~51 shown.
    // Here each frame is released as soon as it is decoded, aimed at the expected presentation
    // time of the earliest refresh whose latch deadline it can still make, and never at a refresh
    // that already holds a frame. When frames bunch up, the later one moves one refresh forward
    // (instead of being dropped); if that keeps us one refresh behind for a while, we let one
    // frame replace the previous one to win the latency back. VsyncPresentPolicy decides how soon:
    // later when smoothness comes first (automatic on Realtek), sooner in the intermediate mode.
    private static final long VSYNC_SNAPSHOT_MAX_AGE_NS = 100_000_000L;
    private boolean vsyncTargetedPresent;
    private volatile VsyncSnapshot vsyncSnapshot;
    private Object vsyncCallback; // Choreographer.VsyncCallback, API 33+
    private volatile VsyncPresentPolicy vsyncPolicy = new VsyncPresentPolicy(false);
    private volatile int vsyncFallbacks;
    // "Prefer lowest latency" with two frames per refresh, like 120 fps on a 60 Hz TV: measures how
    // even the steps are and, with the experimental option, evens them out. Null in any other case
    private volatile EvenSteps evenSteps;
    // When each frame was ready, for the log. Only on testers' devices, null on the rest
    private volatile ArrivalLog arrivalLog;
    // "Prefer lowest latency" with one frame per refresh (experimental, Android 13+); null if off
    private volatile OneFramePerRefresh onePerRefresh;

    // SurfaceFlinger predicts the refreshes from a few samples of the real vsync. On TVs whose
    // display driver gives no present fences it never corrects that estimate while somebody keeps
    // asking for vsyncs: on a TCL (Realtek) a panel at 60.00 Hz was predicted at anything from 59.93
    // to 60.08 Hz, different in each session, and the error is one skipped or repeated frame every
    // 1/error seconds. It only samples again after 750 ms with no vsync requests, so when a session
    // starts we stop asking for a moment until the estimate is close to the display mode.
    private static final long VSYNC_REMEASURE_PAUSE_MS = 900;
    private static final long VSYNC_REMEASURE_MAX_AGE_NS = 1_500_000_000L;
    private static final int VSYNC_REMEASURE_SETTLE = 40;
    private static final int VSYNC_REMEASURE_ATTEMPTS = 14;
    private volatile boolean vsyncRemeasuring;
    private double displayModeHz;

    private static final class VsyncSnapshot {
        final long presentNs;   // expected presentation time of the earliest frame timeline
        final long deadlineNs;  // latch deadline for that presentation
        final long periodNs;
        final long capturedNs;
        VsyncSnapshot(long presentNs, long deadlineNs, long periodNs, long capturedNs) {
            this.presentNs = presentNs; this.deadlineNs = deadlineNs;
            this.periodNs = periodNs; this.capturedNs = capturedNs;
        }
    }

    private EvenSteps newEvenSteps() {
        if (prefs == null || prefs.framePacing != PreferenceConfiguration.FRAME_PACING_MIN_LATENCY ||
                prefs.framePacingWarpFactor > 1 || prefs.preferLowerDelays || Build.VERSION.SDK_INT < 23) {
            return null;
        }
        float hz = activity.getWindowManager().getDefaultDisplay().getRefreshRate();
        return EvenSteps.fits(prefs.fps, hz) ? new EvenSteps(prefs.evenMotion, hz) : null;
    }

    // Hands over the frames that don't have to wait for the next refresh. Renderer thread only.
    private void releaseEvenSteps(EvenSteps steps) {
        int index;
        long nowNs;
        while ((index = steps.poll(nowNs = System.nanoTime())) >= 0) {
            noteRelease(steps.polledPtsUs(), nowNs, nowNs);
            releaseWithPolicy(index, nowNs);
        }
    }

    // Null if Choreographer has said nothing lately
    private VsyncSnapshot freshVsyncSnapshot(long nowNs) {
        VsyncSnapshot snap = vsyncSnapshot;
        return snap == null || nowNs - snap.capturedNs >
                (vsyncRemeasuring ? VSYNC_REMEASURE_MAX_AGE_NS : VSYNC_SNAPSHOT_MAX_AGE_NS) ? null : snap;
    }

    // Render timestamp for "Prefer lowest latency": now, unless the experimental option moves the
    // frame to a refresh of its own. Renderer thread only.
    private long lowestLatencyTimestampNs(long nowNs) {
        OneFramePerRefresh policy = onePerRefresh;
        if (policy == null) {
            return nowNs;
        }
        VsyncSnapshot snap = freshVsyncSnapshot(nowNs);
        if (snap == null) {
            vsyncFallbacks++;
            return nowNs;
        }
        long target = policy.pick(nowNs, snap.presentNs, snap.deadlineNs, snap.periodNs);
        // A quarter period early, for the same reason as in pickVsyncTargetNs()
        return target == OneFramePerRefresh.NOW ? nowNs : target - snap.periodNs / 4;
    }

    // Returns the render timestamp to pass to releaseOutputBuffer(), or -1 to use the old path.
    // Renderer thread only.
    private long pickVsyncTargetNs(long ptsUs, long nowNs) {
        VsyncSnapshot snap = freshVsyncSnapshot(nowNs);
        if (snap == null) {
            return -1;
        }
        final long target = vsyncPolicy.pick(ptsUs, nowNs, snap.presentNs, snap.deadlineNs, snap.periodNs);
        // Aim a quarter period early: SurfaceFlinger shows a buffer once its timestamp is not
        // after the refresh it is composing, so a few microseconds of prediction error must not
        // push the frame to the next refresh. The previous refresh is still a full period away.
        return target - snap.periodNs / 4;
    }

    @TargetApi(33)
    private final class VsyncTracker implements Choreographer.VsyncCallback {
        private int callbacks, attempts;
        private boolean measured = !com.limelight.lunimbo.setup.DeviceClass.isTv(activity);

        // True if the next callback has been put off so that the system measures the vsync again
        private boolean remeasureIfWrong(Choreographer.FrameData frameData) {
            if (measured || ++callbacks < VSYNC_REMEASURE_SETTLE) {
                return false;
            }
            callbacks = 0;
            vsyncRemeasuring = false;
            Choreographer.FrameTimeline[] tl = frameData.getFrameTimelines();
            if (tl == null || tl.length < 2 || displayModeHz <= 0) {
                measured = true;
                return false;
            }
            double hz = 1e9 * (tl.length - 1) / (tl[tl.length - 1].getExpectedPresentationTimeNanos()
                    - tl[0].getExpectedPresentationTimeNanos());
            double allowed = attempts < VSYNC_REMEASURE_ATTEMPTS / 2 ? 0.008 : 0.02;
            measured = Math.abs(hz - displayModeHz) <= allowed || attempts >= VSYNC_REMEASURE_ATTEMPTS;
            LimeLog.info(String.format((java.util.Locale) null, "Vsync estimate: %.4f Hz, display mode %.4f Hz, attempt %d%s",
                    hz, displayModeHz, attempts, measured ? ", keeping it" : ""));
            if (measured) {
                return false;
            }
            attempts++;
            vsyncRemeasuring = true;
            choreographerHandler.postDelayed(() -> {
                if (!stopping) {
                    Choreographer.getInstance().postVsyncCallback(this);
                }
            }, VSYNC_REMEASURE_PAUSE_MS);
            return true;
        }

        @Override
        public void onVsync(Choreographer.FrameData frameData) {
            if (stopping) {
                return;
            }
            try {
                Choreographer.FrameTimeline[] tl = frameData.getFrameTimelines();
                if (tl != null && tl.length > 0) {
                    long period = 0;
                    if (tl.length > 1) {
                        period = tl[1].getExpectedPresentationTimeNanos() - tl[0].getExpectedPresentationTimeNanos();
                    }
                    if (period < 4_000_000L || period > 50_000_000L) {
                        period = vsyncPeriodNsCached;
                    }
                    vsyncSnapshot = new VsyncSnapshot(tl[0].getExpectedPresentationTimeNanos(),
                            tl[0].getDeadlineNanos(), period, System.nanoTime());
                }
            } catch (Throwable ignored) {}

            long frameTimeNanos = frameData.getFrameTimeNanos();
            try {
                frameTimeNanos -= activity.getWindowManager().getDefaultDisplay().getAppVsyncOffsetNanos();
            } catch (Throwable ignored) {}
            // Frames that arrived before the first vsync snapshot went through the queue
            renderQueuedFrame(frameTimeNanos);

            doCodecRecoveryIfRequired(CR_FLAG_CHOREOGRAPHER);
            if (remeasureIfWrong(frameData)) {
                return;
            }
            Choreographer.getInstance().postVsyncCallback(this);
        }
    }

    // --- What really reaches the screen (OnFrameRenderedListener, Android 6+) ---
    // Our "rendered" counter only says we released a buffer; the system can still drop it.
    // The listener reports the time each frame was actually shown.
    // On many devices it only repeats the time we asked for: ScreenTime tells. Guarded by displayStatsLock
    private final ScreenTime screenTime = new ScreenTime();
    private final long[] queuedPtsByIndex = new long[BUFFER_INFO_SLOTS];
    private final Object displayStatsLock = new Object();
    private int dispFrames, dispRelCount;
    private long dispArrivalSumNs, dispReleaseSumNs;
    private int logFrames, logRelCount, logReleased, logAppDrops, logReceived;
    private long logArrivalSumNs, logReleaseSumNs, logStartNs;
    private volatile float lastDisplayedFps = -1f, lastArrivalToDisplayMs = -1f;
    private volatile boolean screenTimeUnknown;
    /** In the last second the decoder was behind on a steady network: what looks lost is this device's. */
    private volatile boolean fallingBehind;
    private long dispWindowStartNs;
    // The overlay's "shown" fps. Guarded by displayStatsLock
    private final ShownFps shownFps = new ShownFps();
    // Whole-stream totals of the same measure, for the per-session stats (SessionStats)
    private int sessShownFrames, sessArrivalFrames;
    private long sessArrivalSumNs, sessFirstShownNs, sessLastShownNs;
    // Frames that reached the client whole (distinct frame numbers), whole stream. Compared with
    // the frames shown it says whether missing fps come from the PC/network (few arrive) or from
    // this device (they arrive but are dropped or not shown). Only the decode-unit thread writes.
    private volatile int sessRxFrames;
    private volatile long sessRxFirstNs, sessRxLastNs;
    // Network round trip, sampled about once a second on the video thread
    private volatile long sessRttSumMs;
    private volatile int sessRttSamples, sessRttMaxMs;
    // Guarded by itself
    private final RttVariation sessRttVariation = new RttVariation();
    // Real refresh rate of the screen during the stream
    private final ScreenHz screenHz = new ScreenHz();
    // Per-second histograms (1 fps bins) of the frames received and shown, whole stream. The
    // session averages above include menus and still scenes, where the PC sends little; the 90th
    // percentile of the one-second windows says what the PC and the screen really reach while the
    // game moves. A screen stuck at 60 Hz shows ~60 here even when 120 arrive.
    private static final int FPS_HIST_MAX = 240;
    private final int[] sessRxHist = new int[FPS_HIST_MAX + 1];
    private final int[] sessShownHist = new int[FPS_HIST_MAX + 1];
    private int winRxFrames;
    // What the PC sends, the worst seconds and the pauses, for the report and the low-fps notice
    private final FrameFlow frameFlow;
    private final InputBufferSize inputBufferSize = new InputBufferSize();
    // Frames received against frames handed to the screen, for the report. Guarded by displayStatsLock
    private final DeliveryStats delivery = new DeliveryStats();

    /** Just before releasing the frame. askedNs: the timestamp it is released with. */
    private void noteRelease(long ptsUs, long nowNs, long askedNs) {
        synchronized (displayStatsLock) {
            screenTime.onRelease(ptsUs, nowNs, askedNs);
            logReleased++;
        }
    }

    // A decoded frame that this app discarded instead of handing it to the screen
    private void noteAppDrop() {
        synchronized (displayStatsLock) {
            logAppDrops++;
        }
    }

    private void onFrameShown(long ptsUs, long shownNs) {
        if (vsyncTargetedPresent) {
            vsyncPolicy.onShown(ptsUs, shownNs);
        }
        synchronized (displayStatsLock) {
            dispFrames++;
            logFrames++;
            shownFps.onShown(shownNs);
            // PTS is the monotonic time (ms) the frame was fully received, same clock as nanoTime
            long reachedNs = screenTime.reached(ptsUs, shownNs);
            EvenSteps steps = evenSteps;
            if (steps != null && reachedNs == shownNs && !screenTimeUnknown) {
                steps.onShown(ptsUs, shownNs);
            }
            long arrival = reachedNs - ptsUs * 1000L;
            if (arrival > 0 && arrival < 1_000_000_000L) {
                dispArrivalSumNs += arrival;
                logArrivalSumNs += arrival;
                sessArrivalSumNs += arrival;
                sessArrivalFrames++;
            }
            if (sessShownFrames++ == 0) {
                sessFirstShownNs = shownNs;
            }
            sessLastShownNs = shownNs;
            long rel = screenTime.waited(ptsUs, reachedNs);
            if (rel > 0 && rel < 1_000_000_000L) {
                dispReleaseSumNs += rel;
                dispRelCount++;
                logReleaseSumNs += rel;
                logRelCount++;
            }
        }
    }

    // Called once per stats window (about every second) from the decode-unit thread
    private void flipDisplayStatsWindow() {
        final long now = System.nanoTime();
        synchronized (displayStatsLock) {
            lastDisplayedFps = shownFps.onWindow(now);
            screenTimeUnknown = screenTime.unknown();
            if (dispWindowStartNs != 0 && now > dispWindowStartNs) {
                float secs = (now - dispWindowStartNs) / 1e9f;
                lastArrivalToDisplayMs = dispFrames > 0 ? (dispArrivalSumNs / 1e6f) / dispFrames : -1f;
                // Only windows where the PC really sent video (not idle menus or a paused game)
                if (secs <= 2f && winRxFrames >= 10) {
                    sessRxHist[Math.min(FPS_HIST_MAX, Math.round(winRxFrames / secs))]++;
                    sessShownHist[Math.min(FPS_HIST_MAX, Math.round(dispFrames / secs))]++;
                }
            }
            // 0 seconds: the first window has no known start, so it is only cleared
            frameFlow.onWindow(dispWindowStartNs != 0 ? (now - dispWindowStartNs) / 1e9f : 0f, dispFrames);
            logReceived += winRxFrames;
            winRxFrames = 0;
            dispWindowStartNs = now;
            dispFrames = 0;
            dispArrivalSumNs = 0;
            dispReleaseSumNs = 0;
            dispRelCount = 0;

            if (logStartNs == 0) {
                // The frames before the first window have no known duration
                logStartNs = now;
                clearLogWindow();
            } else if (now - logStartNs >= 5_000_000_000L) {
                float secs = (now - logStartNs) / 1e9f;
                VsyncSnapshot snap = vsyncSnapshot;
                VsyncPresentPolicy policy = vsyncPolicy;
                int[] counters = policy.takeCounters();
                LimeLog.info(String.format(java.util.Locale.US,
                        "FramePacing: pacing=%d vsyncTarget=%s received=%.1f/s dropped=%d released=%.1f/s shown=%.1f/s "
                                + "arrival->screen=%.1fms release->screen=%.1fms deferred=%d catchups=%d fallbacks=%d vsync=%.3fHz margin=%.2fms screenTime=%s",
                        prefs.framePacing, vsyncTargetedPresent ? (policy.isFast() ? "fast" : "on") : "off",
                        logReceived / secs, logAppDrops, logReleased / secs, logFrames / secs,
                        logFrames > 0 ? (logArrivalSumNs / 1e6f) / logFrames : -1f,
                        logRelCount > 0 ? (logReleaseSumNs / 1e6f) / logRelCount : -1f,
                        counters[0], counters[1], vsyncFallbacks,
                        snap != null ? 1e9 / snap.periodNs : -1.0, policy.getMarginNs() / 1e6,
                        screenTimeUnknown ? "unknown" : "real") + evenStepsLog() + onePerRefreshLog());
                ArrivalLog arrivals = arrivalLog;
                if (arrivals != null) {
                    for (String line : arrivals.takeLines()) {
                        LimeLog.info(line);
                    }
                }
                delivery.onWindow(secs, logReceived, logReleased, logAppDrops);
                logStartNs = now;
                clearLogWindow();
            }
        }
    }

    private String evenStepsLog() {
        EvenSteps steps = evenSteps;
        if (steps == null) {
            return "";
        }
        EvenSteps.Counters c = steps.takeWindow();
        return String.format(java.util.Locale.US,
                " evenMotion=%s steps2=%d fewer=%d more=%d uneven=%.1f%% held=%d/%d screen=%.3fHz shortestWait=%.2fms",
                steps.holds() ? "on" : "off", c.even, c.shorter, c.longer, c.unevenPercent(), c.held, c.frames,
                steps.measuredHz(), steps.shortestWaitNs() / 1e6);
    }

    private String onePerRefreshLog() {
        OneFramePerRefresh policy = onePerRefresh;
        if (policy == null) {
            return " onePerRefresh=off";
        }
        OneFramePerRefresh.Counters c = policy.takeWindow();
        return String.format(java.util.Locale.US,
                " onePerRefresh=on frames=%d moved=%.1f%% replaced=%d givenUp=%d added=%.2fms",
                c.frames, c.movedPercent(), c.replaced, c.catchups, c.addedMs());
    }

    private void clearLogWindow() {
        logFrames = 0;
        logRelCount = 0;
        logReleased = 0;
        logAppDrops = 0;
        logReceived = 0;
        logArrivalSumNs = 0;
        logReleaseSumNs = 0;
        vsyncFallbacks = 0;
    }

    private void logDisplayDiagnostics() {
        try {
            android.view.Display d = activity.getWindowManager().getDefaultDisplay();
            StringBuilder sb = new StringBuilder("DisplayDiag:");
            sb.append(" refresh=").append(d.getRefreshRate());
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                android.view.Display.Mode m = d.getMode();
                sb.append(" mode=").append(m.getPhysicalWidth()).append('x').append(m.getPhysicalHeight())
                        .append('@').append(m.getRefreshRate());
            }
            sb.append(" appVsyncOffsetNs=").append(d.getAppVsyncOffsetNanos());
            sb.append(" presentationDeadlineNs=").append(d.getPresentationDeadlineNanos());
            try {
                String mime = configuredFormat != null ? configuredFormat.getString(MediaFormat.KEY_MIME) : null;
                MediaCodecInfo ci = videoDecoder.getCodecInfo();
                if (mime != null && ci != null) {
                    MediaCodecInfo.CodecCapabilities caps = ci.getCapabilitiesForType(mime);
                    sb.append(" decoder=").append(ci.getName());
                    sb.append(" tunneled=").append(caps.isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_TunneledPlayback));
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        sb.append(" lowLatencyFeature=").append(caps.isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_LowLatency));
                    }
                }
            } catch (Throwable ignored) {}
            sb.append(" pacing=").append(prefs.framePacing);
            sb.append(" vsyncPresentPref=").append(prefs.vsyncPresentMode);
            sb.append(" vsyncTarget=").append(vsyncTargetedPresent);
            EvenSteps steps = evenSteps;
            sb.append(" evenMotion=").append(steps == null ? "no" : steps.holds() ? "on" : "off");
            sb.append(" onePerRefresh=").append(onePerRefresh != null);
            LimeLog.info(sb.toString());
        } catch (Throwable ignored) {}
    }

    private boolean shouldUseOneFramePerRefresh() {
        // LFR hands frames over on its own path, and warp modes ask for more fps than the screen shows
        return Build.VERSION.SDK_INT >= 33 && prefs != null && prefs.oneFramePerRefresh &&
                prefs.framePacing == PreferenceConfiguration.FRAME_PACING_MIN_LATENCY &&
                prefs.framePacingWarpFactor <= 1 && !prefs.preferLowerDelays;
    }

    private boolean shouldUseVsyncTargetedPresent() {
        if (Build.VERSION.SDK_INT < 33 || prefs == null ||
                prefs.framePacing != PreferenceConfiguration.FRAME_PACING_BALANCED) {
            return false;
        }
        String mode = prefs.vsyncPresentMode != null ? prefs.vsyncPresentMode : PreferenceConfiguration.VSYNC_PRESENT_AUTO;
        if (PreferenceConfiguration.VSYNC_PRESENT_ON.equals(mode) || PreferenceConfiguration.VSYNC_PRESENT_FAST.equals(mode)) {
            return true;
        }
        if (PreferenceConfiguration.VSYNC_PRESENT_OFF.equals(mode)) {
            return false;
        }
        String name = null;
        try { name = videoDecoder.getName(); } catch (Throwable ignored) {}
        return MediaCodecHelper.isRealtekDecoder(name);
    }

    private MediaCodecInfo findAvcDecoder() {
        MediaCodecInfo decoder = MediaCodecHelper.findProbableSafeDecoder("video/avc", MediaCodecInfo.CodecProfileLevel.AVCProfileHigh);
        if (decoder == null) {
            decoder = MediaCodecHelper.findFirstDecoder("video/avc");
        }
        return decoder;
    }

    @TargetApi(Build.VERSION_CODES.LOLLIPOP)
    private boolean decoderCanMeetPerformancePoint(MediaCodecInfo.VideoCapabilities caps, PreferenceConfiguration prefs) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaCodecInfo.VideoCapabilities.PerformancePoint targetPerfPoint = new MediaCodecInfo.VideoCapabilities.PerformancePoint(initialWidth, initialHeight, Math.round(prefs.fps));
            List<MediaCodecInfo.VideoCapabilities.PerformancePoint> perfPoints = caps.getSupportedPerformancePoints();
            if (perfPoints != null) {
                for (MediaCodecInfo.VideoCapabilities.PerformancePoint perfPoint : perfPoints) {
                    // If we find a performance point that covers our target, we're good to go
                    if (perfPoint.covers(targetPerfPoint)) {
                        return true;
                    }
                }

                // We had performance point data but none met the specified streaming settings
                return false;
            }

            // Fall-through to try the Android M API if there's no performance point data
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                // We'll ask the decoder what it can do for us at this resolution and see if our
                // requested frame rate falls below or inside the range of achievable frame rates.
                Range<Double> fpsRange = caps.getAchievableFrameRatesFor(initialWidth, initialHeight);
                if (fpsRange != null) {
                    return prefs.fps <= fpsRange.getUpper();
                }

                // Fall-through to try the Android L API if there's no performance point data
            } catch (IllegalArgumentException e) {
                // Video size not supported at any frame rate
                return false;
            }
        }

        // As a last resort, we will use areSizeAndRateSupported() which is explicitly NOT a
        // performance metric, but it can work at least for the purpose of determining if
        // the codec is going to die when given a stream with the specified settings.
        return caps.areSizeAndRateSupported(initialWidth, initialHeight, prefs.fps);
    }

    private boolean decoderCanMeetPerformancePointWithHevcAndNotAvc(MediaCodecInfo hevcDecoderInfo, MediaCodecInfo avcDecoderInfo, PreferenceConfiguration prefs) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            MediaCodecInfo.VideoCapabilities avcCaps = avcDecoderInfo.getCapabilitiesForType("video/avc").getVideoCapabilities();
            MediaCodecInfo.VideoCapabilities hevcCaps = hevcDecoderInfo.getCapabilitiesForType("video/hevc").getVideoCapabilities();

            return !decoderCanMeetPerformancePoint(avcCaps, prefs) && decoderCanMeetPerformancePoint(hevcCaps, prefs);
        }
        else {
            // No performance data
            return false;
        }
    }

    private boolean decoderCanMeetPerformancePointWithAv1AndNotHevc(MediaCodecInfo av1DecoderInfo, MediaCodecInfo hevcDecoderInfo, PreferenceConfiguration prefs) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            MediaCodecInfo.VideoCapabilities av1Caps = av1DecoderInfo.getCapabilitiesForType("video/av01").getVideoCapabilities();
            MediaCodecInfo.VideoCapabilities hevcCaps = hevcDecoderInfo.getCapabilitiesForType("video/hevc").getVideoCapabilities();

            return !decoderCanMeetPerformancePoint(hevcCaps, prefs) && decoderCanMeetPerformancePoint(av1Caps, prefs);
        }
        else {
            // No performance data
            return false;
        }
    }

    private boolean decoderCanMeetPerformancePointWithAv1AndNotAvc(MediaCodecInfo av1DecoderInfo, MediaCodecInfo avcDecoderInfo, PreferenceConfiguration prefs) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            MediaCodecInfo.VideoCapabilities avcCaps = avcDecoderInfo.getCapabilitiesForType("video/avc").getVideoCapabilities();
            MediaCodecInfo.VideoCapabilities av1Caps = av1DecoderInfo.getCapabilitiesForType("video/av01").getVideoCapabilities();

            return !decoderCanMeetPerformancePoint(avcCaps, prefs) && decoderCanMeetPerformancePoint(av1Caps, prefs);
        }
        else {
            // No performance data
            return false;
        }
    }

    private MediaCodecInfo findHevcDecoder(PreferenceConfiguration prefs, boolean meteredNetwork, boolean requestedHdr) {
        // Don't return anything if H.264 is forced
        if (prefs.videoFormat == PreferenceConfiguration.FormatOption.FORCE_H264) {
            return null;
        }

        // We don't try the first HEVC decoder. We'd rather fall back to hardware accelerated AVC instead
        //
        // We need HEVC Main profile, so we could pass that constant to findProbableSafeDecoder, however
        // some decoders (at least Qualcomm's Snapdragon 805) don't properly report support
        // for even required levels of HEVC.
        MediaCodecInfo hevcDecoderInfo = MediaCodecHelper.findProbableSafeDecoder("video/hevc", -1);
        if (hevcDecoderInfo != null) {
            if (!MediaCodecHelper.decoderIsWhitelistedForHevc(hevcDecoderInfo)) {
                LimeLog.info("Found HEVC decoder, but it's not whitelisted - "+hevcDecoderInfo.getName());

                // Force HEVC enabled if the user asked for it
                if (prefs.videoFormat == PreferenceConfiguration.FormatOption.FORCE_HEVC) {
                    LimeLog.info("Forcing HEVC enabled despite non-whitelisted decoder");
                }
                // HDR implies HEVC forced on, since HEVCMain10HDR10 is required for HDR.
                else if (requestedHdr) {
                    LimeLog.info("Forcing HEVC enabled for HDR streaming");
                }
                // > 4K streaming also requires HEVC, so force it on there too.
                else if (initialWidth > 4096 || initialHeight > 4096) {
                    LimeLog.info("Forcing HEVC enabled for over 4K streaming");
                }
                // Use HEVC if the H.264 decoder is unable to meet the performance point
                else if (avcDecoder != null && decoderCanMeetPerformancePointWithHevcAndNotAvc(hevcDecoderInfo, avcDecoder, prefs)) {
                    LimeLog.info("Using non-whitelisted HEVC decoder to meet performance point");
                }
                else {
                    return null;
                }
            }
        }

        return hevcDecoderInfo;
    }

    private MediaCodecInfo findAv1Decoder(PreferenceConfiguration prefs) {
        // For now, don't use AV1 unless explicitly requested
        if (prefs.videoFormat != PreferenceConfiguration.FormatOption.FORCE_AV1) {
            return null;
        }

        MediaCodecInfo decoderInfo = MediaCodecHelper.findProbableSafeDecoder("video/av01", -1);
        if (decoderInfo != null && context != null && com.limelight.lunimbo.setup.DeviceClass.isFireTv(context)) {
            // Fire TV 4K Max decodes AV1 in ~20 ms per frame vs 2-4 ms for HEVC, and the Cube 3
            // shows a black screen (moonlight-android#1263). Keep it only because it was forced.
            LimeLog.warning("AV1 forced on Fire TV: HEVC usually has much lower decode latency here");
        }
        if (decoderInfo != null) {
            if (!MediaCodecHelper.isDecoderWhitelistedForAv1(decoderInfo)) {
                LimeLog.info("Found AV1 decoder, but it's not whitelisted - "+decoderInfo.getName());

                // Force HEVC enabled if the user asked for it
                if (prefs.videoFormat == PreferenceConfiguration.FormatOption.FORCE_AV1) {
                    LimeLog.info("Forcing AV1 enabled despite non-whitelisted decoder");
                }
                // Use AV1 if the HEVC decoder is unable to meet the performance point
                else if (hevcDecoder != null && decoderCanMeetPerformancePointWithAv1AndNotHevc(decoderInfo, hevcDecoder, prefs)) {
                    LimeLog.info("Using non-whitelisted AV1 decoder to meet performance point");
                }
                // Use AV1 if the H.264 decoder is unable to meet the performance point and we have no HEVC decoder
                else if (hevcDecoder == null && decoderCanMeetPerformancePointWithAv1AndNotAvc(decoderInfo, avcDecoder, prefs)) {
                    LimeLog.info("Using non-whitelisted AV1 decoder to meet performance point");
                }
                else {
                    return null;
                }
            }
        }

        return decoderInfo;
    }

    public void setRenderTarget(Surface renderTarget) {
        this.renderTarget = renderTarget;
    }

    public MediaCodecDecoderRenderer(Activity activity, PreferenceConfiguration prefs,
                                     CrashListener crashListener, int consecutiveCrashCount,
                                     boolean meteredData, boolean requestedHdr, boolean invertResolution,
                                     String glRenderer, PerfOverlayListener perfListener) {
        //dumpDecoders();

        this.context = activity;
        this.activity = activity;
        
        try { refreshTimingSafely(activity); } catch (Throwable ignored) {}
this.prefs = prefs;
        this.crashListener = crashListener;
        this.consecutiveCrashCount = consecutiveCrashCount;
        this.glRenderer = glRenderer;
        this.perfListener = perfListener;
        this.invertResolution = invertResolution;
        this.useAsyncCodec =
                (prefs != null && prefs.enableAsyncDecoder && android.os.Build.VERSION.SDK_INT >= 23)
                        && !(prefs != null && prefs.preferLowerDelays);

        this.activeWindowVideoStats = new VideoStats();
        this.lastWindowVideoStats = new VideoStats();
        this.globalVideoStats = new VideoStats();
        this.frameFlow = new FrameFlow(prefs.bitrate, prefs.fps);

        avcDecoder = findAvcDecoder();
        if (avcDecoder != null) {
            LimeLog.info("Selected AVC decoder: "+avcDecoder.getName());
        }
        else {
            LimeLog.warning("No AVC decoder found");
        }

        hevcDecoder = findHevcDecoder(prefs, meteredData, requestedHdr);
        if (hevcDecoder != null) {
            LimeLog.info("Selected HEVC decoder: "+hevcDecoder.getName());
        }
        else {
            LimeLog.info("No HEVC decoder found");
        }

        av1Decoder = findAv1Decoder(prefs);
        if (av1Decoder != null) {
            LimeLog.info("Selected AV1 decoder: "+av1Decoder.getName());
        }
        else {
            LimeLog.info("No AV1 decoder found");
        }

        // Set attributes that are queried in getCapabilities(). This must be done here
        // because getCapabilities() may be called before setup() in current versions of the common
        // library. The limitation of this is that we don't know whether we're using HEVC or AVC.
        int avcOptimalSlicesPerFrame = 0;
        int hevcOptimalSlicesPerFrame = 0;
        if (avcDecoder != null) {
            directSubmit = MediaCodecHelper.decoderCanDirectSubmit(avcDecoder.getName());
            refFrameInvalidationAvc = MediaCodecHelper.decoderSupportsRefFrameInvalidationAvc(avcDecoder.getName(), initialHeight);
            avcOptimalSlicesPerFrame = MediaCodecHelper.getDecoderOptimalSlicesPerFrame(avcDecoder.getName());

            if (directSubmit) {
                LimeLog.info("Decoder "+avcDecoder.getName()+" will use direct submit");
            }
            if (refFrameInvalidationAvc) {
                LimeLog.info("Decoder "+avcDecoder.getName()+" will use reference frame invalidation for AVC");
            }
            LimeLog.info("Decoder "+avcDecoder.getName()+" wants "+avcOptimalSlicesPerFrame+" slices per frame");
        }

        if (hevcDecoder != null) {
            refFrameInvalidationHevc = MediaCodecHelper.decoderSupportsRefFrameInvalidationHevc(hevcDecoder);
            if (refFrameInvalidationHevc && requestedHdr && MediaCodecHelper.isMediaTekDecoder(hevcDecoder.getName()) &&
                    com.limelight.lunimbo.setup.DeviceClass.isTv(activity) && !com.limelight.lunimbo.setup.DeviceClass.isFireTv(activity)) {
                // Precaution, not reproduced: an unknown TCL TV smeared colours in HDR over the Internet.
                // Recover from packet loss with a full IDR frame there instead of reference invalidation.
                LimeLog.info("Not using reference frame invalidation for HDR on this MediaTek TV");
                refFrameInvalidationHevc = false;
            }
            hevcOptimalSlicesPerFrame = MediaCodecHelper.getDecoderOptimalSlicesPerFrame(hevcDecoder.getName());

            if (refFrameInvalidationHevc) {
                LimeLog.info("Decoder "+hevcDecoder.getName()+" will use reference frame invalidation for HEVC");
            }

            LimeLog.info("Decoder "+hevcDecoder.getName()+" wants "+hevcOptimalSlicesPerFrame+" slices per frame");
        }

        if (av1Decoder != null) {
            refFrameInvalidationAv1 = MediaCodecHelper.decoderSupportsRefFrameInvalidationAv1(av1Decoder);

            if (refFrameInvalidationAv1) {
                LimeLog.info("Decoder "+av1Decoder.getName()+" will use reference frame invalidation for AV1");
            }
        }

        // Use the larger of the two slices per frame preferences
        optimalSlicesPerFrame = (byte)Math.max(avcOptimalSlicesPerFrame, hevcOptimalSlicesPerFrame);
        LimeLog.info("Requesting "+optimalSlicesPerFrame+" slices per frame");

        if (consecutiveCrashCount % 2 == 1) {
            refFrameInvalidationAvc = refFrameInvalidationHevc = refFrameInvalidationAv1 = false;
            LimeLog.warning("Disabling RFI due to previous crash");
        }
    }

    public boolean isHevcSupported() {
        return hevcDecoder != null;
    }

    public boolean isAvcSupported() {
        return avcDecoder != null;
    }

    public boolean isHevcMain10Hdr10Supported() {
        if (hevcDecoder == null) {
            return false;
        }

        for (MediaCodecInfo.CodecProfileLevel profileLevel : hevcDecoder.getCapabilitiesForType("video/hevc").profileLevels) {
            if (profileLevel.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10) {
                LimeLog.info("HEVC decoder "+hevcDecoder.getName()+" supports HEVC Main10 HDR10");
                return true;
            }
        }

        return false;
    }

    public boolean isAv1Supported() {
        return av1Decoder != null;
    }

    public boolean isAv1Main10Supported() {
        if (av1Decoder == null) {
            return false;
        }

        for (MediaCodecInfo.CodecProfileLevel profileLevel : av1Decoder.getCapabilitiesForType("video/av01").profileLevels) {
            if (profileLevel.profile == MediaCodecInfo.CodecProfileLevel.AV1ProfileMain10HDR10) {
                LimeLog.info("AV1 decoder "+av1Decoder.getName()+" supports AV1 Main 10 HDR10");
                return true;
            }
        }

        return false;
    }

    public int getPreferredColorSpace() {
        // Default to Rec 709 which is probably better supported on modern devices.
        //
        // We are sticking to Rec 601 on older devices unless the device has an HEVC decoder
        // to avoid possible regressions (and they are < 5% of installed devices). If we have
        // an HEVC decoder, we will use Rec 709 (even for H.264) since we can't choose a
        // colorspace by codec (and it's probably safe to say a SoC with HEVC decoding is
        // plenty modern enough to handle H.264 VUI colorspace info).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O || hevcDecoder != null || av1Decoder != null) {
            return MoonBridge.COLORSPACE_REC_709;
        }
        else {
            return MoonBridge.COLORSPACE_REC_601;
        }
    }

    public int getPreferredColorRange() {
        if (prefs.fullRange) {
            return MoonBridge.COLOR_RANGE_FULL;
        }
        else {
            return MoonBridge.COLOR_RANGE_LIMITED;
        }
    }

    public void notifyVideoForeground() {
        foreground = true;
    }

    public void notifyVideoBackground() {
        foreground = false;
    }

    public int getActiveVideoFormat() {
        return this.videoFormat;
    }

    private MediaFormat createBaseMediaFormat(String mimeType) {
        MediaFormat videoFormat = MediaFormat.createVideoFormat(mimeType, initialWidth, initialHeight);

        // Avoid setting KEY_FRAME_RATE on Lollipop and earlier to reduce compatibility risk
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            videoFormat.setInteger(MediaFormat.KEY_FRAME_RATE, refreshRate);
        }

        // Populate keys for adaptive playback
        if (adaptivePlayback) {
            videoFormat.setInteger(MediaFormat.KEY_MAX_WIDTH, initialWidth);
            videoFormat.setInteger(MediaFormat.KEY_MAX_HEIGHT, initialHeight);
        }

        // Android 7.0 adds color options to the MediaFormat
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            videoFormat.setInteger(MediaFormat.KEY_COLOR_RANGE,
                    getPreferredColorRange() == MoonBridge.COLOR_RANGE_FULL ?
                            MediaFormat.COLOR_RANGE_FULL : MediaFormat.COLOR_RANGE_LIMITED);

            // If the stream is HDR-capable, the decoder will detect transitions in color standards
            // rather than us hardcoding them into the MediaFormat.
            if ((getActiveVideoFormat() & MoonBridge.VIDEO_FORMAT_MASK_10BIT) == 0) {
                // Set color format keys when not in HDR mode, since we know they won't change
                videoFormat.setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO);
                switch (getPreferredColorSpace()) {
                    case MoonBridge.COLORSPACE_REC_601:
                        videoFormat.setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT601_NTSC);
                        break;
                    case MoonBridge.COLORSPACE_REC_709:
                        videoFormat.setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709);
                        break;
                    case MoonBridge.COLORSPACE_REC_2020:
                        videoFormat.setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT2020);
                        break;
                }
            }
        }

        return videoFormat;
    }

    private void configureAndStartDecoder(MediaFormat format) {
        // Set HDR metadata if present
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (currentHdrMetadata != null) {
                ByteBuffer hdrStaticInfo = ByteBuffer.allocate(25).order(ByteOrder.LITTLE_ENDIAN);
                ByteBuffer hdrMetadata = ByteBuffer.wrap(currentHdrMetadata).order(ByteOrder.LITTLE_ENDIAN);

                // Create a HDMI Dynamic Range and Mastering InfoFrame as defined by CTA-861.3
                hdrStaticInfo.put((byte) 0); // Metadata type
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // RX
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // RY
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // GX
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // GY
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // BX
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // BY
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // White X
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // White Y
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // Max mastering luminance
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // Min mastering luminance
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // Max content luminance
                hdrStaticInfo.putShort(hdrMetadata.getShort()); // Max frame average luminance

                hdrStaticInfo.rewind();
                format.setByteBuffer(MediaFormat.KEY_HDR_STATIC_INFO, hdrStaticInfo);
            }
            else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                format.removeKey(MediaFormat.KEY_HDR_STATIC_INFO);
            }
        }

        // Only after a frame that didn't fit
        if (inputBufferSize.requested() > 0) {
            format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, inputBufferSize.requested());
        }

        LimeLog.info("Configuring with format: "+format);

        try {
            videoDecoder.configure(format, renderTarget, null, 0);
        } catch (IllegalArgumentException | IllegalStateException e) {
            if (inputBufferSize.requested() == 0) {
                throw e;
            }
            // Better with the decoder's own size than without video
            LimeLog.warning("Decoder rejected a bigger input buffer: " + e);
            inputBufferSize.rejected();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                format.removeKey(MediaFormat.KEY_MAX_INPUT_SIZE);
            } else {
                format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 0);
            }
            videoDecoder.reset();
            videoDecoder.configure(format, renderTarget, null, 0);
        }

        try {
            MediaCodecInfo __info = (android.os.Build.VERSION.SDK_INT >= 21) ? videoDecoder.getCodecInfo() : null;
            String __name = (__info != null) ? __info.getName() : "<unknown>";
            LimeLog.info("Decoder name: " + __name);

            try {  } catch (Throwable ignored) {}
} catch (Throwable t) {
            LimeLog.info("Decoder name: <unavailable>");
        }


        configuredFormat = format;

        // After reconfiguration, we must resubmit CSD buffers
        submittedCsd = false;
        vpsBuffers.clear();
        spsBuffers.clear();
        ppsBuffers.clear();

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            // This will contain the actual accepted input format attributes
            inputFormat = videoDecoder.getInputFormat();
            LimeLog.info("Input format: "+inputFormat);
        }

        videoDecoder.setVideoScalingMode(MediaCodec.VIDEO_SCALING_MODE_SCALE_TO_FIT);

        // Start the decoder

        if (useAsyncCodec) {
            try {
                if (codecCallbackThread == null) {
                    codecCallbackThread = new android.os.HandlerThread("CodecCb", android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY);
                    codecCallbackThread.start();
                }
                android.os.Handler cb = new android.os.Handler(codecCallbackThread.getLooper());
                videoDecoder.setCallback(new android.media.MediaCodec.Callback() {
                    @Override
                    public void onInputBufferAvailable(android.media.MediaCodec codec, int index) {
                        try { asyncInputQueue.offer(index); } catch (Throwable ignored) {}
                    }
                    @Override
                    public void onOutputBufferAvailable(android.media.MediaCodec codec, int index, android.media.MediaCodec.BufferInfo info) {
                        try {
                            // Write BufferInfo into compact per-index slot (cache-friendly)
                            if (index >= 0 && index < BUFFER_INFO_SLOTS) {
                                BufferInfoLite slot = outInfoByIndex[index];
                                if (slot == null) { slot = new BufferInfoLite(); outInfoByIndex[index] = slot; }
                                slot.set(info);
                            }
                             // Bounded queue: be conservative. If full, drop oldest only if the newcomer is meaningfully newer.
                                     if (!asyncOutputQueue.offer(index)) {
                                         // dentro MediaCodec.Callback, dove prima falliva:
                                         long vsyncNs = vsyncPeriodNsCached;
                                         long minDeltaNs = Math.max(1_000_000L, vsyncNs / 4L); // ≥1 ms guard
// se serve la cadenza stream:
                                         long streamNs = streamPeriodNsCached;
                                   long newPtsNs = (info != null ? info.presentationTimeUs : 0L) * 1000L;
                                    Integer oldest = asyncOutputQueue.peek();
                                   long oldPtsNs = 0L;
                                   if (oldest != null && oldest >= 0 && oldest < BUFFER_INFO_SLOTS) {
                                             BufferInfoLite bi = outInfoByIndex[oldest];
                                           if (bi != null) oldPtsNs = bi.ptsUs * 1000L;
                                        }
                                     if (newPtsNs - oldPtsNs >= minDeltaNs) {
                                             Integer oldIdx = asyncOutputQueue.poll();
                                            if (oldIdx != null && oldIdx >= 0) {
                                                   try { codec.releaseOutputBuffer(oldIdx, false); } catch (Throwable ignored) {} noteAppDrop();
                                                }
                                            if (!asyncOutputQueue.offer(index)) {
                                                    try { codec.releaseOutputBuffer(index, false); } catch (Throwable ignored) {} noteAppDrop();
                                                }
                                        } else {
                                             // Keep the current queue; drop the newcomer to avoid thrash
                                                    try { codec.releaseOutputBuffer(index, false); } catch (Throwable ignored) {} noteAppDrop();
                                        }
                                }

                        } catch (Throwable ignored) {}
                    }
                    @Override
                    public void onError(android.media.MediaCodec codec, android.media.MediaCodec.CodecException e) {
                        try { LimeLog.warning("[Video] MediaCodec async error: " + e); } catch (Throwable ignored) {}
                    }
                    @Override
                    public void onOutputFormatChanged(android.media.MediaCodec codec, android.media.MediaFormat format) {
                        try { LimeLog.info("[Video] MediaCodec async output format changed"); } catch (Throwable ignored) {}
                    }
                }, cb);
            } catch (Throwable ignored) {}
        }

        videoDecoder.start();

            // Vendor key audit: try runtime acceptance via setParameters
            try {
                String __auditName = null;
                try {
                    android.media.MediaCodecInfo __i = (android.os.Build.VERSION.SDK_INT >= 21) ? videoDecoder.getCodecInfo() : null;
                    __auditName = (__i != null) ? __i.getName() : null;
                } catch (Throwable ignored) {}

android.media.MediaFormat __inF = null, __outF = null;
                try { __inF = videoDecoder.getInputFormat(); } catch (Throwable ignored) {}
                try { __outF = videoDecoder.getOutputFormat(); } catch (Throwable ignored) {}
                MediaCodecHelper.finalizeDecoderAudit(__auditName, videoDecoder, format, __inF, __outF);
            } catch (Throwable ignored) {}


        MediaCodecHelper.applyFrameworkLowLatencyPostStart(videoDecoder, format.getString(MediaFormat.KEY_MIME));

        // Log which vendor parameters this decoder really declares, and which of ours it ignores
        try { MediaCodecHelper.logSupportedVendorParameters(videoDecoder, format); } catch (Throwable ignored) {}
// Diagnostics: dump negotiated input/output formats and check vendor keys acceptance
        try {
            MediaFormat __inF = videoDecoder.getInputFormat();
            MediaFormat __outF = videoDecoder.getOutputFormat();
            LimeLog.info("Decoder input format: " + (__inF != null ? __inF.toString() : "<null>"));
            LimeLog.info("Decoder output format: " + (__outF != null ? __outF.toString() : "<null>"));
        } catch (Throwable t) {
            LimeLog.info("Decoder formats unavailable after start");
        }


        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            legacyInputBuffers = videoDecoder.getInputBuffers();
        }
    }

    private boolean tryConfigureDecoder(MediaCodecInfo selectedDecoderInfo, MediaFormat format, boolean throwOnCodecError) {
        boolean configured = false;
        try {
            videoDecoder = MediaCodec.createByCodecName(selectedDecoderInfo.getName());
            configureAndStartDecoder(format);
            LimeLog.info("Using codec " + selectedDecoderInfo.getName() + " for hardware decoding " + format.getString(MediaFormat.KEY_MIME));
            activeDecoderName = selectedDecoderInfo.getName();
            configured = true;
        } catch (IllegalArgumentException e) {
            e.printStackTrace();
            if (throwOnCodecError) {
                throw e;
            }
        } catch (IllegalStateException e) {
            e.printStackTrace();
            if (throwOnCodecError) {
                throw e;
            }
        } catch (IOException e) {
            e.printStackTrace();
            if (throwOnCodecError) {
                throw new RuntimeException(e);
            }
        } finally {
            if (!configured && videoDecoder != null) {
                videoDecoder.release();
                videoDecoder = null;
            }
        }
        return configured;
    }

    public int initializeDecoder(boolean throwOnCodecError) {
        String mimeType;
        MediaCodecInfo selectedDecoderInfo;

        if ((videoFormat & MoonBridge.VIDEO_FORMAT_MASK_H264) != 0) {
            mimeType = "video/avc";
            selectedDecoderInfo = avcDecoder;

            if (avcDecoder == null) {
                LimeLog.severe("No available AVC decoder!");
                return -1;
            }

            if (initialWidth > 4096 || initialHeight > 4096) {
                LimeLog.severe("> 4K streaming only supported on HEVC");
                return -1;
            }

            // These fixups only apply to H264 decoders
            needsSpsBitstreamFixup = MediaCodecHelper.decoderNeedsSpsBitstreamRestrictions(selectedDecoderInfo.getName());
            needsBaselineSpsHack = MediaCodecHelper.decoderNeedsBaselineSpsHack(selectedDecoderInfo.getName());
            constrainedHighProfile = MediaCodecHelper.decoderNeedsConstrainedHighProfile(selectedDecoderInfo.getName());
            isExynos4 = MediaCodecHelper.isExynos4Device();
            if (needsSpsBitstreamFixup) {
                LimeLog.info("Decoder "+selectedDecoderInfo.getName()+" needs SPS bitstream restrictions fixup");
            }
            if (needsBaselineSpsHack) {
                LimeLog.info("Decoder "+selectedDecoderInfo.getName()+" needs baseline SPS hack");
            }
            if (constrainedHighProfile) {
                LimeLog.info("Decoder "+selectedDecoderInfo.getName()+" needs constrained high profile");
            }
            if (isExynos4) {
                LimeLog.info("Decoder "+selectedDecoderInfo.getName()+" is on Exynos 4");
            }

            refFrameInvalidationActive = refFrameInvalidationAvc;
        }
        else if ((videoFormat & MoonBridge.VIDEO_FORMAT_MASK_H265) != 0) {
            mimeType = "video/hevc";
            selectedDecoderInfo = hevcDecoder;

            if (hevcDecoder == null) {
                LimeLog.severe("No available HEVC decoder!");
                return -2;
            }

            refFrameInvalidationActive = refFrameInvalidationHevc;
        }
        else if ((videoFormat & MoonBridge.VIDEO_FORMAT_MASK_AV1) != 0) {
            mimeType = "video/av01";
            selectedDecoderInfo = av1Decoder;

            if (av1Decoder == null) {
                LimeLog.severe("No available AV1 decoder!");
                return -2;
            }

            refFrameInvalidationActive = refFrameInvalidationAv1;
        }
        else {
            // Unknown format
            LimeLog.severe("Unknown format");
            return -3;
        }
        adaptivePlayback = MediaCodecHelper.decoderSupportsAdaptivePlayback(selectedDecoderInfo, mimeType);
        fusedIdrFrame = MediaCodecHelper.decoderSupportsFusedIdrFrame(selectedDecoderInfo, mimeType);

        for (int tryNumber = 0;; tryNumber++) {
            LimeLog.info("Decoder configuration try: "+tryNumber);

            try { MediaCodecHelper.auditSetTryNumber(tryNumber); } catch (Throwable ignored) {}
MediaFormat mediaFormat = createBaseMediaFormat(mimeType);

            try { MediaCodecHelper.beginDecoderAudit(mediaFormat); } catch (Throwable ignored) {}
            // This will try low latency options until we find one that works (or we give up).
            boolean newFormat = MediaCodecHelper.setDecoderLowLatencyOptions(mediaFormat, selectedDecoderInfo, prefs.enableUltraLowLatency, tryNumber);
            if (prefs.mtkCodec2GameMode) {
                // Applied on every try: it's what the user asked for, and it's only set when the
                // decoder declares the keys (Android 12+).
                MediaCodecHelper.applyMtkCodec2GameMode(mediaFormat, selectedDecoderInfo,
                        refreshRate > 0 ? refreshRate : Math.round(prefs.fps));
            }
            //todo 色彩格式
//            MediaCodecInfo.CodecCapabilities codecCapabilities = selectedDecoderInfo.getCapabilitiesForType(mimeType);
//            int[] colorFormats=codecCapabilities.colorFormats;
//            for (int colorFormat : colorFormats) {
//                LimeLog.info("Decoder configuration colorFormats: "+colorFormat);
//            }
            // Throw the underlying codec exception on the last attempt if the caller requested it
            if (tryConfigureDecoder(selectedDecoderInfo, mediaFormat, !newFormat && throwOnCodecError)) {
                // Success!
                break;
            }

            if (!newFormat) {
                // We couldn't even configure a decoder without any low latency options
                return -5;
            }
        }

        if (!USE_FRAME_RENDER_TIME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                videoDecoder.setOnFrameRenderedListener(new MediaCodec.OnFrameRenderedListener() {
                    @Override
                    public void onFrameRendered(MediaCodec mediaCodec, long presentationTimeUs, long renderTimeNanos) {
                        onFrameShown(presentationTimeUs, renderTimeNanos);
                    }
                }, null);
            } catch (Throwable t) {
                LimeLog.info("OnFrameRenderedListener unavailable: " + t);
            }
        }
        if (USE_FRAME_RENDER_TIME && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            videoDecoder.setOnFrameRenderedListener(new MediaCodec.OnFrameRenderedListener() {
                @Override
                public void onFrameRendered(MediaCodec mediaCodec, long presentationTimeUs, long renderTimeNanos) {
                    long delta = (renderTimeNanos / 1000000L) - (presentationTimeUs / 1000);
                    if (delta >= 0 && delta < 1000) {
                        if (USE_FRAME_RENDER_TIME) {
                            activeWindowVideoStats.totalTimeMs += delta;
                        }
                    }
                }
            }, null);
        }

        return 0;
    }

    @Override
    public int setup(int format, int width, int height, int redrawRate) {
        this.targetFps = (redrawRate > 0 ? redrawRate : 60);
        
        try { refreshTimingSafely(activity); } catch (Throwable ignored) {}
this.initialWidth = invertResolution ? height : width;
        this.initialHeight = invertResolution ? width : height;
        this.videoFormat = format;
        this.refreshRate = redrawRate;

        return initializeDecoder(false);
    }

    // Asynchronous mode only: ends the callback thread and forgets the buffer indexes it delivered,
    // which are no longer valid once the decoder is stopped, reset or released.
    private void stopAsyncCallbacks() {
        if (!useAsyncCodec) {
            return;
        }

        if (codecCallbackThread != null) {
            codecCallbackThread.quitSafely();
            try {
                codecCallbackThread.join(500);
            } catch (InterruptedException e) {
                // Leave the interrupt status as it was for our caller
                Thread.currentThread().interrupt();
            }
            codecCallbackThread = null;
        }
        asyncInputQueue.clear();
        asyncOutputQueue.clear();
        Arrays.fill(outInfoByIndex, null);
    }

    // All threads that interact with the MediaCodec instance must call this function regularly!
    private boolean doCodecRecoveryIfRequired(int quiescenceFlag) {
        // NB: We cannot check 'stopping' here because we could end up bailing in a partially
        // quiesced state that will cause the quiesced threads to never wake up.
        if (codecRecoveryType.get() == CR_RECOVERY_TYPE_NONE) {
            // Common case
            return false;
        }

        // We need some sort of recovery, so quiesce all threads before starting that
        synchronized (codecRecoveryMonitor) {
            if (choreographerHandlerThread == null) {
                // If we have no choreographer thread, we can just mark that as quiesced right now.
                codecRecoveryThreadQuiescedFlags |= CR_FLAG_CHOREOGRAPHER;
            }

            codecRecoveryThreadQuiescedFlags |= quiescenceFlag;

            // This is the final thread to quiesce, so let's perform the codec recovery now.
            if (codecRecoveryThreadQuiescedFlags == CR_FLAG_ALL) {
                // Input and output buffers are invalidated by stop() and reset().
                nextInputBuffer = null;
                nextInputBufferIndex = -1;
                outputBufferQueue.clear();
                vsyncPolicy.reset();
                EvenSteps steps = evenSteps;
                if (steps != null) {
                    steps.reset();
                }
                OneFramePerRefresh perRefresh = onePerRefresh;
                if (perRefresh != null) {
                    perRefresh.reset();
                }

                // If we just need a flush, do so now with all threads quiesced.
                if (codecRecoveryType.get() == CR_RECOVERY_TYPE_FLUSH) {
                    LimeLog.warning("Flushing decoder");
                    try {
                        videoDecoder.flush();
                        codecRecoveryType.set(CR_RECOVERY_TYPE_NONE);
                    } catch (IllegalStateException e) {
                        e.printStackTrace();

                        // Something went wrong during the restart, let's use a bigger hammer
                        // and try a reset instead.
                        codecRecoveryType.set(CR_RECOVERY_TYPE_RESTART);
                    }
                }

                // We don't count flushes as codec recovery attempts
                if (codecRecoveryType.get() != CR_RECOVERY_TYPE_NONE) {
                    codecRecoveryAttempts++;
                    LimeLog.info("Codec recovery attempt: "+codecRecoveryAttempts);
                }

                // For "recoverable" exceptions, we can just stop, reconfigure, and restart.
                if (codecRecoveryType.get() == CR_RECOVERY_TYPE_RESTART) {
                    LimeLog.warning("Trying to restart decoder after CodecException");
                    try {

                        stopAsyncCallbacks();
                        videoDecoder.stop();
                        configureAndStartDecoder(configuredFormat);
                        codecRecoveryType.set(CR_RECOVERY_TYPE_NONE);
                    } catch (IllegalArgumentException e) {
                        e.printStackTrace();

                        // Our Surface is probably invalid, so just stop
                        stopping = true;
                        codecRecoveryType.set(CR_RECOVERY_TYPE_NONE);
                    } catch (IllegalStateException e) {
                        e.printStackTrace();

                        // Something went wrong during the restart, let's use a bigger hammer
                        // and try a reset instead.
                        codecRecoveryType.set(CR_RECOVERY_TYPE_RESET);
                    }
                }

                // For "non-recoverable" exceptions on L+, we can call reset() to recover
                // without having to recreate the entire decoder again.
                if (codecRecoveryType.get() == CR_RECOVERY_TYPE_RESET && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    LimeLog.warning("Trying to reset decoder after CodecException");
                    try {
                        stopAsyncCallbacks();
                        videoDecoder.reset();
                        configureAndStartDecoder(configuredFormat);
                        codecRecoveryType.set(CR_RECOVERY_TYPE_NONE);
                    } catch (IllegalArgumentException e) {
                        e.printStackTrace();

                        // Our Surface is probably invalid, so just stop
                        stopping = true;
                        codecRecoveryType.set(CR_RECOVERY_TYPE_NONE);
                    } catch (IllegalStateException e) {
                        e.printStackTrace();

                        // Something went wrong during the reset, we'll have to resort to
                        // releasing and recreating the decoder now.
                    }
                }

                // If we _still_ haven't managed to recover, go for the nuclear option and just
                // throw away the old decoder and reinitialize a new one from scratch.
                if (codecRecoveryType.get() == CR_RECOVERY_TYPE_RESET) {
                    LimeLog.warning("Trying to recreate decoder after CodecException");
                    stopAsyncCallbacks();
                    videoDecoder.release();

                    try {
                        int err = initializeDecoder(true);
                        if (err != 0) {
                            throw new IllegalStateException("Decoder reset failed: " + err);
                        }
                        codecRecoveryType.set(CR_RECOVERY_TYPE_NONE);
                    } catch (IllegalArgumentException e) {
                        e.printStackTrace();

                        // Our Surface is probably invalid, so just stop
                        stopping = true;
                        codecRecoveryType.set(CR_RECOVERY_TYPE_NONE);
                    } catch (IllegalStateException e) {
                        // If we failed to recover after all of these attempts, just crash
                        if (!reportedCrash) {
                            reportedCrash = true;
                            crashListener.notifyCrash(e);
                        }
                        throw new RendererException(this, e);
                    }
                }

                outputStall.onStarted(System.nanoTime());

                // Wake all quiesced threads and allow them to begin work again
                codecRecoveryThreadQuiescedFlags = 0;
                codecRecoveryMonitor.notifyAll();
            }
            else {
                // If we haven't quiesced all threads yet, wait to be signalled after recovery.
                // The final thread to be quiesced will handle the codec recovery.
                while (codecRecoveryType.get() != CR_RECOVERY_TYPE_NONE) {
                    try {
                        LimeLog.info("Waiting to quiesce decoder threads: "+codecRecoveryThreadQuiescedFlags);
                        codecRecoveryMonitor.wait(1000);
                    } catch (InterruptedException e) {
                        e.printStackTrace();

                        // InterruptedException clears the thread's interrupt status. Since we can't
                        // handle that here, we will re-interrupt the thread to set the interrupt
                        // status back to true.
                        Thread.currentThread().interrupt();

                        break;
                    }
                }
            }
        }

        return true;
    }

    // Returns true if the exception is transient
    private boolean handleDecoderException(IllegalStateException e) {
        // Eat decoder exceptions if we're in the process of stopping
        if (stopping) {
            return false;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && e instanceof CodecException) {
            CodecException codecExc = (CodecException) e;

            if (codecExc.isTransient()) {
                // We'll let transient exceptions go
                LimeLog.warning(codecExc.getDiagnosticInfo());
                return true;
            }

            LimeLog.severe(codecExc.getDiagnosticInfo());

            // We can attempt a recovery or reset at this stage to try to start decoding again
            if (codecRecoveryAttempts < CR_MAX_TRIES) {
                // If the exception is non-recoverable or we already require a reset, perform a reset.
                // If we have no prior unrecoverable failure, we will try a restart instead.
                if (codecExc.isRecoverable()) {
                    if (codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_NONE, CR_RECOVERY_TYPE_RESTART)) {
                        LimeLog.info("Decoder requires restart for recoverable CodecException");
                        e.printStackTrace();
                    }
                    else if (codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_FLUSH, CR_RECOVERY_TYPE_RESTART)) {
                        LimeLog.info("Decoder flush promoted to restart for recoverable CodecException");
                        e.printStackTrace();
                    }
                    else if (codecRecoveryType.get() != CR_RECOVERY_TYPE_RESET && codecRecoveryType.get() != CR_RECOVERY_TYPE_RESTART) {
                        throw new IllegalStateException("Unexpected codec recovery type: " + codecRecoveryType.get());
                    }
                }
                else if (!codecExc.isRecoverable()) {
                    if (codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_NONE, CR_RECOVERY_TYPE_RESET)) {
                        LimeLog.info("Decoder requires reset for non-recoverable CodecException");
                        e.printStackTrace();
                    }
                    else if (codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_FLUSH, CR_RECOVERY_TYPE_RESET)) {
                        LimeLog.info("Decoder flush promoted to reset for non-recoverable CodecException");
                        e.printStackTrace();
                    }
                    else if (codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_RESTART, CR_RECOVERY_TYPE_RESET)) {
                        LimeLog.info("Decoder restart promoted to reset for non-recoverable CodecException");
                        e.printStackTrace();
                    }
                    else if (codecRecoveryType.get() != CR_RECOVERY_TYPE_RESET) {
                        throw new IllegalStateException("Unexpected codec recovery type: " + codecRecoveryType.get());
                    }
                }

                // The recovery will take place when all threads reach doCodecRecoveryIfRequired().
                return false;
            }
        }
        else {
            // IllegalStateException was primarily used prior to the introduction of CodecException.
            // Recovery from this requires a full decoder reset.
            //
            // NB: CodecException is an IllegalStateException, so we must check for it first.
            if (codecRecoveryAttempts < CR_MAX_TRIES) {
                if (codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_NONE, CR_RECOVERY_TYPE_RESET)) {
                    LimeLog.info("Decoder requires reset for IllegalStateException");
                    e.printStackTrace();
                }
                else if (codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_FLUSH, CR_RECOVERY_TYPE_RESET)) {
                    LimeLog.info("Decoder flush promoted to reset for IllegalStateException");
                    e.printStackTrace();
                }
                else if (codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_RESTART, CR_RECOVERY_TYPE_RESET)) {
                    LimeLog.info("Decoder restart promoted to reset for IllegalStateException");
                    e.printStackTrace();
                }
                else if (codecRecoveryType.get() != CR_RECOVERY_TYPE_RESET) {
                    throw new IllegalStateException("Unexpected codec recovery type: " + codecRecoveryType.get());
                }

                return false;
            }
        }

        // Only throw if we're not in the middle of codec recovery
        if (codecRecoveryType.get() == CR_RECOVERY_TYPE_NONE) {
            //
            // There seems to be a race condition with decoder/surface teardown causing some
            // decoders to to throw IllegalStateExceptions even before 'stopping' is set.
            // To workaround this while allowing real exceptions to propagate, we will eat the
            // first exception. If we are still receiving exceptions 3 seconds later, we will
            // throw the original exception again.
            //
            if (initialException != null) {
                // This isn't the first time we've had an exception processing video
                if (SystemClock.uptimeMillis() - initialExceptionTimestamp >= EXCEPTION_REPORT_DELAY_MS) {
                    // It's been over 3 seconds and we're still getting exceptions. Throw the original now.
                    if (!reportedCrash) {
                        reportedCrash = true;
                        crashListener.notifyCrash(initialException);
                    }
                    throw initialException;
                }
            }
            else {
                // This is the first exception we've hit
                initialException = new RendererException(this, e);
                initialExceptionTimestamp = SystemClock.uptimeMillis();
            }
        }

        // Not transient
        return false;
    }

    @Override
    public void doFrame(long frameTimeNanos) {
        // Do nothing if we're stopping
        if (stopping) {
            return;
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            frameTimeNanos -= activity.getWindowManager().getDefaultDisplay().getAppVsyncOffsetNanos();
        }

        renderQueuedFrame(frameTimeNanos);

        // Attempt codec recovery even if we have nothing to render right now. Recovery can still
        // be required even if the codec died before giving any output.
        doCodecRecoveryIfRequired(CR_FLAG_CHOREOGRAPHER);

        // Request another callback for next frame
        Choreographer.getInstance().postFrameCallback(this);
    }

    private void renderQueuedFrame(long frameTimeNanos) {
        // Don't render unless a new frame is due. This prevents microstutter when streaming
        // at a frame rate that doesn't match the display (such as 60 FPS on 120 Hz).
        long actualFrameTimeDeltaNs = frameTimeNanos - lastRenderedFrameTimeNanos;
        long expectedFrameTimeDeltaNs = 800000000 / refreshRate; // within 80% of the next frame
        if (actualFrameTimeDeltaNs >= expectedFrameTimeDeltaNs) {
            // Render up to one frame when in frame pacing mode.
            //
            // NB: Since the queue limit is 2, we won't starve the decoder of output buffers
            // by holding onto them for too long. This also ensures we will have that 1 extra
            // frame of buffer to smooth over network/rendering jitter.
            Integer nextOutputBuffer = outputBufferQueue.poll();
            if (nextOutputBuffer != null) {
                try {
                    noteRelease(queuedPtsByIndex[nextOutputBuffer % BUFFER_INFO_SLOTS], System.nanoTime(), frameTimeNanos);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        videoDecoder.releaseOutputBuffer(nextOutputBuffer, frameTimeNanos);
                    }
                    else {
                        if (android.os.Build.VERSION.SDK_INT >= 21) {
                            long __ts = System.nanoTime();
                            videoDecoder.releaseOutputBuffer(nextOutputBuffer, __ts);
                        } else {
                            if (android.os.Build.VERSION.SDK_INT >= 21) {
                                long __ts = System.nanoTime();
                                videoDecoder.releaseOutputBuffer(nextOutputBuffer, __ts);
                            } else {
                                videoDecoder.releaseOutputBuffer(nextOutputBuffer, true);
                            }
                        }
                    }

                    lastRenderedFrameTimeNanos = frameTimeNanos;
                    activeWindowVideoStats.totalFramesRendered++;
                } catch (IllegalStateException ignored) {
                    try {
                        // Try to avoid leaking the output buffer by releasing it without rendering
                        videoDecoder.releaseOutputBuffer(nextOutputBuffer, false);
                    } catch (IllegalStateException e) {
                        // This will leak nextOutputBuffer, but there's really nothing else we can do
                        e.printStackTrace();
                        handleDecoderException(e);
                    }
                }
            }
        }
    }

    private void startChoreographerThread() {
        if (prefs.framePacing != PreferenceConfiguration.FRAME_PACING_BALANCED && onePerRefresh == null) {
            // Not using Choreographer in this pacing mode
            return;
        }

        // We use a separate thread to avoid any main thread delays from delaying rendering
        choreographerHandlerThread = new android.os.HandlerThread("Video - Choreographer", Process.THREAD_PRIORITY_URGENT_DISPLAY);
        choreographerHandlerThread.start();

        // Start the frame callbacks
        choreographerHandler = new Handler(choreographerHandlerThread.getLooper());
        choreographerHandler.post(new Runnable() {
            @Override
            public void run() {
                if ((vsyncTargetedPresent || onePerRefresh != null) && Build.VERSION.SDK_INT >= 33) {
                    VsyncTracker tracker = new VsyncTracker();
                    android.view.Display display = activity.getWindowManager().getDefaultDisplay();
                    displayModeHz = display.getMode().getRefreshRate();
                    vsyncCallback = tracker;
                    Choreographer.getInstance().postVsyncCallback(tracker);
                } else {
                    Choreographer.getInstance().postFrameCallback(MediaCodecDecoderRenderer.this);
                }
            }
        });
    }

    private void startRendererThread()
    {
        rendererThread = new Thread() {
            @Override
            public void run() {
                // Boost thread priority to reduce decoding latency
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY);

                // Give the renderer thread a recognizable name for /proc and debugging
                try { Thread.currentThread().setName("MoonlightRenderer"); } catch (Throwable ignored) {}

                // Log TID and allowed CPUs before pin
                try {
                    int __tid = android.os.Process.myTid();
                    String __allowedBefore = com.limelight.utils.CpuAffinity.readAllowedCpuListForCurrentThread();
                    LimeLog.info("RendererAffinity: tid=" + __tid
                            + " allowed_before=" + __allowedBefore
                            + " preferBigCores=" + (prefs != null && prefs.preferBigCores));
                } catch (Throwable ignored) {}

// Best-effort: pin renderer thread to big cores if requested (non-root, optional JNI)
                try {
                    if (prefs != null && prefs.preferBigCores) {
                        try { int[] __perfMask = com.limelight.utils.CpuAffinity.detectPerfCpusAvoidPrimeOnly(); } catch (Throwable ignored) {}
                        int[] __perfMask = com.limelight.utils.CpuAffinity.detectPerfCpusAvoidPrimeOnly();
                        if (__perfMask != null && __perfMask.length >= 2) {
                            com.limelight.utils.CpuAffinity.setAffinity(__perfMask);
                        } else {
                            int[] __perfMask2 = com.limelight.utils.CpuAffinity.detectPerfCpusAvoidPrimeOnly();
                            if (__perfMask2 != null && __perfMask2.length >= 2) {
                                com.limelight.utils.CpuAffinity.setAffinity(__perfMask2);
                            } else {
                                com.limelight.utils.CpuAffinity.pinCurrentThreadToBigCoresIf(true);
                            }
                        }


                        // pin process-wide + boost hot threads (renderer/GL/Choreographer/Binder/MediaCodec) ---
                        try {
                            int[] __bigQR = com.limelight.utils.CpuAffinity.detectPerfCpusAvoidPrimeOnly();
                            if (__bigQR == null || __bigQR.length < 2) __bigQR = com.limelight.utils.CpuAffinity.detectBigCores();
                            if (__bigQR != null && __bigQR.length > 0) {
                                // Mass pin for all threads in this process
                                com.limelight.utils.CpuAffinity.pinAllThreadsToCores(__bigQR);

                                // Bump priority and re-affirm affinity for hot threads
                                int[] __tidsQR = com.limelight.utils.CpuAffinity.listTids();
                                for (int __tidQR : __tidsQR) {
                                    String __nameQR = com.limelight.utils.CpuAffinity.readThreadName(__tidQR);
                                    if (__nameQR == null) __nameQR = "";
                                    boolean __hotQR =
                                         __nameQR.contains("Renderer") ||
                                                 __nameQR.contains("RenderThread") ||
                                                 __nameQR.contains("GL") || __nameQR.contains("GLThread") ||
                                                 __nameQR.contains("Choreographer") ||
                                                 __nameQR.contains("MediaCodec") || __nameQR.contains("CCodec") || __nameQR.contains("CodecLooper") ||
                                                 __nameQR.contains("CodecCb") ||
                                                 __nameQR.startsWith("Binder:") || __nameQR.startsWith("HwBinder:");
                                    if (__hotQR) {
                                        try {
                                            android.os.Process.setThreadPriority(__tidQR,
                                                    android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY);
                                        } catch (Throwable ignored) {}
                                        try {
                                            com.limelight.utils.CpuAffinity.setAffinityForTid(__tidQR, __bigQR);
                                        } catch (Throwable ignored) {}
                                    }
                                }
                            }
                        } catch (Throwable ignored) {}
// Log what we tried to set (native detection) + the kernel result
                        int[] __bigNative = com.limelight.utils.CpuAffinity.detectBigCoresForDebug();
                        String __allowedAfter = com.limelight.utils.CpuAffinity.readAllowedCpuListForCurrentThread();
                        LimeLog.info("RendererAffinity: nativeLoaded=" + com.limelight.utils.CpuAffinity.isNativeLoaded()
                                + " big_native=" + java.util.Arrays.toString(__bigNative)
                                + " allowed_after=" + __allowedAfter);


                        // Remember what we pinned to and when
                        MediaCodecDecoderRenderer.this.lastAllowedMask = __allowedAfter;
                        MediaCodecDecoderRenderer.this.affinityPinned = true;
                        MediaCodecDecoderRenderer.this.lastAffinityRefreshNs = android.os.SystemClock.elapsedRealtimeNanos();
// Optional: current CPU
                        int __cpu = com.limelight.utils.CpuAffinity.getCurrentCpuOrMinus1();
                        LimeLog.info("RendererAffinity: current_cpu=" + __cpu);

                    }
                } catch (Throwable ignored) {}

                android.os.PerformanceHintManager.Session __hs = null;

// Performance Hint session (API 30+): guide scheduler to budget for our frame work
                if (android.os.Build.VERSION.SDK_INT >= 31 && context != null) {
                    try {
                        final long targetWorkNs = (long) (1_000_000_000L / Math.max(1, (targetFps > 0 ? targetFps : 60)));
                        android.os.PerformanceHintManager phm =
                                context.getSystemService(android.os.PerformanceHintManager.class);
                        if (phm != null) {
                            long rateNs = 0L;
                            try { rateNs = phm.getPreferredUpdateRateNanos(); } catch (Throwable ignored) {}
                            if (rateNs <= 0L) {
                                LimeLog.info("PHM: performance hints not supported on this device");
                            }
                            else {
                                int tid = android.os.Process.myTid();
                                android.os.PerformanceHintManager.Session hs =
                                        phm.createHintSession(new int[]{ tid }, targetWorkNs);
                                if (hs != null) {
                                    try { hs.updateTargetWorkDuration(targetWorkNs); } catch (Throwable ignored) {}
                                    // Keep the session so frames are reported to it and it gets closed on exit
                                    __hs = hs;
                                    hintRendererTid = tid;
                                    hintSubmitThreadAdded = false;
                                    hintSession = hs;
                                    LimeLog.info("PHM: session active (tid=" + tid + ", targetNs=" + targetWorkNs + ", rateNs=" + rateNs + ")");
                                }
                            }
                        }
                    } catch (Throwable ignored) {}
                }



                // Compute display refresh and vsync period once (fallback 60 Hz if unavailable)
                long vsyncPeriodNs;
                float displayHz = 60f;
                try {
                    if (Build.VERSION.SDK_INT >= 17 && context != null) {
                        android.view.Display d = ((android.view.WindowManager) context.getSystemService(android.content.Context.WINDOW_SERVICE)).getDefaultDisplay();
                        if (d != null) displayHz = d.getRefreshRate();
                    }
                } catch (Throwable ignored) {}
                if (displayHz <= 0f) displayHz = 60f;
                vsyncPeriodNs = (long) (1_000_000_000L / displayHz);

                // Stream cadence (targetFps set in setup(...))
                final int tfps = (targetFps > 0 ? targetFps : 60);
                final long streamPeriodNs = (long) (1_000_000_000L / Math.max(1, tfps));


                // Adaptive period selection to avoid added latency on high-refresh devices
                final boolean highRefresh = displayHz >= 90f;
                final boolean managedMode = (prefs != null && prefs.framePacing == PreferenceConfiguration.FRAME_PACING_BALANCED);
                // Use stream-aligned thresholds only on lower-refresh screens while in Balanced.
                final long periodNs = forceTightThresholds
                        ? vsyncPeriodNs
                        : ((managedMode && !highRefresh) ? Math.max(vsyncPeriodNs, streamPeriodNs) : vsyncPeriodNs);
                boolean isC2Decoder = false;
                try {
                    String decName = videoDecoder.getName();
                    if (decName != null) {
                        isC2Decoder = decName.toLowerCase(java.util.Locale.US).startsWith("c2.");
                    }
                } catch (Throwable ignored) {}

                // Aggressive/adaptive state
                final double EWMA_ALPHA = managedMode ? 0.15 : 0.25;
                final double MIN_FACTOR = 1.00;
                final double MAX_FACTOR = 1.20;

                long   lastDecoderPtsUs        = 0L;
                long   lastPresentNs           = 0L;
                long   lastDropNs              = 0L;
                int    lateStreak              = 0;
                int    tryAgainStreak          = 0;
                int    recentDrops             = 0;

                double ewmaInterArrivalNs      = (1_000_000_000.0 / Math.max(1, tfps));
                double ewmaDecodeToPresentNs = managedMode ? (periodNs * 0.80) : (periodNs * 0.70);
                double ewmaJitterNs = managedMode ? (periodNs * 0.15) : (periodNs * 0.10);

                BufferInfo info = new BufferInfo();
                while (!stopping) {

                    // Periodic sticky affinity refresh (cheap): re-pin if mask changed
                    if (prefs != null && prefs.preferBigCores) {
                        final long __now = android.os.SystemClock.elapsedRealtimeNanos();
                        if (__now - lastAffinityRefreshNs >= AFFINITY_REFRESH_NS) {
                            try {
                                String __maskBefore = com.limelight.utils.CpuAffinity.readAllowedCpuListForCurrentThread();
                                if (lastAllowedMask == null || !__maskBefore.equals(lastAllowedMask)) {
                                    com.limelight.utils.CpuAffinity.pinCurrentThreadToBigCoresIf(true);
                                    String __maskAfter = com.limelight.utils.CpuAffinity.readAllowedCpuListForCurrentThread();
                                    LimeLog.info("RendererAffinity: refresh_pin allowed_before=" + __maskBefore + " allowed_after=" + __maskAfter);
                                    lastAllowedMask = __maskAfter;
                                }
                            } catch (Throwable ignored) {}
                            lastAffinityRefreshNs = __now;
                        }
                    }
                    /* LATEST_ONLY_LOW_LATENCY */
if (preferLowerDelays) {
    try {
        final android.media.MediaCodec.BufferInfo lfrInfo = new android.media.MediaCodec.BufferInfo();

        // Tiny bounded wait to avoid spin; aim for slight latency reduction, not aggression
        int tUs = preferLowerDelaysTimeoutUs;
        if (tUs < 0) tUs = 0;
        if (tUs > 1000) tUs = 1000; // cap at 1.0 ms

        // 1) Get first available frame (async/sync-aware)
        final int first = nextOutputIndex(lfrInfo, tUs);
        if (first < 0) {
            // Nothing ready: gently expand micro-timeout
            preferLowerDelaysTimeoutUs = Math.min(1000, preferLowerDelaysTimeoutUs + 125);
        } else {
            final long firstPtsUs = lfrInfo.presentationTimeUs;
            final long nowNs = System.nanoTime();
            final long vsyncNs = (vsyncPeriodNsCached > 0L) ? vsyncPeriodNsCached : 16_666_667L;

            // Conservative drop policy:
            // - By default DO NOT drop.
            // - Allow at most ONE drop and only if the first frame is already "old".
            //   Threshold ~0.75 * vsync (tunable). This keeps fluidity on all SoCs.
            final long oldForDropNs = (vsyncNs * 3L) / 4L; // ~0.75 vsync
            final long ageNs = nowNs - (firstPtsUs * 1000L);

            int toPresent = first;
            boolean droppedFirst = false;

            if (ageNs > oldForDropNs) {
                // Frame is getting old: try to fetch ONE newer frame non-blocking
                final int maybeNewer = nextOutputIndex(lfrInfo, 0);
                if (maybeNewer >= 0) {
                    // Only drop if the newer is meaningfully newer (avoid 2 frames in same vsync)
                    final long newerPtsUs = lfrInfo.presentationTimeUs;
                    final long deltaNs = (newerPtsUs - firstPtsUs) * 1000L;
                    final long minIfdNs = vsyncNs / 4L; // need at least ~0.25 vsync spacing

                    if (deltaNs >= minIfdNs) {
                        // Drop the old one, keep the newer
                        try { videoDecoder.releaseOutputBuffer(first, /*render*/ false); } catch (Throwable ignored) {} noteAppDrop();
                        toPresent = maybeNewer;
                        droppedFirst = true;
                    } else {
                        // Not worth dropping: release the newer silently, present the first
                        try { videoDecoder.releaseOutputBuffer(maybeNewer, /*render*/ false); } catch (Throwable ignored) {} noteAppDrop();
                    }
                }
            }

            // Present immediately (boolean path) to avoid timestamp scheduling black screens
            try {
                long toPresentPtsUs = (toPresent == first) ? firstPtsUs : lfrInfo.presentationTimeUs;
                // Without a timestamp, Android uses the frame's own time
                noteRelease(toPresentPtsUs, System.nanoTime(), toPresentPtsUs * 1000L);
                videoDecoder.releaseOutputBuffer(toPresent, /*render*/ true);
                // Count it, otherwise the overlay under-reports fps with LFR on
                activeWindowVideoStats.totalFramesRendered++;
            } catch (Throwable ignored) {}

            // Lightly adapt micro-timeout: if we dropped, shrink; otherwise grow a bit
            if (droppedFirst) {
                preferLowerDelaysTimeoutUs = Math.max(0, preferLowerDelaysTimeoutUs - 125);
            } else {
                preferLowerDelaysTimeoutUs = Math.min(1000, preferLowerDelaysTimeoutUs + 62);
            }

            // Stats: decode→present EWMA (defensive)
            long usedPtsUs = (toPresent == first) ? firstPtsUs : lfrInfo.presentationTimeUs;
            final long d2pRaw = System.nanoTime() - (usedPtsUs * 1000L);
            final long d2p = (d2pRaw >= 0L) ? d2pRaw : 0L;
            ewmaDecodeToPresentNs += EWMA_ALPHA * (d2p - ewmaDecodeToPresentNs);
            try { updateDecodeLatencyStats(usedPtsUs); } catch (Throwable ignored) {}

            // We handled output here; skip generic drain for this loop
            continue;
        }
    } catch (Throwable ignored) {}
}
/* /LATEST_ONLY_LOW_LATENCY */

                    final EvenSteps evenSteps = MediaCodecDecoderRenderer.this.evenSteps;
                    if (evenSteps != null) {
                        releaseEvenSteps(evenSteps);
                    }

                    try {
                        // Try to output a frame
                        int outIndex = nextOutputIndex(info, getOutputDequeueTimeoutUs());

                        if (outIndex == MediaCodec.INFO_TRY_AGAIN_LATER) {
                            // backoff ridotto 0–500 µs
                            tryAgainStreak++;
                            int backoffUs = Math.min(getOutputDequeueTimeoutUs(), (tryAgainStreak <= 2) ? 250 : 500);
                            outIndex = nextOutputIndex(info, backoffUs);
                        } else {
                            tryAgainStreak = 0;
                        }

                        if (outIndex >= 0) {
                            // --- flags per gestire le statistiche in modo robusto ---
                            boolean statsUpdated = false;
                            boolean frameDropped = false;

                            long presentationTimeUs = info.presentationTimeUs;
                            int lastIndex = outIndex;

                            numFramesOut++;

                            // aggiorna inter-arrival
                            if (lastDecoderPtsUs != 0L) {
                                long interUs = presentationTimeUs - lastDecoderPtsUs;
                                if (interUs > 0) {
                                    double sample = interUs * 1000.0;
                                    ewmaInterArrivalNs += EWMA_ALPHA * (sample - ewmaInterArrivalNs);
                                }
                            }
                            lastDecoderPtsUs = presentationTimeUs;

                            final ArrivalLog arrivals = arrivalLog;
                            if (arrivals != null) {
                                arrivals.add(presentationTimeUs, System.nanoTime());
                            }

                            // Render the latest frame now if frame pacing isn't in balanced mode
                            if (prefs.framePacing != PreferenceConfiguration.FRAME_PACING_BALANCED) {
                                // Get the last output buffer in the queue (conditional coalesce ≤1)
                                {
                                    final long nowNs = System.nanoTime();
                                    final double __hz = Math.max(1.0, (double) tfps);
                                    final long __spNs = (long)(1_000_000_000L / __hz);
                                    final long lastAgeNs = nowNs - (presentationTimeUs * 1000L);
                                    long dropThresholdNs = (long)(__spNs * 1.35);
                                    // ensure at least one vsync worth when available (fallback: period + 1 ms)
                                    dropThresholdNs = Math.max(dropThresholdNs, (vsyncPeriodNs > 0 ? vsyncPeriodNs : (__spNs + 1_000_000L)));
                                    // EvenSteps, when working, decides by itself which frame goes out
                                    if (lastAgeNs >= dropThresholdNs && (evenSteps == null || !evenSteps.active(nowNs))) {
                                        int __idxOnce = nextOutputIndex(info, 0);
                                        if (__idxOnce >= 0) {
                                            videoDecoder.releaseOutputBuffer(lastIndex, false);
                                            frameDropped = true; // coalesce one older frame only (justified)
                                            noteAppDrop();
                                            if (evenSteps != null) {
                                                evenSteps.skip(presentationTimeUs, nowNs);
                                            }
                                            numFramesOut++;
                                            lastIndex = __idxOnce;
                                            presentationTimeUs = info.presentationTimeUs;
                                            if (arrivals != null) {
                                                arrivals.add(presentationTimeUs, nowNs);
                                            }
                                        }
                                    }
                                }
                                if (prefs.framePacing == PreferenceConfiguration.FRAME_PACING_MAX_SMOOTHNESS ||
                                        prefs.framePacing == PreferenceConfiguration.FRAME_PACING_CAP_FPS) {
                                    // In max smoothness or cap FPS mode, we want to never drop frames
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                        final long nowNs = System.nanoTime();
                                        final long frameAgeNs = nowNs - (presentationTimeUs * 1000L);

                                        // Smoothness: soglia più stretta 1.05..1.2×
                                        double pressure = Math.min(1.0, (ewmaJitterNs / vsyncPeriodNs) + (recentDrops * 0.1));
                                        double factorSmooth = 1.30 - 0.20 * (1.0 - pressure);
                                        factorSmooth = Math.max(1.10, Math.min(1.30, factorSmooth));

                                        long dropThresholdSmoothNs = (long)(periodNs * factorSmooth);

                                        final long dropThresholdHardNs = Math.max(dropThresholdSmoothNs * 5 / 2, dropThresholdSmoothNs + 1_000_000L);
                                        final boolean isLate = frameAgeNs >= dropThresholdSmoothNs;
                                        lateStreak = isLate ? (lateStreak + 1) : 0;
                                        final long __cooldownNs = (vsyncPeriodNs > 0 ? vsyncPeriodNs : periodNs);
                                        final boolean dropCooldownOk = (nowNs - lastDropNs) >= __cooldownNs;
                                        final boolean backlogLikely = (lateStreak >= 2) || (recentDrops >= 3);
                                        final boolean tooOldHard = frameAgeNs >= (dropThresholdHardNs - 250_000L);
                                        final long __vsyncNs = (vsyncPeriodNs > 0 ? vsyncPeriodNs : periodNs);
                                        final boolean __allowSoftDrop = (recentDrops == 0) || (frameAgeNs >= __vsyncNs);
                                        if ((tooOldHard || (isLate && backlogLikely && dropCooldownOk)) && __allowSoftDrop) {
                                            videoDecoder.releaseOutputBuffer(lastIndex, /* render */ false); noteAppDrop();
                                            frameDropped = true;
                                            lastDropNs = nowNs;
                                            recentDrops = Math.min(10, recentDrops + 1);
                                            continue;
                                        }

// Present per policy (near-now o TS=0 in smoothness/cap)
                                        // Without a timestamp, Android uses the frame's own time
                                        noteRelease(presentationTimeUs, nowNs, presentationTimeUs * 1000L);
                                        releaseWithPolicy(lastIndex, nowNs);
                                        lastPresentNs = nowNs;
                                        recentDrops = Math.max(0, recentDrops - 1);
// [STATS] update subito dopo il present
                                        updateDecodeLatencyStats(presentationTimeUs);
                                        statsUpdated = true;

                                    } else {
                                        if (android.os.Build.VERSION.SDK_INT >= 21) {
                                            long __ts = System.nanoTime();
                                            videoDecoder.releaseOutputBuffer(lastIndex, __ts);
                                        } else {
                                            if (android.os.Build.VERSION.SDK_INT >= 21) {
                                                long __ts = System.nanoTime();
                                                videoDecoder.releaseOutputBuffer(lastIndex, __ts);
                                            } else {
                                                videoDecoder.releaseOutputBuffer(lastIndex, false);
                                            }
                                        }

                                        // [STATS] anche su pre-Lollipop, dopo presentazione
                                        updateDecodeLatencyStats(presentationTimeUs);
                                        statsUpdated = true;
                                    }
                                }
                                else {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                        final long nowNs = System.nanoTime();

                                        // Never discard a frame here for being late: there is no newer one ready
                                        // (that case is handled above), so the screen would just repeat the previous
                                        // image. After a network hiccup that lost several of 120 fps. With a
                                        // timestamp of now, the system already shows only the newest frame per vsync.
                                        if (evenSteps != null) {
                                            evenSteps.offer(lastIndex, presentationTimeUs, nowNs);
                                            releaseEvenSteps(evenSteps);
                                        } else {
                                            final long renderNs = lowestLatencyTimestampNs(nowNs);
                                            noteRelease(presentationTimeUs, nowNs, renderNs);
                                            releaseWithPolicy(lastIndex, renderNs);
                                        }
                                        lastPresentNs = nowNs;

                                        // [STATS] update subito dopo il present
                                        updateDecodeLatencyStats(presentationTimeUs);
                                        statsUpdated = true;

                                    } else {
                                        if (android.os.Build.VERSION.SDK_INT >= 21) {
                                            long __ts = System.nanoTime();
                                            videoDecoder.releaseOutputBuffer(lastIndex, __ts);
                                        } else {
                                            if (android.os.Build.VERSION.SDK_INT >= 21) {
                                                long __ts = System.nanoTime();
                                                videoDecoder.releaseOutputBuffer(lastIndex, __ts);
                                            } else {
                                                videoDecoder.releaseOutputBuffer(lastIndex, false);
                                            }
                                        }

                                        // [STATS] anche su pre-Lollipop, dopo presentazione
                                        updateDecodeLatencyStats(presentationTimeUs);
                                        statsUpdated = true;
                                    }
                                }

                                activeWindowVideoStats.totalFramesRendered++;
                            }
                            else {
                                // For balanced frame pacing case, the Choreographer callback will handle rendering.
                                // We just put all frames into the output buffer queue and let it handle things.

                                // Discard the oldest buffer if we've exceeded our limit.
                                //
                                // NB: We have to do this on the producer side because the consumer may not
                                // run for a while (if there is a huge mismatch between stream FPS and display
                                // refresh rate).
                                if (outputBufferQueue.size() == OUTPUT_BUFFER_QUEUE_LIMIT) {
                                    try {
                                        videoDecoder.releaseOutputBuffer(outputBufferQueue.take(), false); noteAppDrop();
                                        frameDropped = true;
                                    } catch (InterruptedException e) {
                                        return;
                                    }
                                }

                                // Vsync-targeted path: release now, aimed at a refresh of its own
                                long __target = -1;
                                if (vsyncTargetedPresent && outputBufferQueue.isEmpty()) {
                                    __target = pickVsyncTargetNs(presentationTimeUs, System.nanoTime());
                                    if (__target < 0) {
                                        vsyncFallbacks++;
                                    }
                                }
                                if (__target >= 0) {
                                    noteRelease(presentationTimeUs, System.nanoTime(), __target);
                                    videoDecoder.releaseOutputBuffer(lastIndex, __target);
                                    activeWindowVideoStats.totalFramesRendered++;
                                } else {
                                // Add this buffer
                                queuedPtsByIndex[lastIndex % BUFFER_INFO_SLOTS] = presentationTimeUs;
                                outputBufferQueue.add(lastIndex);
                                }
                                // NB: in BALANCED non presentiamo qui; lasciamo il fallback stats sotto
                            }

                            // --- Fallback stats update ---
                            // Se non abbiamo aggiornato le stats in-branch e il frame non è stato droppato,
                            // aggiorniamo ora (ripristina il comportamento classico, utile per BALANCED).
                            if (!statsUpdated && !frameDropped) {
                                updateDecodeLatencyStats(presentationTimeUs);
                            }

                        } else {
                            switch (outIndex) {
                                case MediaCodec.INFO_TRY_AGAIN_LATER:
                                    break;
                                case MediaCodec.INFO_OUTPUT_FORMAT_CHANGED:
                                    LimeLog.info("Output format changed");
                                    outputFormat = videoDecoder.getOutputFormat();
                                    LimeLog.info("New output format: " + outputFormat);
                                    break;
                                default:
                                    break;
                            }
                        }
                    } catch (IllegalStateException e) {
                        handleDecoderException(e);
                    } finally {
                        doCodecRecoveryIfRequired(CR_FLAG_RENDER_THREAD);
                    }
                }

                // (A "no output for 1.2 s" watchdog used to sit here. It only ran once the loop
                // above had ended, that is while the stream was already closing, so all it did was
                // flush a decoder on its way out and log a false alarm. Hangs while streaming are
                // caught by checkOutputStall().)

// Close PHM session if created and restore affinity
                hintSession = null;
                try { if (__hs != null) __hs.close(); } catch (Throwable ignored) {}
                try {
                    com.limelight.utils.CpuAffinity.clearAllThreadsAffinityAllOnline();

                    // Reset sticky-affinity state
                    MediaCodecDecoderRenderer.this.affinityPinned = false;
                    MediaCodecDecoderRenderer.this.lastAllowedMask = null;
                    MediaCodecDecoderRenderer.this.lastAffinityRefreshNs = 0L;
                    LimeLog.info("RendererAffinity: cleared to all online CPUs");
                    // Log final mask after clearing (debug)
                    String __cleared = com.limelight.utils.CpuAffinity.readAllowedCpuListForCurrentThread();
                    LimeLog.info("RendererAffinity: cleared_mask=" + __cleared);
                } catch (Throwable ignored) {}
            }
        };
        rendererThread.setName("Video - Renderer (MediaCodec)");
        rendererThread.setPriority(Thread.NORM_PRIORITY + 2);
        rendererThread.start();
    }
    private boolean fetchNextInputBuffer() {
        long startTime;
        boolean codecRecovered;

        if (nextInputBuffer != null) {
            // We already have an input buffer
            return true;
        }

        startTime = SystemClock.uptimeMillis();

        try {
            // If we don't have an input buffer index yet, fetch one now
            while (nextInputBufferIndex < 0 && !stopping) {
                nextInputBufferIndex = nextInputIndex(10000);
                if (nextInputBufferIndex < 0 && checkOutputStall()) {
                    break;
                }
            }

            // Get the backing ByteBuffer for the input buffer index
            if (nextInputBufferIndex >= 0) {
                // Using the new getInputBuffer() API on Lollipop allows
                // the framework to do some performance optimizations for us
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    nextInputBuffer = videoDecoder.getInputBuffer(nextInputBufferIndex);
                    if (nextInputBuffer == null) {
                        // According to the Android docs, getInputBuffer() can return null "if the
                        // index is not a dequeued input buffer". I don't think this ever should
                        // happen but if it does, let's try to get a new input buffer next time.
                        nextInputBufferIndex = -1;
                    }
                }
                else {
                    nextInputBuffer = legacyInputBuffers[nextInputBufferIndex];

                    // Clear old input data pre-Lollipop
                    nextInputBuffer.clear();
                }
            }
        } catch (IllegalStateException e) {
            handleDecoderException(e);
            return false;
        } finally {
            codecRecovered = doCodecRecoveryIfRequired(CR_FLAG_INPUT_THREAD);
        }

        // If codec recovery is required, always return false to ensure the caller will request
        // an IDR frame to complete the codec recovery.
        if (codecRecovered) {
            return false;
        }

        int deltaMs = (int)(SystemClock.uptimeMillis() - startTime);

        if (deltaMs >= 20) {
            LimeLog.warning("Dequeue input buffer ran long: " + deltaMs + " ms");
        }

        if (nextInputBuffer == null) {
            // We've been hung for 5 seconds and no other exception was reported,
            // so generate a decoder hung exception
            if (deltaMs >= 5000 && initialException == null) {
                DecoderHungException decoderHungException = new DecoderHungException(deltaMs);
                if (!reportedCrash) {
                    reportedCrash = true;
                    crashListener.notifyCrash(decoderHungException);
                }
                throw new RendererException(this, decoderHungException);
            }

            return false;
        }

        return true;
    }

    @Override
    public void start() {
        outputStall.onStarted(System.nanoTime());
        vsyncTargetedPresent = shouldUseVsyncTargetedPresent();
        // Automatic and "Always" keep the smoothest behaviour; "Intermediate" waits less
        vsyncPolicy = new VsyncPresentPolicy(prefs != null && PreferenceConfiguration.VSYNC_PRESENT_FAST.equals(prefs.vsyncPresentMode));
        evenSteps = newEvenSteps();
        arrivalLog = evenSteps != null && AnonymousStats.isTester(activity) ? new ArrivalLog() : null;
        onePerRefresh = shouldUseOneFramePerRefresh() ? new OneFramePerRefresh(prefs.fps) : null;
        logDisplayDiagnostics();
        startRendererThread();
        startChoreographerThread();
        screenHz.start();
    }

    // !!! May be called even if setup()/start() fails !!!
    public void prepareForStop() {
        // Let the decoding code know to ignore codec exceptions now
        stopping = true;
        screenHz.stop();

        // Halt the rendering thread
        if (rendererThread != null) {
            rendererThread.interrupt();
        }

        // Stop any active codec recovery operations
        final boolean quitChoreographer;
        synchronized (codecRecoveryMonitor) {
            codecRecoveryType.set(CR_RECOVERY_TYPE_NONE);
            codecRecoveryMonitor.notifyAll();

            // This is called twice when the surface goes away before stop()
            quitChoreographer = choreographerHandler != null && choreographerHandler != choreographerQuitHandler;
            choreographerQuitHandler = choreographerHandler;
        }

        // Post a quit message to the Choreographer looper (if we have one)
        if (quitChoreographer) {
            choreographerHandler.post(new Runnable() {
                @Override
                public void run() {
                    // Don't allow any further messages to be queued
                    choreographerHandlerThread.quit();

                    // Deregister the frame callback (if registered)
                    Choreographer.getInstance().removeFrameCallback(MediaCodecDecoderRenderer.this);
                    if (Build.VERSION.SDK_INT >= 33 && vsyncCallback != null) {
                        Choreographer.getInstance().removeVsyncCallback((Choreographer.VsyncCallback) vsyncCallback);
                    }
                }
            });
        }
    }

    @Override
    public void stop() {
        // May be called already, but we'll call it now to be safe
        prepareForStop();
        stopPerfThread();

        // Wait for the Choreographer looper to shut down (if we have one)
        if (choreographerHandlerThread != null) {
            try {
                choreographerHandlerThread.join();
            } catch (InterruptedException e) {
                e.printStackTrace();

                // InterruptedException clears the thread's interrupt status. Since we can't
                // handle that here, we will re-interrupt the thread to set the interrupt
                // status back to true.
                Thread.currentThread().interrupt();
            }
        }

        // Wait for the renderer thread to shut down
        try {
            rendererThread.join();
        } catch (InterruptedException e) {
            e.printStackTrace();

            // InterruptedException clears the thread's interrupt status. Since we can't
            // handle that here, we will re-interrupt the thread to set the interrupt
            // status back to true.
            Thread.currentThread().interrupt();
        }
    }

    @Override
    public void cleanup() {
        stopAsyncCallbacks();
        videoDecoder.release();
    }

    @Override
    public void setHdrMode(boolean enabled, byte[] hdrMetadata) {
        // HDR metadata is only supported in Android 7.0 and later, so don't bother
        // restarting the codec on anything earlier than that.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            if (currentHdrMetadata != null && (!enabled || hdrMetadata == null)) {
                currentHdrMetadata = null;
            }
            else if (enabled && hdrMetadata != null && !Arrays.equals(currentHdrMetadata, hdrMetadata)) {
                currentHdrMetadata = hdrMetadata;
            }
            else {
                // Nothing to do
                return;
            }

            // If we reach this point, we need to restart the MediaCodec instance to
            // pick up the HDR metadata change. This will happen on the next input
            // or output buffer.

            // HACK: Reset codec recovery attempt counter, since this is an expected "recovery"
            codecRecoveryAttempts = 0;

            // Promote None/Flush to Restart and leave Reset alone
            if (!codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_NONE, CR_RECOVERY_TYPE_RESTART)) {
                codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_FLUSH, CR_RECOVERY_TYPE_RESTART);
            }
        }
    }

    // If the decoder hasn't returned a single frame since it was started with low latency, that
    // mode is what hangs it (it happened on the TCL G10's Codec2 Realtek decoder). Remember it, so
    // every later connection starts without it, and restart this one without it too.
    // Only Realtek decoders: low latency is the only known cause of a hang there. Elsewhere a
    // stall at startup can have other causes, and blocking it for good would cost latency on
    // every later stream; on Amazon's MediaTek/Amlogic decoders vdec-lowlatency is even what
    // keeps HEVC from hanging, so turning it off could freeze the Fire TV for good.
    private void fallBackFromLowLatencyIfHung() {
        try {
            if (outputStall.hadOutput() || configuredFormat == null ||
                    !configuredFormat.containsKey("low-latency")) {
                return;
            }
            final String name = videoDecoder.getName();
            if (!MediaCodecHelper.isRealtekDecoder(name) || !MediaCodecHelper.blockLowLatency(name)) {
                return;
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                configuredFormat.removeKey("low-latency");
                configuredFormat.removeKey("vdec-lowlatency");
            } else {
                // removeKey() is Android 10+: turn them off instead, or this restart hangs again
                configuredFormat.setInteger("low-latency", 0);
                if (configuredFormat.containsKey("vdec-lowlatency")) {
                    configuredFormat.setInteger("vdec-lowlatency", 0);
                }
            }
        } catch (Throwable t) {
            LimeLog.warning("Low latency fallback failed: " + t);
        }
    }

    // Returns true if a codec restart was requested because output stalled
    private boolean checkOutputStall() {
        if (codecRecoveryType.get() != CR_RECOVERY_TYPE_NONE) {
            return true;
        }
        final OutputStall.Action action = outputStall.check(System.nanoTime());
        if (action == OutputStall.Action.WAIT) {
            return false;
        }
        if (action == OutputStall.Action.RESET_AND_TELL) {
            // Several restarts and not one frame. Closing the app would be worse than a frozen
            // picture, which Back still leaves: say what is going on and keep trying
            activity.runOnUiThread(() ->
                    Toast.makeText(activity, R.string.decoder_not_responding, Toast.LENGTH_LONG).show());
        }
        LimeLog.warning("Decoder output stalled with no free input buffer: " + action);
        fallBackFromLowLatencyIfHung();
        // If another thread asked for a recovery meanwhile, that one does
        codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_NONE,
                action == OutputStall.Action.RESTART ? CR_RECOVERY_TYPE_RESTART : CR_RECOVERY_TYPE_RESET);
        return true;
    }

    private boolean queueNextInputBuffer(long timestampUs, int codecFlags) {
        boolean codecRecovered;

        try {
            videoDecoder.queueInputBuffer(nextInputBufferIndex,
                    0, nextInputBuffer.position(),
                    timestampUs, codecFlags);
            outputStall.onInput(System.nanoTime());

            // Track enqueue time for this PTS
            rememberEnqueueTime(timestampUs, System.nanoTime());

            // We need a new buffer now
            nextInputBufferIndex = -1;
            nextInputBuffer = null;
        } catch (IllegalStateException e) {
            if (handleDecoderException(e)) {
                // We encountered a transient error. In this case, just hold onto the buffer
                // (to avoid leaking it), clear it, and keep it for the next frame. We'll return
                // false to trigger an IDR frame to recover.
                nextInputBuffer.clear();
            }
            else {
                // We encountered a non-transient error. In this case, we will simply leak the
                // buffer because we cannot be sure we will ever succeed in queuing it.
                nextInputBufferIndex = -1;
                nextInputBuffer = null;
            }
            return false;
        } finally {
            codecRecovered = doCodecRecoveryIfRequired(CR_FLAG_INPUT_THREAD);
        }

        // If codec recovery is required, always return false to ensure the caller will request
        // an IDR frame to complete the codec recovery.
        if (codecRecovered) {
            return false;
        }

        // Fetch a new input buffer now while we have some time between frames
        // to have it ready immediately when the next frame arrives.
        //
        // We must propagate the return value here in order to properly handle
        // codec recovery happening in fetchNextInputBuffer(). If we don't, we'll
        // never get an IDR frame to complete the recovery process.
        return fetchNextInputBuffer();
    }

    private void doProfileSpecificSpsPatching(SeqParameterSet sps) {
        // Some devices benefit from setting constraint flags 4 & 5 to make this Constrained
        // High Profile which allows the decoder to assume there will be no B-frames and
        // reduce delay and buffering accordingly. Some devices (Marvell, Exynos 4) don't
        // like it so we only set them on devices that are confirmed to benefit from it.
        if (sps.profileIdc == 100 && constrainedHighProfile) {
            LimeLog.info("Setting constraint set flags for constrained high profile");
            sps.constraintSet4Flag = true;
            sps.constraintSet5Flag = true;
        }
        else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            // Force the constraints unset otherwise (some may be set by default)
            sps.constraintSet4Flag = false;
            sps.constraintSet5Flag = false;
        }
    }

    private HandlerThread perfThread;
    private Handler perfHandler;

    // Low-priority thread for the stats overlay text, so it never competes with decoding
    private synchronized Handler getPerfHandler() {
        if (perfHandler == null && !stopping) {
            perfThread = new HandlerThread("PerfOverlay", Process.THREAD_PRIORITY_BACKGROUND);
            perfThread.start();
            perfHandler = new Handler(perfThread.getLooper());
        }
        return perfHandler;
    }

    private synchronized void stopPerfThread() {
        if (perfThread != null) {
            perfThread.quitSafely();
            perfThread = null;
            perfHandler = null;
        }
    }

    // Runs on the PerfOverlay thread about once a second
    private void publishPerfStats(VideoStats lastTwo, VideoStatsFps fps, float displayedFps, float arrivalToDisplayMs) {
        if (stopping) {
            return;
        }
        String decoder;

        if ((videoFormat & MoonBridge.VIDEO_FORMAT_MASK_H264) != 0) {
            decoder = avcDecoder.getName();
        } else if ((videoFormat & MoonBridge.VIDEO_FORMAT_MASK_H265) != 0) {
            decoder = hevcDecoder.getName();
        } else if ((videoFormat & MoonBridge.VIDEO_FORMAT_MASK_AV1) != 0) {
            decoder = av1Decoder.getName();
        } else {
            decoder = "(unknown)";
        }

        float decodeTimeMs = (float)lastTwo.decoderTimeMs / lastTwo.totalFramesReceived;
        long rttInfo = MoonBridge.getEstimatedRttInfo();
        StringBuilder sb = new StringBuilder();
        if(prefs.enablePerfOverlayLite){
            // One short line: "Red 12 ms · Decod. 3.4 ms · Pérdida 0.0% · 60 FPS · 25.3 Mb/s"
            sb.append(context.getString(R.string.perf_overlay_lite_line,
                    (int)(rttInfo >> 32), decodeTimeMs,
                    lastTwo.totalFrames > 0 ? (float)lastTwo.framesLost / lastTwo.totalFrames * 100 : 0f,
                    fps.totalFps));
            if(TrafficStatsHelper.getPackageRxBytes(Process.myUid()) != TrafficStats.UNSUPPORTED){
                long netData=TrafficStatsHelper.getPackageRxBytes(Process.myUid())+TrafficStatsHelper.getPackageTxBytes(Process.myUid());
                float bytesPerSec = netRate.update(netData, SystemClock.uptimeMillis());
                if(bytesPerSec >= 0){
                    sb.append(" \u00b7 ").append(context.getString(R.string.perf_overlay_lite_mbps, bytesPerSec * 8f / 1e6f));
                }
            }
        }else{
            sb.append(context.getString(R.string.perf_overlay_streamdetails, initialWidth + "x" + initialHeight, fps.totalFps)).append('\n');
            sb.append(context.getString(R.string.perf_overlay_decoder, decoder)).append('\n');
            sb.append(context.getString(R.string.perf_overlay_incomingfps, fps.receivedFps)).append('\n');
            sb.append(context.getString(R.string.perf_overlay_renderingfps, fps.renderedFps)).append('\n');
            sb.append(context.getString(fallingBehind ? R.string.perf_overlay_devicedrops : R.string.perf_overlay_netdrops,
                    (float)lastTwo.framesLost / lastTwo.totalFrames * 100)).append('\n');
            if(TrafficStatsHelper.getPackageRxBytes(Process.myUid()) != TrafficStats.UNSUPPORTED){
                long netData=TrafficStatsHelper.getPackageRxBytes(Process.myUid())+TrafficStatsHelper.getPackageTxBytes(Process.myUid());
                float bytesPerSec = netRate.update(netData, SystemClock.uptimeMillis());
                if(bytesPerSec >= 0){
                    sb.append(context.getString(R.string.perf_overlay_lite_bandwidth) + ": ");
                    float realtimeNetData=bytesPerSec/1024f;
                    if(realtimeNetData>=1000){
                        sb.append(String.format("%.2f", realtimeNetData/1024f) +"M/s\n");
                    }else{
                        sb.append(String.format("%.2f", realtimeNetData) +"K/s\n");
                    }
                }
            }
            sb.append(context.getString(R.string.perf_overlay_netlatency,
                    (int)(rttInfo >> 32), (int)rttInfo)).append('\n');
            if (lastTwo.framesWithHostProcessingLatency > 0) {
                sb.append(context.getString(R.string.perf_overlay_hostprocessinglatency,
                        (float)lastTwo.minHostProcessingLatency / 10,
                        (float)lastTwo.maxHostProcessingLatency / 10,
                        (float)lastTwo.totalHostProcessingLatency / 10 / lastTwo.framesWithHostProcessingLatency)).append('\n');
            }
            sb.append(context.getString(R.string.perf_overlay_dectime, decodeTimeMs));
            if (displayedFps >= 0) {
                float hz = screenHz.current();
                sb.append('\n').append(screenTimeUnknown ?
                        context.getString(R.string.perf_overlay_delivered,
                                displayedFps, Math.max(0f, arrivalToDisplayMs)) : hz > 0 ?
                        context.getString(R.string.perf_overlay_displayed_hz,
                                ScreenHz.visibleFps(displayedFps, hz), hz, Math.max(0f, arrivalToDisplayMs)) :
                        context.getString(R.string.perf_overlay_displayed,
                                displayedFps, Math.max(0f, arrivalToDisplayMs)));
            }
        }
        String fullLog = sb.toString();
        if(prefs.enablePerfOverlay) {
            perfListener.onPerfUpdate(fullLog);
        }
        // Best latency is only met at requested highest fps, rest can be ignored
        boolean targetFpsMatched = ((int) fps.totalFps == (int) prefs.fps);
        if(minDecodeTime > decodeTimeMs && targetFpsMatched) {
            minDecodeTimeFullLog = fullLog;
            minDecodeTime = decodeTimeMs;
        }
    }

    @SuppressWarnings("deprecation")
    @Override
    public int submitDecodeUnit(byte[] decodeUnitData, int decodeUnitLength, int decodeUnitType,
                                int frameNumber, int frameType, char frameHostProcessingLatency,
                                long receiveTimeMs, long enqueueTimeMs, int presentationTimeMs) {
        if (stopping) {
            // Don't bother if we're stopping
            return MoonBridge.DR_OK;
        }

        boostReceiveThread();
        addSubmitThreadToHintSession();

        if (lastFrameNumber == 0) {
            activeWindowVideoStats.measurementStartTimestamp = SystemClock.uptimeMillis();
        } else if (frameNumber != lastFrameNumber && frameNumber != lastFrameNumber + 1) {
            // We can receive the same "frame" multiple times if it's an IDR frame.
            // In that case, each frame start NALU is submitted independently.
            activeWindowVideoStats.framesLost += frameNumber - lastFrameNumber - 1;
            activeWindowVideoStats.totalFrames += frameNumber - lastFrameNumber - 1;
            activeWindowVideoStats.frameLossEvents++;
        }

        // Reset CSD data for each IDR frame
        if (lastFrameNumber != frameNumber && frameType == MoonBridge.FRAME_TYPE_IDR) {
            vpsBuffers.clear();
            spsBuffers.clear();
            ppsBuffers.clear();
        }

        if (frameNumber != lastFrameNumber) {
            long rxNs = System.nanoTime();
            if (sessRxFrames++ == 0) {
                sessRxFirstNs = rxNs;
            }
            sessRxLastNs = rxNs;
            winRxFrames++;
            frameFlow.onFrame(lastFrameNumber == 0 ? 0 : frameNumber - lastFrameNumber - 1, receiveTimeMs,
                    presentationTimeMs);
        }
        frameFlow.onData(decodeUnitLength);

        lastFrameNumber = frameNumber;

        // Flip stats windows roughly every second
        if (SystemClock.uptimeMillis() >= activeWindowVideoStats.measurementStartTimestamp + 1000) {
            long rttInfo = MoonBridge.getEstimatedRttInfo();
            if (rttInfo != -1) {
                int rttMs = (int) (rttInfo >> 32);
                sessRttSumMs += rttMs;
                sessRttMaxMs = Math.max(sessRttMaxMs, rttMs);
                synchronized (sessRttVariation) {
                    sessRttVariation.add((int) rttInfo);
                }
                sessRttSamples++;
            }
            // Before the overlay reads it, so its "shown" fps cover the same seconds as the other lines
            flipDisplayStatsWindow();
            if (activeWindowVideoStats.totalFramesReceived > 0) {
                float decodeMs = (float) activeWindowVideoStats.decoderTimeMs / activeWindowVideoStats.totalFramesReceived;
                fallingBehind = DecoderLoad.fallingBehind(Math.max(decodeMs, lastArrivalToDisplayMs), refreshRate,
                        rttInfo != -1 ? (int) rttInfo : -1);
            }
            if (prefs.enablePerfOverlay || prefs.enablePerfLogging) {
                // Only copy the numbers here: this is the video thread. Text formatting, the
                // traffic counters and the overlay update run on a low-priority thread.
                final VideoStats lastTwo = new VideoStats();
                lastTwo.add(lastWindowVideoStats);
                lastTwo.add(activeWindowVideoStats);
                // getFps() reads the clock, so take it now
                final VideoStatsFps fps = lastTwo.getFps();
                final float displayedFps = lastDisplayedFps;
                final float arrivalToDisplayMs = lastArrivalToDisplayMs;
                Handler h = getPerfHandler();
                if (h != null) {
                    h.post(() -> publishPerfStats(lastTwo, fps, displayedFps, arrivalToDisplayMs));
                }
            }
            globalVideoStats.add(activeWindowVideoStats);
            lastWindowVideoStats.copy(activeWindowVideoStats);
            activeWindowVideoStats.clear();
            activeWindowVideoStats.measurementStartTimestamp = SystemClock.uptimeMillis();
        }

        boolean csdSubmittedForThisFrame = false;

        // IDR frames require special handling for CSD buffer submission
        if (frameType == MoonBridge.FRAME_TYPE_IDR) {
            // H264 SPS
            if (decodeUnitType == MoonBridge.BUFFER_TYPE_SPS && (videoFormat & MoonBridge.VIDEO_FORMAT_MASK_H264) != 0) {
                numSpsIn++;

                ByteBuffer spsBuf = ByteBuffer.wrap(decodeUnitData);
                int startSeqLen = decodeUnitData[2] == 0x01 ? 3 : 4;

                // Skip to the start of the NALU data
                spsBuf.position(startSeqLen + 1);

                // The H264Utils.readSPS function safely handles
                // Annex B NALUs (including NALUs with escape sequences)
                SeqParameterSet sps = H264Utils.readSPS(spsBuf);

                // Some decoders rely on H264 level to decide how many buffers are needed
                // Since we only need one frame buffered, we'll set the level as low as we can
                // for known resolution combinations. Reference frame invalidation may need
                // these, so leave them be for those decoders.
                if (!refFrameInvalidationActive && Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                    if (initialWidth <= 720 && initialHeight <= 480 && refreshRate <= 60) {
                        // Max 5 buffered frames at 720x480x60
                        LimeLog.info("Patching level_idc to 31");
                        sps.levelIdc = 31;
                    }
                    else if (initialWidth <= 1280 && initialHeight <= 720 && refreshRate <= 60) {
                        // Max 5 buffered frames at 1280x720x60
                        LimeLog.info("Patching level_idc to 32");
                        sps.levelIdc = 32;
                    }
                    else if (initialWidth <= 1920 && initialHeight <= 1080 && refreshRate <= 60) {
                        // Max 4 buffered frames at 1920x1080x64
                        LimeLog.info("Patching level_idc to 42");
                        sps.levelIdc = 42;
                    }
                    else {
                        // Leave the profile alone (currently 5.0)
                    }
                }

                // TI OMAP4 requires a reference frame count of 1 to decode successfully. Exynos 4
                // also requires this fixup.
                //
                // I'm doing this fixup for all devices because I haven't seen any devices that
                // this causes issues for. At worst, it seems to do nothing and at best it fixes
                // issues with video lag, hangs, and crashes.
                //
                // It does break reference frame invalidation, so we will not do that for decoders
                // where we've enabled reference frame invalidation.
                if (!refFrameInvalidationActive) {
                    LimeLog.info("Patching num_ref_frames in SPS");
                    sps.numRefFrames = 1;
                }

                // GFE 2.5.11 changed the SPS to add additional extensions. Some devices don't like these
                // so we remove them here on old devices unless these devices also support HEVC.
                // See getPreferredColorSpace() for further information.
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O &&
                        sps.vuiParams != null &&
                        hevcDecoder == null &&
                        av1Decoder == null) {
                    sps.vuiParams.videoSignalTypePresentFlag = false;
                    sps.vuiParams.colourDescriptionPresentFlag = false;
                    sps.vuiParams.chromaLocInfoPresentFlag = false;
                }

                // Some older devices used to choke on a bitstream restrictions, so we won't provide them
                // unless explicitly whitelisted. For newer devices, leave the bitstream restrictions present.
                if (needsSpsBitstreamFixup || isExynos4 || Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    // The SPS that comes in the current H264 bytestream doesn't set bitstream_restriction_flag
                    // or max_dec_frame_buffering which increases decoding latency on Tegra.

                    // If the encoder didn't include VUI parameters in the SPS, add them now
                    if (sps.vuiParams == null) {
                        LimeLog.info("Adding VUI parameters");
                        sps.vuiParams = new VUIParameters();
                    }

                    // GFE 2.5.11 started sending bitstream restrictions
                    if (sps.vuiParams.bitstreamRestriction == null) {
                        LimeLog.info("Adding bitstream restrictions");
                        sps.vuiParams.bitstreamRestriction = new VUIParameters.BitstreamRestriction();
                        sps.vuiParams.bitstreamRestriction.motionVectorsOverPicBoundariesFlag = true;
                        sps.vuiParams.bitstreamRestriction.maxBytesPerPicDenom = 2;
                        sps.vuiParams.bitstreamRestriction.maxBitsPerMbDenom = 1;
                        sps.vuiParams.bitstreamRestriction.log2MaxMvLengthHorizontal = 16;
                        sps.vuiParams.bitstreamRestriction.log2MaxMvLengthVertical = 16;
                        sps.vuiParams.bitstreamRestriction.numReorderFrames = 0;
                    }
                    else {
                        LimeLog.info("Patching bitstream restrictions");
                    }

                    // Some devices throw errors if maxDecFrameBuffering < numRefFrames
                    sps.vuiParams.bitstreamRestriction.maxDecFrameBuffering = sps.numRefFrames;

                    // These values are the defaults for the fields, but they are more aggressive
                    // than what GFE sends in 2.5.11, but it doesn't seem to cause picture problems.
                    // We'll leave these alone for "modern" devices just in case they care.
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                        sps.vuiParams.bitstreamRestriction.maxBytesPerPicDenom = 2;
                        sps.vuiParams.bitstreamRestriction.maxBitsPerMbDenom = 1;
                    }

                    // log2_max_mv_length_horizontal and log2_max_mv_length_vertical are set to more
                    // conservative values by GFE 2.5.11. We'll let those values stand.
                }
                else if (sps.vuiParams != null) {
                    // Devices that didn't/couldn't get bitstream restrictions before GFE 2.5.11
                    // will continue to not receive them now
                    sps.vuiParams.bitstreamRestriction = null;
                }

                // If we need to hack this SPS to say we're baseline, do so now
                if (needsBaselineSpsHack) {
                    LimeLog.info("Hacking SPS to baseline");
                    sps.profileIdc = 66;
                    savedSps = sps;
                }

                // Patch the SPS constraint flags
                doProfileSpecificSpsPatching(sps);

                // The H264Utils.writeSPS function safely handles
                // Annex B NALUs (including NALUs with escape sequences)
                ByteBuffer escapedNalu = H264Utils.writeSPS(sps, decodeUnitLength);

                // Construct the patched SPS
                byte[] naluBuffer = new byte[startSeqLen + 1 + escapedNalu.limit()];
                System.arraycopy(decodeUnitData, 0, naluBuffer, 0, startSeqLen + 1);
                escapedNalu.get(naluBuffer, startSeqLen + 1, escapedNalu.limit());

                // Batch this to submit together with other CSD per AOSP docs
                spsBuffers.add(naluBuffer);
                return MoonBridge.DR_OK;
            }
            else if (decodeUnitType == MoonBridge.BUFFER_TYPE_VPS) {
                numVpsIn++;

                // Batch this to submit together with other CSD per AOSP docs
                byte[] naluBuffer = new byte[decodeUnitLength];
                System.arraycopy(decodeUnitData, 0, naluBuffer, 0, decodeUnitLength);
                vpsBuffers.add(naluBuffer);
                return MoonBridge.DR_OK;
            }
            // Only the HEVC SPS hits this path (H.264 is handled above)
            else if (decodeUnitType == MoonBridge.BUFFER_TYPE_SPS) {
                numSpsIn++;

                // Batch this to submit together with other CSD per AOSP docs
                byte[] naluBuffer = new byte[decodeUnitLength];
                System.arraycopy(decodeUnitData, 0, naluBuffer, 0, decodeUnitLength);
                spsBuffers.add(naluBuffer);
                return MoonBridge.DR_OK;
            }
            else if (decodeUnitType == MoonBridge.BUFFER_TYPE_PPS) {
                numPpsIn++;

                // Batch this to submit together with other CSD per AOSP docs
                byte[] naluBuffer = new byte[decodeUnitLength];
                System.arraycopy(decodeUnitData, 0, naluBuffer, 0, decodeUnitLength);
                ppsBuffers.add(naluBuffer);
                return MoonBridge.DR_OK;
            }
            else if ((videoFormat & (MoonBridge.VIDEO_FORMAT_MASK_H264 | MoonBridge.VIDEO_FORMAT_MASK_H265)) != 0) {
                // If this is the first CSD blob or we aren't supporting fused IDR frames, we will
                // submit the CSD blob in a separate input buffer for each IDR frame.
                if (!submittedCsd || !fusedIdrFrame) {
                    if (!fetchNextInputBuffer()) {
                        return MoonBridge.DR_NEED_IDR;
                    }

                    // Submit all CSD when we receive the first non-CSD blob in an IDR frame
                    for (byte[] vpsBuffer : vpsBuffers) {
                        nextInputBuffer.put(vpsBuffer);
                    }
                    for (byte[] spsBuffer : spsBuffers) {
                        nextInputBuffer.put(spsBuffer);
                    }
                    for (byte[] ppsBuffer : ppsBuffers) {
                        nextInputBuffer.put(ppsBuffer);
                    }

                    if (!queueNextInputBuffer(0, MediaCodec.BUFFER_FLAG_CODEC_CONFIG)) {
                        return MoonBridge.DR_NEED_IDR;
                    }

                    // Remember that we already submitted CSD for this frame, so we don't do it
                    // again in the fused IDR case below.
                    csdSubmittedForThisFrame = true;

                    // Remember that we submitted CSD globally for this MediaCodec instance
                    submittedCsd = true;

                    if (needsBaselineSpsHack) {
                        needsBaselineSpsHack = false;

                        if (!replaySps()) {
                            return MoonBridge.DR_NEED_IDR;
                        }

                        LimeLog.info("SPS replay complete");
                    }
                }
            }
        }

        if (frameHostProcessingLatency != 0) {
            if (activeWindowVideoStats.minHostProcessingLatency != 0) {
                activeWindowVideoStats.minHostProcessingLatency = (char) Math.min(activeWindowVideoStats.minHostProcessingLatency, frameHostProcessingLatency);
            } else {
                activeWindowVideoStats.minHostProcessingLatency = frameHostProcessingLatency;
            }
            activeWindowVideoStats.framesWithHostProcessingLatency += 1;
        }
        activeWindowVideoStats.maxHostProcessingLatency = (char) Math.max(activeWindowVideoStats.maxHostProcessingLatency, frameHostProcessingLatency);
        activeWindowVideoStats.totalHostProcessingLatency += frameHostProcessingLatency;

        activeWindowVideoStats.totalFramesReceived++;
        activeWindowVideoStats.totalFrames++;

        if (!FRAME_RENDER_TIME_ONLY) {
            // Count time from first packet received to enqueue time as receive time
            // We will count DU queue time as part of decoding, because it is directly
            // caused by a slow decoder.
            activeWindowVideoStats.totalTimeMs += enqueueTimeMs - receiveTimeMs;
        }

        if (!fetchNextInputBuffer()) {
            return MoonBridge.DR_NEED_IDR;
        }

        int codecFlags = 0;

        if (frameType == MoonBridge.FRAME_TYPE_IDR) {
            codecFlags |= MediaCodec.BUFFER_FLAG_SYNC_FRAME;

            // If we are using fused IDR frames, submit the CSD with each IDR frame
            if (fusedIdrFrame && !csdSubmittedForThisFrame) {
                for (byte[] vpsBuffer : vpsBuffers) {
                    nextInputBuffer.put(vpsBuffer);
                }
                for (byte[] spsBuffer : spsBuffers) {
                    nextInputBuffer.put(spsBuffer);
                }
                for (byte[] ppsBuffer : ppsBuffers) {
                    nextInputBuffer.put(ppsBuffer);
                }
            }
        }

        long timestampUs = enqueueTimeMs * 1000;
        if (timestampUs <= lastTimestampUs) {
            // We can't submit multiple buffers with the same timestamp
            // so bump it up by one before queuing
            timestampUs = lastTimestampUs + 1;
        }
        lastTimestampUs = timestampUs;

        numFramesIn++;

        if (decodeUnitLength > nextInputBuffer.limit() - nextInputBuffer.position()) {
            if (inputBufferSize.grow((long) nextInputBuffer.position() + decodeUnitLength, nextInputBuffer.limit())) {
                LimeLog.warning("Frame of " + decodeUnitLength + " bytes doesn't fit in " + nextInputBuffer.limit() +
                        "; restarting the decoder with " + inputBufferSize.requested());
                // Any recovery already pending does it too, except a flush, which keeps the buffers
                if (!codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_NONE, CR_RECOVERY_TYPE_RESTART)) {
                    codecRecoveryType.compareAndSet(CR_RECOVERY_TYPE_FLUSH, CR_RECOVERY_TYPE_RESTART);
                }
                doCodecRecoveryIfRequired(CR_FLAG_INPUT_THREAD);
                return MoonBridge.DR_NEED_IDR;
            }
            IllegalArgumentException exception = new IllegalArgumentException(
                    "Decode unit length "+decodeUnitLength+" too large for input buffer "+nextInputBuffer.limit());
            if (!reportedCrash) {
                reportedCrash = true;
                crashListener.notifyCrash(exception);
            }
            throw new RendererException(this, exception);
        }

        // Copy data from our buffer list into the input buffer
        nextInputBuffer.put(decodeUnitData, 0, decodeUnitLength);

        if (!queueNextInputBuffer(timestampUs, codecFlags)) {
            return MoonBridge.DR_NEED_IDR;
        }

        return MoonBridge.DR_OK;
    }

    private boolean replaySps() {
        if (!fetchNextInputBuffer()) {
            return false;
        }

        // Write the Annex B header
        nextInputBuffer.put(new byte[]{0x00, 0x00, 0x00, 0x01, 0x67});

        // Switch the H264 profile back to high
        savedSps.profileIdc = 100;

        // Patch the SPS constraint flags
        doProfileSpecificSpsPatching(savedSps);

        // The H264Utils.writeSPS function safely handles
        // Annex B NALUs (including NALUs with escape sequences)
        ByteBuffer escapedNalu = H264Utils.writeSPS(savedSps, 128);
        nextInputBuffer.put(escapedNalu);

        // No need for the SPS anymore
        savedSps = null;

        // Queue the new SPS
        return queueNextInputBuffer(0, MediaCodec.BUFFER_FLAG_CODEC_CONFIG);
    }

    @Override
    public int getCapabilities() {
        int capabilities = 0;

        // Request the optimal number of slices per frame for this decoder
        capabilities |= MoonBridge.CAPABILITY_SLICES_PER_FRAME(optimalSlicesPerFrame);

        // Enable reference frame invalidation on supported hardware
        if (refFrameInvalidationAvc) {
            capabilities |= MoonBridge.CAPABILITY_REFERENCE_FRAME_INVALIDATION_AVC;
        }
        if (refFrameInvalidationHevc) {
            capabilities |= MoonBridge.CAPABILITY_REFERENCE_FRAME_INVALIDATION_HEVC;
        }
        if (refFrameInvalidationAv1) {
            capabilities |= MoonBridge.CAPABILITY_REFERENCE_FRAME_INVALIDATION_AV1;
        }

        // Enable direct submit on supported hardware
        if (directSubmit) {
            capabilities |= MoonBridge.CAPABILITY_DIRECT_SUBMIT;
        }

        return capabilities;
    }

    public int getAverageEndToEndLatency() {
        if (globalVideoStats.totalFramesReceived == 0) {
            return 0;
        }
        return (int)(globalVideoStats.totalTimeMs / globalVideoStats.totalFramesReceived);
    }

    public int getAverageDecoderLatency() {
        if (globalVideoStats.totalFramesReceived == 0) {
            return 0;
        }
        return (int)(globalVideoStats.decoderTimeMs / globalVideoStats.totalFramesReceived);
    }

    public String getActiveDecoderName() {
        return activeDecoderName;
    }

    /** Whether {@link #getSessionArrivalToDisplayMs} includes the wait for the screen. */
    public boolean isSessionTimeToScreen() {
        synchronized (displayStatsLock) {
            return sessArrivalFrames >= 60 && !screenTime.unknown();
        }
    }

    /**
     * Average time from a frame fully arriving to it being on screen or, if {@link #isSessionTimeToScreen}
     * is false, handed to the system. Whole stream; -1 if unknown.
     */
    public float getSessionArrivalToDisplayMs() {
        synchronized (displayStatsLock) {
            return sessArrivalFrames >= 60 ? (sessArrivalSumNs / 1e6f) / sessArrivalFrames : -1f;
        }
    }

    /** Frames per second the system really showed, whole stream; -1 if unknown. */
    public float getSessionDisplayedFps() {
        synchronized (displayStatsLock) {
            long ns = sessLastShownNs - sessFirstShownNs;
            return sessShownFrames >= 60 && ns > 0 ? (sessShownFrames - 1) * 1e9f / ns : -1f;
        }
    }

    /** Frames per second that arrived from the PC, whole stream; -1 if unknown. */
    public float getSessionReceivedFps() {
        int n = sessRxFrames;
        long ns = sessRxLastNs - sessRxFirstNs;
        return n >= 60 && ns > 0 ? (n - 1) * 1e9f / ns : -1f;
    }

    /** Average network round trip to the PC, whole stream; -1 if unknown. */
    public int getSessionRttMs() {
        int n = sessRttSamples;
        return n > 0 ? Math.round((float) sessRttSumMs / n) : -1;
    }

    /** Highest of the once-a-second round trip samples; -1 if unknown. */
    public int getSessionMaxRttMs() {
        return sessRttSamples > 0 ? sessRttMaxMs : -1;
    }

    /** Usual variation of that round trip; -1 if unknown. A few bad seconds don't change it. */
    public float getSessionRttVarMs() {
        synchronized (sessRttVariation) {
            return sessRttVariation.usualMs();
        }
    }

    /** Refresh rate the screen had for most of the stream; -1 if it was too short to measure. */
    public float getSessionScreenHz() {
        return screenHz.usual();
    }

    /** The lowest refresh rate the screen went down to; -1 if unknown. */
    public float getSessionLowestScreenHz() {
        return screenHz.lowest();
    }

    /** 90th percentile of the per-second received fps while video flows; -1 if too few windows. */
    public float getSessionPeakReceivedFps() {
        synchronized (displayStatsLock) {
            return com.limelight.lunimbo.stats.SessionStats.histPercentile(sessRxHist, 0.9f);
        }
    }

    /** 90th percentile of the per-second shown fps, same windows; -1 if too few. */
    public float getSessionPeakDisplayedFps() {
        synchronized (displayStatsLock) {
            return com.limelight.lunimbo.stats.SessionStats.histPercentile(sessShownHist, 0.9f);
        }
    }

    /** What the PC sent, the worst seconds and the pauses between frames, whole stream. */
    public FrameFlow.Summary getSessionFrameFlow() {
        return frameFlow.summary();
    }

    /** Frames handed to the screen of those received, and the worst stretch. Empty if too short. */
    public String getSessionDelivery() {
        String text;
        synchronized (displayStatsLock) {
            text = delivery.text();
        }
        if (text.isEmpty()) {
            return text;
        }
        EvenSteps steps = evenSteps;
        if (steps != null) {
            EvenSteps.Counters c = steps.total();
            text += String.format(java.util.Locale.US,
                    "; two frames per refresh, even motion %s: %.1f%% uneven, %d held",
                    steps.holds() ? "on" : "off", c.unevenPercent(), c.held);
        }
        OneFramePerRefresh policy = onePerRefresh;
        if (policy != null) {
            OneFramePerRefresh.Counters c = policy.total();
            text += String.format(java.util.Locale.US,
                    "; one frame per refresh on: %.1f%% moved, +%.1f ms on average, %d replaced, %d given up",
                    c.movedPercent(), c.addedMs(), c.replaced, c.catchups);
        }
        return text;
    }

    /** The experimental "even motion" was working in this stream. */
    public boolean usedEvenMotion() {
        EvenSteps steps = evenSteps;
        return steps != null && steps.holds();
    }

    /** The experimental "one frame per refresh" was working in this stream. */
    public boolean usedOneFramePerRefresh() {
        return onePerRefresh != null;
    }

    /** This device can't keep up with the video and the network is fine. */
    public boolean isFallingBehind() {
        return fallingBehind;
    }

    public float getFramesLostPercent() {
        if (globalVideoStats.totalFrames == 0) {
            return 0;
        }
        return (float) globalVideoStats.framesLost / globalVideoStats.totalFrames * 100;
    }

    public Boolean performanceWasTracked() {
        return minDecodeTime < Float.MAX_VALUE;
    }

    @SuppressLint("DefaultLocale")
    public String getMinDecoderLatency() {
        return String.format("%1$.2f", minDecodeTime);
    }

    public String getMinDecoderLatencyFullLog() {
        return minDecodeTimeFullLog;
    }

    static class DecoderHungException extends RuntimeException {
        private int hangTimeMs;

        DecoderHungException(int hangTimeMs) {
            this.hangTimeMs = hangTimeMs;
        }

        public String toString() {
            String str = "";

            str += "Hang time: "+hangTimeMs+" ms"+ RendererException.DELIMITER;
            str += super.toString();

            return str;
        }
    }

    static class RendererException extends RuntimeException {
        private static final long serialVersionUID = 8985937536997012406L;
        protected static final String DELIMITER = BuildConfig.DEBUG ? "\n" : " | ";

        private String text;

        RendererException(MediaCodecDecoderRenderer renderer, Exception e) {
            this.text = generateText(renderer, e);
        }

        public String toString() {
            return text;
        }

        private String generateText(MediaCodecDecoderRenderer renderer, Exception originalException) {
            String str;

            if (renderer.numVpsIn == 0 && renderer.numSpsIn == 0 && renderer.numPpsIn == 0) {
                str = "PreSPSError";
            }
            else if (renderer.numSpsIn > 0 && renderer.numPpsIn == 0) {
                str = "PrePPSError";
            }
            else if (renderer.numPpsIn > 0 && renderer.numFramesIn == 0) {
                str = "PreIFrameError";
            }
            else if (renderer.numFramesIn > 0 && renderer.outputFormat == null) {
                str = "PreOutputConfigError";
            }
            else if (renderer.outputFormat != null && renderer.numFramesOut == 0) {
                str = "PreOutputError";
            }
            else if (renderer.numFramesOut <= renderer.refreshRate * 30) {
                str = "EarlyOutputError";
            }
            else {
                str = "ErrorWhileStreaming";
            }

            str += "Format: "+String.format("%x", renderer.videoFormat)+DELIMITER;
            str += "AVC Decoder: "+((renderer.avcDecoder != null) ? renderer.avcDecoder.getName():"(none)")+DELIMITER;
            str += "HEVC Decoder: "+((renderer.hevcDecoder != null) ? renderer.hevcDecoder.getName():"(none)")+DELIMITER;
            str += "AV1 Decoder: "+((renderer.av1Decoder != null) ? renderer.av1Decoder.getName():"(none)")+DELIMITER;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && renderer.avcDecoder != null) {
                Range<Integer> avcWidthRange = renderer.avcDecoder.getCapabilitiesForType("video/avc").getVideoCapabilities().getSupportedWidths();
                str += "AVC supported width range: "+avcWidthRange+DELIMITER;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    try {
                        Range<Double> avcFpsRange = renderer.avcDecoder.getCapabilitiesForType("video/avc").getVideoCapabilities().getAchievableFrameRatesFor(renderer.initialWidth, renderer.initialHeight);
                        str += "AVC achievable FPS range: "+avcFpsRange+DELIMITER;
                    } catch (IllegalArgumentException e) {
                        str += "AVC achievable FPS range: UNSUPPORTED!"+DELIMITER;
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && renderer.hevcDecoder != null) {
                Range<Integer> hevcWidthRange = renderer.hevcDecoder.getCapabilitiesForType("video/hevc").getVideoCapabilities().getSupportedWidths();
                str += "HEVC supported width range: "+hevcWidthRange+DELIMITER;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    try {
                        Range<Double> hevcFpsRange = renderer.hevcDecoder.getCapabilitiesForType("video/hevc").getVideoCapabilities().getAchievableFrameRatesFor(renderer.initialWidth, renderer.initialHeight);
                        str += "HEVC achievable FPS range: " + hevcFpsRange + DELIMITER;
                    } catch (IllegalArgumentException e) {
                        str += "HEVC achievable FPS range: UNSUPPORTED!"+DELIMITER;
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP && renderer.av1Decoder != null) {
                Range<Integer> av1WidthRange = renderer.av1Decoder.getCapabilitiesForType("video/av01").getVideoCapabilities().getSupportedWidths();
                str += "AV1 supported width range: "+av1WidthRange+DELIMITER;
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    try {
                        Range<Double> av1FpsRange = renderer.av1Decoder.getCapabilitiesForType("video/av01").getVideoCapabilities().getAchievableFrameRatesFor(renderer.initialWidth, renderer.initialHeight);
                        str += "AV1 achievable FPS range: " + av1FpsRange + DELIMITER;
                    } catch (IllegalArgumentException e) {
                        str += "AV1 achievable FPS range: UNSUPPORTED!"+DELIMITER;
                    }
                }
            }
            str += "Configured format: "+renderer.configuredFormat+DELIMITER;
            str += "Input format: "+renderer.inputFormat+DELIMITER;
            str += "Output format: "+renderer.outputFormat+DELIMITER;
            str += "Adaptive playback: "+renderer.adaptivePlayback+DELIMITER;
            str += "GL Renderer: "+renderer.glRenderer+DELIMITER;
            //str += "Build fingerprint: "+Build.FINGERPRINT+DELIMITER;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                str += "SOC: "+Build.SOC_MANUFACTURER+" - "+Build.SOC_MODEL+DELIMITER;
                str += "Performance class: "+Build.VERSION.MEDIA_PERFORMANCE_CLASS+DELIMITER;
                /*str += "Vendor params: ";
                List<String> params = renderer.videoDecoder.getSupportedVendorParameters();
                if (params.isEmpty()) {
                    str += "NONE";
                }
                else {
                    for (String param : params) {
                        str += param + " ";
                    }
                }
                str += DELIMITER;*/
            }
            str += "Consecutive crashes: "+renderer.consecutiveCrashCount+DELIMITER;
            str += "RFI active: "+renderer.refFrameInvalidationActive+DELIMITER;
            str += "Using modern SPS patching: "+(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)+DELIMITER;
            str += "Fused IDR frames: "+renderer.fusedIdrFrame+DELIMITER;
            str += "Video dimensions: "+renderer.initialWidth+"x"+renderer.initialHeight+DELIMITER;
            str += "FPS target: "+renderer.refreshRate+DELIMITER;
            str += "Bitrate: "+renderer.prefs.bitrate+" Kbps"+DELIMITER;
            str += "CSD stats: "+renderer.numVpsIn+", "+renderer.numSpsIn+", "+renderer.numPpsIn+DELIMITER;
            str += "Frames in-out: "+renderer.numFramesIn+", "+renderer.numFramesOut+DELIMITER;
            str += "Total frames received: "+renderer.globalVideoStats.totalFramesReceived+DELIMITER;
            str += "Total frames rendered: "+renderer.globalVideoStats.totalFramesRendered+DELIMITER;
            str += "Frame losses: "+renderer.globalVideoStats.framesLost+" in "+renderer.globalVideoStats.frameLossEvents+" loss events"+DELIMITER;
            str += "Average end-to-end client latency: "+renderer.getAverageEndToEndLatency()+"ms"+DELIMITER;
            str += "Average hardware decoder latency: "+renderer.getAverageDecoderLatency()+"ms"+DELIMITER;
            str += "Frame pacing mode: "+renderer.prefs.framePacing+DELIMITER;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                if (originalException instanceof CodecException) {
                    CodecException ce = (CodecException) originalException;

                    str += "Diagnostic Info: "+ce.getDiagnosticInfo()+DELIMITER;
                    str += "Recoverable: "+ce.isRecoverable()+DELIMITER;
                    str += "Transient: "+ce.isTransient()+DELIMITER;

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        str += "Codec Error Code: "+ce.getErrorCode()+DELIMITER;
                    }
                }
            }

            str += originalException.toString();

            return str;
        }
    }


    private boolean isMTKDecoderName(String name) {
        if (name == null) return false;
        String n = name.toLowerCase();
        return n.startsWith("c2.mtk") || n.startsWith("omx.mtk");
    }


    // === Wrappers to unify sync/async ===
    private int nextInputIndex(int timeoutUs) {if (!useAsyncCodec) { return videoDecoder.dequeueInputBuffer(timeoutUs); }

        if (!useAsyncCodec) {
            return videoDecoder.dequeueInputBuffer(timeoutUs);
        }
        try {
            Integer idx = asyncInputQueue.poll(timeoutUs, java.util.concurrent.TimeUnit.MICROSECONDS);
            return (idx != null) ? idx : -1;
        } catch (InterruptedException e) {
            try { LimeLog.warning("[Video] asyncInputQueue.poll interrupted"); } catch (Throwable ignored) {}
            Thread.currentThread().interrupt();
            return -1;
        } catch (Throwable t) {
            return -1;
        }
    }
    private int nextOutputIndex(android.media.MediaCodec.BufferInfo outInfo, int timeoutUs) {
        int idx = nextOutputIndexRaw(outInfo, timeoutUs);
        if (idx >= 0) {
            outputStall.onOutput(System.nanoTime());
        }
        return idx;
    }

    private int nextOutputIndexRaw(android.media.MediaCodec.BufferInfo outInfo, int timeoutUs) {if (!useAsyncCodec) { return videoDecoder.dequeueOutputBuffer(outInfo, timeoutUs); }

        if (!useAsyncCodec) {
            return videoDecoder.dequeueOutputBuffer(outInfo, timeoutUs);
        }
        try {
            Integer idx = asyncOutputQueue.poll(timeoutUs, java.util.concurrent.TimeUnit.MICROSECONDS);
            if (idx == null) return -1;
            if (outInfo != null && idx >= 0 && idx < BUFFER_INFO_SLOTS) { BufferInfoLite __bi = outInfoByIndex[idx]; if (__bi != null) { outInfo.set(__bi.offset, __bi.size, __bi.ptsUs, __bi.flags); } }
            return idx;
        } catch (InterruptedException e) {
            try { LimeLog.warning("[Video] asyncOutputQueue.poll interrupted"); } catch (Throwable ignored) {}
            Thread.currentThread().interrupt();
            return -1;
        } catch (Throwable t) {
            return -1;
        }
    }

}