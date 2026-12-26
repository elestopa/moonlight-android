package com.limelight.lunimbo.session;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.os.PerformanceHintManager;
import android.os.PowerManager;
import android.view.Display;

import com.limelight.LimeLog;

/** What the stream screen asks the system for: the TV's game mode and steady clocks. */
public final class StreamWindow {
    private StreamWindow() {}

    /**
     * Asks the TV for ALLM / HDMI game content type (Android 11+, e.g. Fire OS 8, Google TV).
     * The manifest already sets preferMinimalPostProcessing, but some TV ROMs only react to the
     * runtime call, and logging support helps tell why a TV doesn't enter game mode.
     */
    public static void requestMinimalPostProcessing(Activity activity, Display display, boolean isTv,
                                                    int videoWidth, int videoHeight) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            if (isTv) {
                LimeLog.info("ALLM: needs Android 11+ (Fire OS 8); enable the TV's game mode by hand");
            }
            return;
        }
        String tclFirmware = TclGameMode.firmware();
        if (!tclFirmware.isEmpty()) {
            LimeLog.info("TCL firmware: " + tclFirmware);
        }
        try {
            if (TclGameMode.corrupts(tclFirmware, videoWidth, videoHeight)) {
                // Also undoes what the manifest asks for
                activity.getWindow().setPreferMinimalPostProcessing(false);
                LimeLog.info("ALLM: not requested, this TCL firmware corrupts video above 1080p with it");
                return;
            }
            activity.getWindow().setPreferMinimalPostProcessing(true);
            LimeLog.info("ALLM: requested; display supports minimal post-processing: " +
                    (display != null && display.isMinimalPostProcessingSupported()));
        } catch (Throwable t) {
            LimeLog.info("ALLM: request failed: " + t);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isTv) {
            try {
                int pref = activity.getSystemService(DisplayManager.class).getMatchContentFrameRateUserPreference();
                LimeLog.info("Match content frame rate user preference: " + pref +
                        " (0=never, 1=seamless only, 2=always)");
            } catch (Throwable ignored) {}
        }
    }

    /**
     * Sustained performance mode keeps CPU/GPU clocks at a level the device can hold indefinitely
     * instead of letting them ramp down between frames. It used to be enabled only on Android 11,
     * so Android 7-10 TV boxes (Fire TV Stick 4K / 4K Max on Fire OS 6/7) and Android 12+ phones
     * never got it.
     *
     * On Android 12+ the decoder renderer uses an ADPF performance hint session instead, which can
     * also boost above the sustained level when decoding falls behind. Sustained mode caps peak
     * clocks, so we only fall back to it there if the device has no ADPF support.
     */
    public static void setSustainedPerformance(Activity activity, boolean enable) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            return;
        }

        try {
            if (enable) {
                PowerManager pm = (PowerManager) activity.getSystemService(Context.POWER_SERVICE);
                if (pm == null || !pm.isSustainedPerformanceModeSupported()) {
                    LimeLog.info("Sustained performance mode not supported");
                    return;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && supportsPerformanceHints(activity)) {
                    LimeLog.info("Sustained performance mode skipped: using ADPF performance hints");
                    return;
                }
                LimeLog.info("Enabling sustained performance mode");
            }
            activity.getWindow().setSustainedPerformanceMode(enable);
        } catch (Throwable ignored) {}
    }

    @TargetApi(Build.VERSION_CODES.S)
    private static boolean supportsPerformanceHints(Activity activity) {
        try {
            PerformanceHintManager phm = activity.getSystemService(PerformanceHintManager.class);
            return phm != null && phm.getPreferredUpdateRateNanos() > 0;
        } catch (Throwable t) {
            return false;
        }
    }
}
