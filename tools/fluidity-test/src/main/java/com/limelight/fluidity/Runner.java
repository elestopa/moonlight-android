package com.limelight.fluidity;

import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Choreographer;
import android.view.Surface;

import com.limelight.lunimbo.video.OneFramePerRefresh;
import com.limelight.lunimbo.video.VsyncClock;
import com.limelight.lunimbo.video.VsyncPresentPolicy;

import java.util.ArrayDeque;
import java.util.Locale;
import java.util.concurrent.locks.LockSupport;

/**
 * Draws a moving bar at the rate of a stream and hands over each frame as the app does in one of its
 * modes, on the thread that calls it. The modes follow MediaCodecDecoderRenderer.
 */
final class Runner {
    enum Mode {
        /** One frame for each refresh, with time to spare: how even this device and this test can be. */
        REFERENCE("Referencia"),
        LATENCY("Menor latencia"), ONE_PER_REFRESH("Un fotograma por refresco"), BALANCED("Equilibrado");

        final String label;

        Mode(String label) {
            this.label = label;
        }
    }

    private static final double WARM_UP_S = 1.5, MEASURE_S = 8;
    /** MediaCodecDecoderRenderer.OUTPUT_BUFFER_QUEUE_LIMIT */
    private static final int QUEUE = 3;
    /** A frame this late was not handed over when it should. */
    private static final long LATE_NS = 1_000_000;
    /** This far behind, the app would have thrown the frame away. Otherwise the delay only grows. */
    private static final long BEHIND_NS = 50_000_000;
    private static final long SPIN_NS = 1_000_000;
    /** Several on their way to the screen, one being drawn and some to spare, as with a decoder. */
    private static final int BUFFERS = 8;
    private final Surface surface;
    private final long periodNs, appOffsetNs;
    private final double hz, fps;
    private final boolean tv, realtek;
    private final int width, height;
    private final long[] decoderNs;
    private volatile boolean stop;

    private EGLDisplay display;
    private EGLContext context;
    private EGLSurface eglSurface;
    int support, buffersError;

    /** Where the time goes: drawing (and waiting for a free buffer), waking up and handing over. */
    private final Cost drawing = new Cost(), waking = new Cost(), sending = new Cost(), error = new Cost();

    private static final class Cost {
        private long sum, max;
        private int count;

        void add(long ns) {
            sum += ns;
            max = Math.max(max, ns);
            count++;
        }

        String take() {
            String s = String.format(Locale.US, "%.1f/%.1f", count > 0 ? sum / 1e6 / count : 0, max / 1e6);
            sum = max = count = 0;
            return s;
        }
    }

    // Balanced: the last refresh Choreographer announced
    private final Object vsyncLock = new Object();
    private long vsyncNs;

    /** What eglSwapBuffers() usually takes. A decoder hands over a finished frame in much less. */
    private double sendNs = 2_000_000;

    Runner(Surface surface, int width, int height, double hz, double fps, long appOffsetNs, long[] decoderNs,
           boolean tv, boolean realtek) {
        this.fps = fps;
        this.tv = tv;
        this.realtek = realtek;
        this.decoderNs = decoderNs;
        this.surface = surface;
        this.width = width;
        this.height = height;
        this.hz = hz;
        this.appOffsetNs = appOffsetNs;
        periodNs = Math.round(1e9 / hz);
    }

    void stop() {
        stop = true;
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new IllegalStateException(what + ": 0x" + Integer.toHexString(EGL14.eglGetError()));
        }
    }

    void open() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
        int[] version = new int[2];
        check(EGL14.eglInitialize(display, version, 0, version, 1), "eglInitialize");
        EGLConfig[] configs = new EGLConfig[1];
        int[] found = new int[1];
        check(EGL14.eglChooseConfig(display, new int[]{EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_NONE},
                0, configs, 0, 1, found, 0) && found[0] > 0, "eglChooseConfig");
        context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT,
                new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
        check(context != EGL14.EGL_NO_CONTEXT, "eglCreateContext");
        eglSurface = EGL14.eglCreateWindowSurface(display, configs[0], surface, new int[]{EGL14.EGL_NONE}, 0);
        check(eglSurface != EGL14.EGL_NO_SURFACE, "eglCreateWindowSurface");
        buffersError = FrameTimestamps.setBuffers(surface, BUFFERS);
        check(EGL14.eglMakeCurrent(display, eglSurface, eglSurface, context), "eglMakeCurrent");
        support = FrameTimestamps.enable();
    }

    void close() {
        if (display == null) {
            return;
        }
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
        if (eglSurface != null) {
            EGL14.eglDestroySurface(display, eglSurface);
        }
        if (context != null) {
            EGL14.eglDestroyContext(display, context);
        }
        EGL14.eglTerminate(display);
        display = null;
    }

    /** swapInterval: 1, every frame goes to the system, as from a decoder; 0, a new one may replace the last before. Null if it was stopped. */
    FrameLog.Result run(Mode mode, int swapInterval) throws InterruptedException {
        check(EGL14.eglSwapInterval(display, swapInterval), "eglSwapInterval");
        // The reference has a frame for each refresh, whatever the stream
        final double rate = mode == Mode.REFERENCE ? hz : fps;
        final int measured = (int) (MEASURE_S * rate), warmUp = (int) (WARM_UP_S * rate);
        final long[] ready = Arrivals.offsets(warmUp + measured, measured, rate, periodNs, decoderNs, 1);
        final FrameLog log = new FrameLog(ready.length, warmUp, rate, periodNs);

        final boolean targeted = mode == Mode.BALANCED && targetsRefreshes();
        final HandlerThread thread = new HandlerThread("Vsync", android.os.Process.THREAD_PRIORITY_DISPLAY);
        thread.start();
        final Handler handler = new Handler(thread.getLooper());
        final boolean[] active = {true};
        final VsyncClock clock = new VsyncClock(new VsyncClock.Listener() {
            @Override
            public boolean active() {
                synchronized (active) {
                    return active[0];
                }
            }

            @Override
            public long fallbackPeriodNs() {
                return periodNs;
            }

            @Override
            public void onVsync(long frameTimeNs) {
                announce(frameTimeNs);
            }
        });
        final Choreographer.FrameCallback everyRefresh = new Choreographer.FrameCallback() {
            @Override
            public void doFrame(long frameTimeNs) {
                synchronized (active) {
                    if (!active[0]) {
                        return;
                    }
                }
                announce(frameTimeNs);
                Choreographer.getInstance().postFrameCallback(this);
            }
        };
        handler.post(() -> {
            if (Build.VERSION.SDK_INT >= 33 && (mode == Mode.ONE_PER_REFRESH || mode == Mode.REFERENCE || targeted)) {
                // The app also measures the screen again on TVs, with pauses that the reference can't have
                clock.start(handler, tv && mode != Mode.REFERENCE, hz);
            } else if (mode == Mode.BALANCED || mode == Mode.REFERENCE) {
                Choreographer.getInstance().postFrameCallback(everyRefresh);
            }
        });
        try {
            Thread.sleep(300);
            final long start = System.nanoTime();
            for (int n = 0; n < ready.length; n++) {
                ready[n] += start;
            }
            if (mode == Mode.REFERENCE) {
                reference(ready.length, log, clock);
            } else if (mode == Mode.BALANCED && !targeted) {
                balanced(ready, log);
            } else {
                asSoonAsReady(ready, log, mode == Mode.ONE_PER_REFRESH ? new OneFramePerRefresh((float) fps) : null,
                        targeted ? new VsyncPresentPolicy(false) : null, clock);
            }
            // The last ones are still on their way. Without new frames nothing gets forgotten
            for (int i = 0; i < 20 && !stop; i++) {
                Thread.sleep(5);
                log.poll(this::time);
            }
        } finally {
            synchronized (active) {
                active[0] = false;
            }
            thread.quitSafely();
            thread.join();
        }
        if (stop) {
            return null;
        }
        FrameLog.Result result = log.result(mode.label);
        result.timings = "\n   media/máx ms: dibujar " + drawing.take() + ", despertar " + waking.take()
                + ", entregar " + sending.take() + ", desvío " + error.take();
        return result;
    }

    /** Balanced in the app, in automatic: MediaCodecDecoderRenderer.shouldUseVsyncTargetedPresent() */
    private boolean targetsRefreshes() {
        return Build.VERSION.SDK_INT >= 33 && realtek;
    }

    boolean allows(Mode mode) {
        return mode != Mode.ONE_PER_REFRESH || (Build.VERSION.SDK_INT >= 33 && fps <= hz * 1.05);
    }

    private long time(long frameId) {
        return FrameTimestamps.time(frameId, (support & FrameTimestamps.PRESENT) == 0);
    }

    private void announce(long frameTimeNs) {
        synchronized (vsyncLock) {
            vsyncNs = frameTimeNs;
            vsyncLock.notify();
        }
    }

    /** The next refresh after the one seen, or the same if none came. */
    private long nextVsync(long seen) throws InterruptedException {
        synchronized (vsyncLock) {
            if (vsyncNs == seen) {
                vsyncLock.wait(100);
            }
            return vsyncNs;
        }
    }

    private void reference(int count, FrameLog log, VsyncClock clock) throws InterruptedException {
        long seen = 0, last = 0;
        int n = 0;
        draw(0);
        while (!stop && n < count) {
            long vsync = nextVsync(seen);
            if (vsync == seen) {
                continue;
            }
            seen = vsync;
            VsyncClock.Refresh next = clock.fresh(System.nanoTime());
            // One refresh later than needed. Before Android 13, the soonest one
            long target = next != null ? next.presentNs + periodNs : vsync - appOffsetNs;
            if (last == 0 || target - last > 4 * periodNs) {
                last = target - periodNs;
            }
            // Never two for the same refresh, and if Android skipped a call, the one that is missing
            while (n < count && target - last > periodNs / 2) {
                last = Math.abs(target - last - periodNs) < periodNs / 2 ? target : last + periodNs;
                send(n, vsync, next != null ? last - periodNs / 4 : last, log);
                draw(++n);
            }
            log.poll(this::time);
        }
    }

    private void asSoonAsReady(long[] ready, FrameLog log, OneFramePerRefresh policy,
                               VsyncPresentPolicy balanced, VsyncClock clock) {
        for (int n = 0; n < ready.length && !stop; n++) {
            // Drawn beforehand: a decoded frame is finished when it is handed over
            // Not waited for: glFinish() also waits for the screen to let go of the buffer, and with it a
            // Poco X6 Pro needed almost 10 ms a frame
            draw(n);
            log.poll(this::time);
            long before = System.nanoTime();
            if (before - ready[n] > BEHIND_NS) {
                log.late(n);
                log.skipped(n);
                continue;
            }
            // Started early, so that the system has the frame at the time it would come out of the decoder
            final long lead = Math.round(sendNs);
            waitUntil(ready[n] - lead);
            if (before < ready[n] - lead) {
                waking.add(System.nanoTime() - ready[n] + lead);
            }
            long now = System.nanoTime() + lead;
            long asked = now;
            VsyncClock.Refresh next = policy == null && balanced == null ? null : clock.fresh(now);
            if (next != null && balanced != null) {
                asked = balanced.pick(n, now, next.presentNs, next.deadlineNs, next.periodNs) - next.periodNs / 4;
            } else if (next != null) {
                policy.decoded(decoderNs[n % decoderNs.length], next.periodNs);
                long target = policy.pick(now, next.presentNs, next.deadlineNs, next.periodNs);
                asked = target == OneFramePerRefresh.NOW ? now : target - next.periodNs / 4;
            }
            send(n, ready[n], asked, log);
            long off = System.nanoTime() - ready[n];
            error.add(Math.abs(off));
            if (off > LATE_NS) {
                log.late(n);
            }
            log.poll(this::time);
        }
    }

    /** One frame from a short queue at each refresh, as renderQueuedFrame(). */
    private void balanced(long[] ready, FrameLog log) throws InterruptedException {
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int arrived = 0;
        long seen = 0, last = 0;
        draw(0);
        while (!stop && (arrived < ready.length || !queue.isEmpty())) {
            long vsync = nextVsync(seen);
            if (vsync == seen) {
                continue;
            }
            seen = vsync;
            long now = System.nanoTime();
            while (arrived < ready.length && ready[arrived] <= now) {
                if (queue.size() == QUEUE) {
                    log.skipped(queue.poll());
                }
                queue.add(arrived++);
            }
            long frameTime = vsync - appOffsetNs;
            if (frameTime - last >= 0.8e9 / fps && !queue.isEmpty()) {
                int n = queue.poll();
                waking.add(now - vsync);
                if (now - vsync > periodNs / 2) {
                    log.late(n);
                }
                send(n, ready[n], frameTime, log);
                last = frameTime;
                // Beforehand too. If the queue overflows, the bar is one step behind: only a picture
                draw(n + 1);
            }
            log.poll(this::time);
        }
    }

    private void send(int n, long readyNs, long askedNs, FrameLog log) {
        EGLExt.eglPresentationTimeANDROID(display, eglSurface, askedNs);
        long id = FrameTimestamps.nextFrameId();
        long before = System.nanoTime();
        check(EGL14.eglSwapBuffers(display, eglSurface), "eglSwapBuffers");
        long took = System.nanoTime() - before;
        sending.add(took);
        sendNs += (Math.min(took, 5_000_000) - sendNs) / 16;
        log.sent(n, id, readyNs, askedNs);
    }

    private static void waitUntil(long atNs) {
        for (long left; (left = atNs - System.nanoTime()) > 0; ) {
            if (left > SPIN_NS) {
                LockSupport.parkNanos(left - SPIN_NS);
            }
        }
    }

    /** A bar that crosses the screen in about two seconds, always the same whole number of pixels. */
    private void draw(int n) {
        long before = System.nanoTime();
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
        GLES20.glClearColor(0.08f, 0.09f, 0.12f, 1);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glEnable(GLES20.GL_SCISSOR_TEST);
        int bar = width / 20;
        int step = Math.max(1, (int) Math.round(width / (2 * fps)));
        GLES20.glScissor((int) ((long) n * step % (width + bar)) - bar, height / 4, bar, height / 2);
        GLES20.glClearColor(0.85f, 0.87f, 0.9f, 1);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        // Starts it without waiting: it has until the frame is handed over
        GLES20.glFlush();
        drawing.add(System.nanoTime() - before);
    }
}
