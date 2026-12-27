package com.limelight.lunimbo.session;

import android.app.Activity;
import android.os.Build;
import android.view.Surface;
import android.view.Window;
import android.view.WindowManager;

import com.limelight.LimeLog;
import com.limelight.lunimbo.video.HzWatch;

/**
 * Keeps the screen of a phone or tablet at the refresh rate picked for the stream.
 *
 * On Android 12+ we only reported it with Surface.setFrameRate(), which the system may set aside:
 * a realme (MediaTek, Android 15) went down to 60 Hz with it in Nightjar, another fork. Here the
 * window asks for the display mode too, opts out of the power savings of Android 15, and asks for
 * everything again, once, if the screen still goes below the stream. TVs and external displays
 * don't use it: there, changing the mode may turn the picture black.
 */
public final class PhoneScreenRate {
    /** Time for the system to notice that nothing is asked for, so that asking again counts. */
    private static final long ASK_AGAIN_MS = 300;

    private final Activity activity;
    private final int modeId;
    private final HzWatch watch;

    // UI thread
    private Surface surface;
    private float surfaceRate;

    private PhoneScreenRate(Activity activity, int modeId, float fps) {
        this.activity = activity;
        this.modeId = modeId;
        this.watch = new HzWatch(fps);
    }

    /**
     * @param mayReduce the user prefers the lowest refresh rate that suits the stream
     * @param modeHz    refresh rate of the mode picked for the stream
     */
    static boolean applies(int sdk, boolean tv, boolean externalDisplay, boolean mayReduce,
                           float fps, float modeHz) {
        // Before Android 12 the mode was already asked for whenever it had to change
        return sdk >= Build.VERSION_CODES.S && !tv && !externalDisplay && !mayReduce && modeHz >= fps;
    }

    /** Asks for the mode. Null where it doesn't apply: everything stays as it was. */
    public static PhoneScreenRate start(Activity activity, boolean tv, boolean externalDisplay,
                                        boolean mayReduce, float fps, int modeId, float modeHz) {
        if (!applies(Build.VERSION.SDK_INT, tv, externalDisplay, mayReduce, fps, modeHz)) {
            return null;
        }
        PhoneScreenRate rate = new PhoneScreenRate(activity, modeId, fps);
        rate.askMode(modeId);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            try {
                activity.getWindow().setFrameRatePowerSavingsBalanced(false);
            } catch (Throwable t) {
                LimeLog.warning("Screen rate: could not opt out of power savings: " + t);
            }
        }
        LimeLog.info("Screen rate: asking for mode " + modeId + " at " + modeHz + " Hz");
        return rate;
    }

    /** The surface of the video and what was reported with setFrameRate(), to repeat it. */
    public void onSurface(Surface surface, float frameRate) {
        this.surface = surface;
        surfaceRate = frameRate;
    }

    /** With each measure of the screen, from any thread. */
    public void onScreenHz(float hz) {
        if (watch.onSample(hz)) {
            LimeLog.warning("Screen rate: measured " + hz + " Hz, asking again");
            activity.runOnUiThread(this::askAgain);
        }
    }

    /** For the report; empty if the screen never went below the stream. */
    public String text() {
        return watch.text();
    }

    private void askAgain() {
        if (activity.isFinishing() || activity.isInPictureInPictureMode()) {
            return;
        }
        askMode(0);
        reportFrameRate(0);
        activity.getWindow().getDecorView().postDelayed(() -> {
            if (!activity.isFinishing()) {
                askMode(modeId);
                reportFrameRate(surfaceRate);
            }
        }, ASK_AGAIN_MS);
    }

    private void askMode(int id) {
        Window window = activity.getWindow();
        WindowManager.LayoutParams params = window.getAttributes();
        params.preferredDisplayModeId = id;
        window.setAttributes(params);
    }

    private void reportFrameRate(float rate) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || surface == null || !surface.isValid()) {
            return;
        }
        try {
            surface.setFrameRate(rate, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE,
                    Surface.CHANGE_FRAME_RATE_ALWAYS);
        } catch (IllegalStateException e) {
            // The surface went away meanwhile
            LimeLog.warning("Screen rate: " + e);
        }
    }
}
