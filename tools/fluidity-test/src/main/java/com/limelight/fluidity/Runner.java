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

import java.util.ArrayDeque;
import java.util.concurrent.locks.LockSupport;

/**
 * Draws a moving bar at the rate of a stream and hands over each frame as the app does in one of its
 * modes, on the thread that calls it. The modes follow MediaCodecDecoderRenderer.
 */
final class Runner {
    enum Mode {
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
    private static final long SPIN_NS = 300_000;
    /** Any number: the "decoding" of every frame takes the same. */
    private static final long DECODE_NS = 6_000_000;

    private final Surface surface;
    private final long periodNs, appOffsetNs;
    private final double hz;
    private final int width, height;
    private volatile boolean stop;

    private EGLDisplay display;
    private EGLContext context;
    private EGLSurface eglSurface;
    int support;

    // Balanced: the last refresh Choreographer announced
    private final Object vsyncLock = new Object();
    private long vsyncNs;

    Runner(Surface surface, int width, int height, double hz, long appOffsetNs) {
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

    /** swapInterval: 0, OpenGL never waits for the screen; 1, it may. Null if it was stopped. */
    FrameLog.Result run(Mode mode, int swapInterval) throws InterruptedException {
        check(EGL14.eglSwapInterval(display, swapInterval), "eglSwapInterval");
        final int measured = (int) (MEASURE_S * hz), warmUp = (int) (WARM_UP_S * hz);
        final long[] ready = Arrivals.offsets(warmUp + measured, measured, periodNs, 1);
        final FrameLog log = new FrameLog(ready.length, warmUp, periodNs);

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
            public void onVsync(long frameTimeNs) {}
        });
        final Choreographer.FrameCallback everyRefresh = new Choreographer.FrameCallback() {
            @Override
            public void doFrame(long frameTimeNs) {
                synchronized (active) {
                    if (!active[0]) {
                        return;
                    }
                }
                synchronized (vsyncLock) {
                    vsyncNs = frameTimeNs;
                    vsyncLock.notify();
                }
                Choreographer.getInstance().postFrameCallback(this);
            }
        };
        handler.post(() -> {
            if (mode == Mode.BALANCED) {
                Choreographer.getInstance().postFrameCallback(everyRefresh);
            } else if (mode == Mode.ONE_PER_REFRESH && Build.VERSION.SDK_INT >= 33) {
                clock.start(handler, false, hz);
            }
        });
        try {
            Thread.sleep(300);
            final long start = System.nanoTime();
            for (int n = 0; n < ready.length; n++) {
                ready[n] += start;
            }
            if (mode == Mode.BALANCED) {
                balanced(ready, log);
            } else {
                asSoonAsReady(ready, log, mode == Mode.ONE_PER_REFRESH ? new OneFramePerRefresh((float) hz) : null, clock);
            }
            // The last ones are still on their way. Without new frames nothing gets forgotten
            for (int i = 0; i < 20 && !stop; i++) {
                Thread.sleep(5);
                log.poll(FrameTimestamps::presentTime);
            }
        } finally {
            synchronized (active) {
                active[0] = false;
            }
            thread.quitSafely();
            thread.join();
        }
        return stop ? null : log.result(mode.label);
    }

    private void asSoonAsReady(long[] ready, FrameLog log, OneFramePerRefresh policy, VsyncClock clock) {
        for (int n = 0; n < ready.length && !stop; n++) {
            // Drawn beforehand: a decoded frame is finished when it is handed over
            draw(n);
            GLES20.glFinish();
            log.poll(FrameTimestamps::presentTime);
            waitUntil(ready[n]);
            long now = System.nanoTime();
            if (now - ready[n] > LATE_NS) {
                log.late(n);
            }
            long asked = now;
            VsyncClock.Refresh next = policy == null ? null : clock.fresh(now);
            if (next != null) {
                policy.decoded(DECODE_NS, next.periodNs);
                long target = policy.pick(now, next.presentNs, next.deadlineNs, next.periodNs);
                asked = target == OneFramePerRefresh.NOW ? now : target - next.periodNs / 4;
            }
            send(n, ready[n], asked, log);
            log.poll(FrameTimestamps::presentTime);
        }
    }

    /** One frame from a short queue at each refresh, as renderQueuedFrame(). */
    private void balanced(long[] ready, FrameLog log) throws InterruptedException {
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        int arrived = 0;
        long seen = 0, last = 0;
        while (!stop && (arrived < ready.length || !queue.isEmpty())) {
            long vsync;
            synchronized (vsyncLock) {
                if (vsyncNs == seen) {
                    vsyncLock.wait(100);
                }
                vsync = vsyncNs;
            }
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
            if (frameTime - last >= 0.8 * periodNs && !queue.isEmpty()) {
                int n = queue.poll();
                draw(n);
                if (now - vsync > periodNs / 2) {
                    log.late(n);
                }
                send(n, ready[n], frameTime, log);
                last = frameTime;
            }
            log.poll(FrameTimestamps::presentTime);
        }
    }

    private void send(int n, long readyNs, long askedNs, FrameLog log) {
        EGLExt.eglPresentationTimeANDROID(display, eglSurface, askedNs);
        long id = FrameTimestamps.nextFrameId();
        check(EGL14.eglSwapBuffers(display, eglSurface), "eglSwapBuffers");
        log.sent(n, id, readyNs, askedNs);
    }

    private static void waitUntil(long atNs) {
        for (long left; (left = atNs - System.nanoTime()) > 0; ) {
            if (left > SPIN_NS) {
                LockSupport.parkNanos(left - SPIN_NS);
            }
        }
    }

    /** A bar that crosses the screen in two seconds, the same step every frame. */
    private void draw(int n) {
        GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
        GLES20.glClearColor(0.08f, 0.09f, 0.12f, 1);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
        GLES20.glEnable(GLES20.GL_SCISSOR_TEST);
        int bar = width / 20;
        int cycle = (int) Math.round(2 * hz);
        GLES20.glScissor((int) ((long) (width - bar) * (n % cycle) / cycle), height / 4, bar, height / 2);
        GLES20.glClearColor(0.85f, 0.87f, 0.9f, 1);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT);
    }
}
