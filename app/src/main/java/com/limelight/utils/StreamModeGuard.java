package com.limelight.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;

import com.limelight.R;
import com.limelight.preferences.PreferenceConfiguration;

/**
 * Remembers the resolution and frame rate each PC was last started with, so we can warn
 * before resuming a running game with different settings. On Apollo that means resizing the
 * virtual display while the game is open, which has crashed the host's GPU driver
 * (NVIDIA blue screen) during testing.
 */
public class StreamModeGuard {
    private static final String PREFS = "diana_stream_mode";

    public static class Mode {
        public final int width, height, fps;

        public Mode(int width, int height, int fps) {
            this.width = width;
            this.height = height;
            this.fps = fps;
        }

        public boolean sameAs(Mode other) {
            return other != null && width == other.width && height == other.height && fps == other.fps;
        }

        public String describe(Context context) {
            if (PreferenceConfiguration.isNativeResolution(width, height)) {
                return context.getString(R.string.mode_guard_native, fps);
            }
            return width + "x" + height + " @ " + fps + " fps";
        }
    }

    public interface Decision {
        void start(Mode override);
    }

    public static Mode current(Context context) {
        PreferenceConfiguration pc = PreferenceConfiguration.readPreferences(context);
        return new Mode(pc.width, pc.height, Math.round(pc.fps));
    }

    public static Mode getLast(Context context, String pcUuid) {
        if (pcUuid == null) {
            return null;
        }
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String v = prefs.getString(pcUuid, null);
        if (v == null) {
            return null;
        }
        try {
            String[] p = v.split(",");
            return new Mode(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]));
        } catch (Exception e) {
            return null;
        }
    }

    public static void saveLast(Context context, String pcUuid, Mode mode) {
        if (pcUuid == null || mode == null) {
            return;
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(pcUuid, mode.width + "," + mode.height + "," + mode.fps)
                .apply();
    }

    /**
     * Calls decision.start() right away unless a game is running on the PC and the
     * resolution/frame rate changed since it was started; in that case asks first.
     * override is null to use the current settings.
     */
    public static void check(Activity activity, String pcUuid, boolean gameRunning, Decision decision) {
        Mode now = current(activity);
        Mode last = gameRunning ? getLast(activity, pcUuid) : null;
        if (last == null || last.sameAs(now)) {
            decision.start(null);
            return;
        }

        new AlertDialog.Builder(activity)
                .setTitle(R.string.mode_guard_title)
                .setMessage(activity.getString(R.string.mode_guard_msg, last.describe(activity), now.describe(activity)))
                .setPositiveButton(R.string.mode_guard_keep, (d, w) -> decision.start(last))
                .setNeutralButton(R.string.mode_guard_change, (d, w) -> decision.start(null))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }
}
