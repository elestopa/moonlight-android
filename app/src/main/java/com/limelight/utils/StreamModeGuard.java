package com.limelight.utils;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

import com.limelight.R;
import com.limelight.profiles.GameProfiles;
import com.limelight.profiles.ProfilesManager;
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

    /** Resolution and frame rate this game would start with: settings plus the game's own ones. */
    public static Mode current(Context context, String pcUuid, int appId) {
        PreferenceConfiguration pc = PreferenceConfiguration.readPreferences(context);
        GameProfiles.applyTo(pc, GameProfiles.get(context, pcUuid, appId));
        return new Mode(pc.width, pc.height, Math.round(pc.fps));
    }

    static final String PROTECT_PREF = "checkbox_protect_running_game";

    static boolean isEnabled(Context context) {
        return ProfilesManager.getInstance().getOverlayingSharedPreferences(context)
                .getBoolean(PROTECT_PREF, true);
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
     * Resuming the game that is still open on the PC with another resolution or frame rate makes
     * Apollo resize its virtual display under the running game, which has crashed the NVIDIA
     * driver (blue screen) in testing. In that case, and only then, the stream silently keeps
     * the mode the game was opened with and a short message says so; no question is asked
     * (a question here was removed at the user's request). Starting a game that isn't running
     * always uses the current settings. Can be turned off in Settings.
     *
     * override passed to decision.start() is null to use the current settings.
     */
    public static void check(Activity activity, String pcUuid, boolean resumingSameGame, Mode now,
                             Decision decision) {
        Mode last = resumingSameGame && isEnabled(activity) ? getLast(activity, pcUuid) : null;
        if (!shouldKeep(last, now)) {
            decision.start(null);
            return;
        }
        Toast.makeText(activity, activity.getString(R.string.mode_guard_kept,
                last.describe(activity)), Toast.LENGTH_LONG).show();
        decision.start(last);
    }

    static boolean shouldKeep(Mode last, Mode now) {
        return last != null && !last.sameAs(now);
    }
}
