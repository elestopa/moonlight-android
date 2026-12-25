package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.os.Build;
import android.view.Display;

import com.limelight.binding.video.MediaCodecDecoderRenderer;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.preferences.PreferenceConfiguration;

/** What is kept of a stream when it ends: the numbers for the error report and for the stats. */
public final class EndedSession {
    /** As in the toast at the end, e.g. "[HEVC HDR]". */
    public String codec = "";
    public String framePacing = "";
    public int displayWidth, displayHeight;
    public int bitrateKbps;
    public boolean remote;
    public long durationSec;
    /** Averages in ms; 0 if there was no video. */
    public int decoderMs, endToEndMs;

    public void save(Activity activity, MediaCodecDecoderRenderer decoder, PreferenceConfiguration prefs) {
        float measuredHz = decoder.getSessionScreenHz();

        // Kept for Settings > Report for GitHub. Only numbers and codec names, nothing about the host.
        if (decoderMs > 0) {
            DeviceReport.saveLastSession(activity.getApplicationContext(), codec,
                    decoder.getActiveDecoderName(), displayWidth, displayHeight, prefs.fps,
                    bitrateKbps, remote, decoderMs, endToEndMs,
                    decoder.getFramesLostPercent(), durationSec,
                    framePacing, SessionStats.networkType(activity),
                    decoder.getSessionRttMs(), decoder.getSessionMaxRttMs(),
                    decoder.getSessionRttVarMs(), measuredHz, decoder.getSessionLowestScreenHz(),
                    decoder.getSessionReceivedFps(), decoder.getSessionDisplayedFps(),
                    decoder.getSessionFrameFlow(), decoder.getSessionDelivery());
        }

        // Kept on the device to suggest a better "Frame pacing" later (SessionStats), and sent
        // anonymously only if the user ticked "Send anonymous stats" (AnonymousStats)
        if (hasLatency(decoder)) {
            SessionStats.record(activity, toStats(activity, decoder, prefs, measuredHz));
        }
    }

    boolean hasLatency(MediaCodecDecoderRenderer decoder) {
        return endToEndMs > 0 || decoder.getSessionArrivalToDisplayMs() > 0;
    }

    SessionStats.Session toStats(Activity activity, MediaCodecDecoderRenderer decoder,
                                 PreferenceConfiguration prefs, float measuredHz) {
        SessionStats.Session s = new SessionStats.Session();
        s.pacing = framePacing;
        s.resolution = prefs.width + "x" + prefs.height;
        s.fps = Math.round(prefs.fps);
        s.codec = codec.replace("[", "").replace("]", "").trim();
        s.bitrateKbps = bitrateKbps;
        s.remote = remote;
        s.network = SessionStats.networkType(activity);
        s.rttMs = decoder.getSessionRttMs();
        s.rttMaxMs = decoder.getSessionMaxRttMs();
        s.rttVarMs = decoder.getSessionRttVarMs();
        s.overlay = prefs.enablePerfOverlay || prefs.enablePerfOverlayLite;
        float shownLat = decoder.getSessionArrivalToDisplayMs();
        s.latencyMs = shownLat > 0 ? shownLat : endToEndMs;
        s.toScreen = decoder.isSessionTimeToScreen() ? 1 : 0;
        s.decodeMs = decoderMs;
        s.shownFps = decoder.getSessionDisplayedFps();
        s.rxFps = decoder.getSessionReceivedFps();
        s.peakRxFps = decoder.getSessionPeakReceivedFps();
        s.peakShownFps = decoder.getSessionPeakDisplayedFps();
        s.flow = decoder.getSessionFrameFlow();
        try {
            // What the system really gave the stream (HyperOS/MIUI may keep 60 Hz). Measured
            // while playing; what the system says at the end only if it was too short
            Display display = activity.getWindowManager().getDefaultDisplay();
            s.displayHz = measuredHz > 0 ? measuredHz : display.getRefreshRate();
            s.displayHzLow = decoder.getSessionLowestScreenHz();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
                    display.getDisplayId() == Display.DEFAULT_DISPLAY &&
                    !DeviceClass.isTv(activity)) {
                Display.Mode mode = display.getMode();
                s.panelLines = Math.min(mode.getPhysicalWidth(), mode.getPhysicalHeight());
            }
        } catch (Throwable ignored) {
        }
        s.lostPercent = decoder.getFramesLostPercent();
        s.durationSec = durationSec;
        s.ull = prefs.enableUltraLowLatency;
        s.mtkGame = prefs.mtkCodec2GameMode;
        s.tight = prefs.forceTightThresholds;
        s.lfr = PreferenceConfiguration.getPreferLowerDelays(activity);
        s.asyncDecoder = prefs.enableAsyncDecoder;
        s.vsyncPresent = prefs.vsyncPresentMode;
        s.evenMotion = decoder.usedEvenMotion();
        s.onePerRefresh = decoder.usedOneFramePerRefresh();
        String decoderName = decoder.getActiveDecoderName();
        s.decoder = decoderName != null ? decoderName : "";
        s.when = System.currentTimeMillis();
        return s;
    }
}
