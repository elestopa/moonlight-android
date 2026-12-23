package com.limelight.utils;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.view.Surface;
import android.view.SurfaceControl;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;

import com.limelight.LimeLog;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/**
 * TEMPORARY, not to be merged: ways of asking for 120 Hz, picked before each stream with
 * adb shell setprop debug.lunimbo.hz N
 */
public final class HzTest {
    private static final int DEFAULT = 0;
    private static final int MODE = 1;
    private static final int WINDOW_RATE = 2;
    private static final int MODE_AND_WINDOW_RATE = 3;
    private static final int SEAMLESS = 4;
    private static final int NTSC = 5;
    private static final int TRANSACTION = 6;
    private static final int VIEW_RATE = 7;
    private static final int REDRAW = 8;
    private static final int MODE_AND_REDRAW = 9;
    private static final int AT_LEAST = 10;
    private static final int MODE_AND_60 = 11;

    private static int variant = DEFAULT;
    private static View redrawView;
    private static Handler logger;

    private HzTest() {}

    public static void read() {
        variant = DEFAULT;
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"getprop", "debug.lunimbo.hz"});
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) {
                String line = r.readLine();
                if (line != null && !line.trim().isEmpty()) {
                    variant = Integer.parseInt(line.trim());
                }
            }
        } catch (Exception e) {
            LimeLog.warning("HzTest: could not read the variant: " + e);
        }
        LimeLog.info("HzTest: variant " + variant);
    }

    public static boolean active() {
        return variant != DEFAULT;
    }

    /** Runs after the normal choice of display mode, on the main thread. */
    public static void applyWindow(Activity activity, int modeId, float hz) {
        if (!active()) {
            return;
        }
        boolean mode = variant == MODE || variant == MODE_AND_WINDOW_RATE ||
                variant == MODE_AND_REDRAW || variant == MODE_AND_60;
        boolean rate = variant == WINDOW_RATE || variant == MODE_AND_WINDOW_RATE;
        WindowManager.LayoutParams lp = activity.getWindow().getAttributes();
        lp.preferredDisplayModeId = mode ? modeId : 0;
        lp.preferredRefreshRate = rate ? hz : 0f;
        activity.getWindow().setAttributes(lp);
        LimeLog.info("HzTest: window mode=" + lp.preferredDisplayModeId + " rate=" + lp.preferredRefreshRate);
    }

    /** Replaces the normal setFrameRate() call. */
    public static void applySurface(Activity activity, SurfaceView video, SurfaceHolder holder, float hz) {
        String done = "no vote on the video layer";
        try {
            Surface s = holder.getSurface();
            if (variant == SEAMLESS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                s.setFrameRate(hz, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT, Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS);
                done = "setFrameRate default/seamless " + hz;
            } else if (variant == NTSC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                float ntsc = hz * 1000f / 1001f;
                s.setFrameRate(ntsc, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE, Surface.CHANGE_FRAME_RATE_ALWAYS);
                done = "setFrameRate fixed/always " + ntsc;
            } else if (variant == TRANSACTION && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                try (SurfaceControl.Transaction t = new SurfaceControl.Transaction()) {
                    t.setFrameRate(video.getSurfaceControl(), hz,
                            Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE, Surface.CHANGE_FRAME_RATE_ALWAYS);
                    t.apply();
                }
                done = "SurfaceControl.Transaction " + hz;
            } else if (variant == AT_LEAST && Build.VERSION.SDK_INT >= 36) {
                s.setFrameRate(hz, Surface.FRAME_RATE_COMPATIBILITY_AT_LEAST, Surface.CHANGE_FRAME_RATE_ALWAYS);
                done = "setFrameRate at least " + hz;
            } else if (variant == MODE_AND_60 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                s.setFrameRate(60f, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE, Surface.CHANGE_FRAME_RATE_ALWAYS);
                done = "setFrameRate fixed/always 60";
            } else if (variant == VIEW_RATE || variant == REDRAW || variant == MODE_AND_REDRAW) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                    activity.getWindow().getDecorView().setRequestedFrameRate(hz);
                    video.setRequestedFrameRate(hz);
                }
                if (variant != VIEW_RATE) {
                    startRedraw(activity, hz);
                }
                done = "view rate " + hz + ", redraw=" + (variant != VIEW_RATE);
            } else if (variant != MODE && variant != WINDOW_RATE && variant != MODE_AND_WINDOW_RATE) {
                done = "NOT AVAILABLE on Android API " + Build.VERSION.SDK_INT;
            }
        } catch (Throwable t) {
            done = "FAILED " + t;
        }
        LimeLog.info("HzTest: variant " + variant + ": " + done);
    }

    public static void startLog(final Activity activity) {
        stop();
        logger = new Handler(Looper.getMainLooper());
        logger.post(new Runnable() {
            @Override
            public void run() {
                LimeLog.info("HzTest: variant " + variant + " display=" +
                        activity.getWindowManager().getDefaultDisplay().getRefreshRate() + " Hz");
                if (logger != null) {
                    logger.postDelayed(this, 2000);
                }
            }
        });
    }

    public static void stop() {
        if (logger != null) {
            logger.removeCallbacksAndMessages(null);
            logger = null;
        }
        if (redrawView != null) {
            ViewGroup parent = (ViewGroup) redrawView.getParent();
            if (parent != null) {
                parent.removeView(redrawView);
            }
            redrawView = null;
        }
    }

    private static void startRedraw(Activity activity, float hz) {
        redrawView = new RedrawView(activity);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            redrawView.setRequestedFrameRate(hz);
        }
        ((ViewGroup) activity.findViewById(android.R.id.content))
                .addView(redrawView, new FrameLayout.LayoutParams(8, 8));
    }

    /** A dot in the corner that changes on every refresh, so that the app window itself is moving. */
    private static final class RedrawView extends View {
        private boolean odd;

        RedrawView(Context context) {
            super(context);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            odd = !odd;
            canvas.drawColor(odd ? Color.DKGRAY : Color.BLACK);
            postInvalidateOnAnimation();
        }
    }
}
