package com.limelight.lunimbo.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.net.TrafficStats;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.os.SystemClock;

import com.limelight.R;
import com.limelight.binding.video.PerfOverlayListener;
import com.limelight.lunimbo.video.NetRate;
import com.limelight.lunimbo.video.ScreenHz;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.utils.TrafficStatsHelper;

/**
 * Turns the numbers of the stream into the text of the on-screen stats, once a second. The video
 * thread only copies the numbers: the text and the traffic counters are done on a low-priority
 * thread of its own, so they never compete with decoding.
 */
public final class PerfOverlayStats {
    /** The last two seconds of the stream. */
    public static final class Numbers {
        public String decoder;
        public int width, height;
        /** All the frames the PC sent, the ones that arrived and the ones handed to the screen, per second. */
        public float totalFps, receivedFps, renderedFps;
        public float lostPercent;
        /** What looks lost is because this device can't keep up. */
        public boolean fallingBehind;
        public float decodeMs;
        public int rttMs, rttVariationMs;
        /** Time in the PC, in tenths of a ms. Without samples it is left out. */
        public int hostMin, hostMax, hostTotal, hostSamples;
        /** Shown according to Android; -1 if unknown. */
        public float displayedFps = -1f, arrivalToDisplayMs = -1f;
        /** Android doesn't say how long the frames wait for the screen. */
        public boolean screenTimeUnknown;
        /** -1 if unknown. */
        public float screenHz = -1f;
    }

    private final Context context;
    private final PreferenceConfiguration prefs;
    private final PerfOverlayListener listener;
    private final NetRate netRate = new NetRate();

    private HandlerThread thread;
    private Handler handler;
    private volatile boolean stopped;

    private volatile float bestDecodeMs = Float.MAX_VALUE;
    private volatile String bestText = "";

    public PerfOverlayStats(Context context, PreferenceConfiguration prefs, PerfOverlayListener listener) {
        this.context = context;
        this.prefs = prefs;
        this.listener = listener;
    }

    /** About once a second. The numbers can't change afterwards. */
    public synchronized void post(Numbers n) {
        if (stopped) {
            return;
        }
        if (handler == null) {
            thread = new HandlerThread("PerfOverlay", Process.THREAD_PRIORITY_BACKGROUND);
            thread.start();
            handler = new Handler(thread.getLooper());
        }
        handler.post(() -> publish(n));
    }

    /** The stream is ending: no more text. */
    public synchronized void stop() {
        stopped = true;
        if (thread != null) {
            thread.quitSafely();
            thread = null;
            handler = null;
        }
    }

    private void publish(Numbers n) {
        if (stopped) {
            return;
        }
        String text = prefs.enablePerfOverlayLite ? lite(n, bytesPerSec()) : full(n, bytesPerSec());
        if (prefs.enablePerfOverlay) {
            listener.onPerfUpdate(text);
        }
        // Best latency is only met at requested highest fps, rest can be ignored
        if (bestDecodeMs > n.decodeMs && (int) n.totalFps == (int) prefs.fps) {
            bestText = text;
            bestDecodeMs = n.decodeMs;
        }
    }

    /** -1 if unknown. */
    private float bytesPerSec() {
        int uid = Process.myUid();
        long rx = TrafficStatsHelper.getPackageRxBytes(uid);
        if (rx == TrafficStats.UNSUPPORTED) {
            return -1f;
        }
        return netRate.update(rx + TrafficStatsHelper.getPackageTxBytes(uid), SystemClock.uptimeMillis());
    }

    /** One short line: "Red 12 ms · Decod. 3.4 ms · Pérdida 0.0% · 60 FPS · 25.3 Mb/s" */
    String lite(Numbers n, float bytesPerSec) {
        String text = context.getString(R.string.perf_overlay_lite_line,
                n.rttMs, n.decodeMs, n.lostPercent, n.totalFps);
        if (bytesPerSec >= 0) {
            text += " \u00b7 " + context.getString(R.string.perf_overlay_lite_mbps, bytesPerSec * 8f / 1e6f);
        }
        return text;
    }

    @SuppressLint("DefaultLocale")
    String full(Numbers n, float bytesPerSec) {
        StringBuilder sb = new StringBuilder();
        sb.append(context.getString(R.string.perf_overlay_streamdetails, n.width + "x" + n.height, n.totalFps)).append('\n');
        sb.append(context.getString(R.string.perf_overlay_decoder, n.decoder)).append('\n');
        sb.append(context.getString(R.string.perf_overlay_incomingfps, n.receivedFps)).append('\n');
        sb.append(context.getString(R.string.perf_overlay_renderingfps, n.renderedFps)).append('\n');
        sb.append(context.getString(n.fallingBehind ? R.string.perf_overlay_devicedrops : R.string.perf_overlay_netdrops,
                n.lostPercent)).append('\n');
        if (bytesPerSec >= 0) {
            float kb = bytesPerSec / 1024f;
            sb.append(context.getString(R.string.perf_overlay_lite_bandwidth)).append(": ")
                    .append(kb >= 1000 ? String.format("%.2fM/s", kb / 1024f) : String.format("%.2fK/s", kb)).append('\n');
        }
        sb.append(context.getString(R.string.perf_overlay_netlatency, n.rttMs, n.rttVariationMs)).append('\n');
        if (n.hostSamples > 0) {
            sb.append(context.getString(R.string.perf_overlay_hostprocessinglatency,
                    n.hostMin / 10f, n.hostMax / 10f, n.hostTotal / 10f / n.hostSamples)).append('\n');
        }
        sb.append(context.getString(R.string.perf_overlay_dectime, n.decodeMs));
        if (n.displayedFps >= 0) {
            float delayMs = Math.max(0f, n.arrivalToDisplayMs);
            sb.append('\n');
            if (n.screenTimeUnknown) {
                sb.append(context.getString(R.string.perf_overlay_delivered, n.displayedFps, delayMs));
            } else if (n.screenHz > 0) {
                sb.append(context.getString(R.string.perf_overlay_displayed_hz,
                        ScreenHz.visibleFps(n.displayedFps, n.screenHz), n.screenHz, delayMs));
            } else {
                sb.append(context.getString(R.string.perf_overlay_displayed, n.displayedFps, delayMs));
            }
        }
        return sb.toString();
    }

    /** Lowest decoding time at full fps; Float.MAX_VALUE if there was none. */
    public float bestDecodeMs() {
        return bestDecodeMs;
    }

    /** The whole text of that moment. */
    public String bestText() {
        return bestText;
    }
}
