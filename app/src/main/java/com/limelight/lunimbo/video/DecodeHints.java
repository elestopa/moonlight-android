package com.limelight.lunimbo.video;

import android.content.Context;
import android.os.Build;
import android.os.PerformanceHintManager;
import android.os.Process;

import com.limelight.LimeLog;

/**
 * Tells Android how long each frame really takes to decode (ADPF, Android 12+), against a target of
 * one stream frame period. The scheduler then raises the CPU clocks when the decoder falls behind,
 * instead of letting them idle down. It covers the renderer thread and, on Android 14+, also the
 * native thread that submits the video.
 */
public final class DecodeHints {
    private static final long MAX_WORK_NS = 1_000_000_000L;

    private volatile PerformanceHintManager.Session session;
    private volatile int rendererTid = -1;
    private volatile boolean submitThreadAdded;

    /** On the renderer thread, which has to call {@link #close} at the end. */
    public void open(Context context, int fps) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || context == null) {
            return;
        }
        try {
            PerformanceHintManager phm = context.getSystemService(PerformanceHintManager.class);
            if (phm == null) {
                return;
            }
            long rateNs = 0L;
            try { rateNs = phm.getPreferredUpdateRateNanos(); } catch (Throwable ignored) {}
            if (rateNs <= 0L) {
                LimeLog.info("PHM: performance hints not supported on this device");
                return;
            }
            long targetNs = 1_000_000_000L / (fps > 0 ? fps : 60);
            int tid = Process.myTid();
            PerformanceHintManager.Session s = phm.createHintSession(new int[]{tid}, targetNs);
            if (s == null) {
                return;
            }
            try { s.updateTargetWorkDuration(targetNs); } catch (Throwable ignored) {}
            rendererTid = tid;
            submitThreadAdded = false;
            session = s;
            LimeLog.info("PHM: session active (tid=" + tid + ", targetNs=" + targetNs + ", rateNs=" + rateNs + ")");
        } catch (Throwable ignored) {}
    }

    /** On the thread that submits the video, with every frame: it only does something the first time. */
    public void addSubmitThread() {
        if (submitThreadAdded || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return;
        }
        PerformanceHintManager.Session s = session;
        int renderer = rendererTid;
        if (s == null || renderer <= 0) {
            return;
        }
        submitThreadAdded = true;
        int submit = Process.myTid();
        if (submit == renderer) {
            return;
        }
        try {
            s.setThreads(new int[]{renderer, submit});
            LimeLog.info("PHM: added submit thread tid=" + submit);
        } catch (Throwable t) {
            LimeLog.info("PHM: setThreads failed: " + t);
        }
    }

    /** What a frame took to decode. */
    public void report(long workNs) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return;
        }
        PerformanceHintManager.Session s = session;
        if (s != null && workNs > 0 && workNs < MAX_WORK_NS) {
            try { s.reportActualWorkDuration(workNs); } catch (Throwable ignored) {}
        }
    }

    /** On the renderer thread. */
    public void close() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            return;
        }
        PerformanceHintManager.Session s = session;
        session = null;
        try {
            if (s != null) {
                s.close();
            }
        } catch (Throwable ignored) {}
    }
}
