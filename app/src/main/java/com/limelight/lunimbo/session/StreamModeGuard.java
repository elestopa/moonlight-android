package com.limelight.lunimbo.session;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.widget.Toast;

import com.limelight.R;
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
        /** The size isn't the one in the settings: ScreenFit made it smaller. */
        public final boolean fitted;

        public Mode(int width, int height, int fps) {
            this(width, height, fps, false);
        }

        Mode(int width, int height, int fps, boolean fitted) {
            this.fitted = fitted;
            this.width = width;
            this.height = height;
            this.fps = fps;
        }

        public boolean sameAs(Mode other) {
            return other != null && width == other.width && height == other.height && fps == other.fps;
        }

        public String describe(Context context) {
            PreferenceConfiguration settings = PreferenceConfiguration.readPreferences(context);
            // "Native" would be misleading for the smaller size used on a metered network
            if (PreferenceConfiguration.isNativeResolution(width, height) &&
                    !ScreenFit.isSmallerCopy(width, height, settings.width, settings.height)) {
                return context.getString(R.string.mode_guard_native, fps);
            }
            return width + "x" + height + " @ " + fps + " fps";
        }
    }

    public interface Decision {
        void start(Mode override);
    }

    /**
     * Resolution and frame rate this game would start with: settings plus the game's own ones, and
     * on a metered network no more resolution than this screen can show (ScreenFit).
     */
    public static Mode current(Context context, String pcUuid, int appId) {
        PreferenceConfiguration pc = PreferenceConfiguration.readPreferences(context);
        GameProfiles.applyTo(pc, GameProfiles.get(context, pcUuid, appId));
        int fps = Math.round(pc.fps);
        int[] fitted = ScreenFit.forNow(context, pc);
        return fitted != null ? new Mode(fitted[0], fitted[1], fps, true) : new Mode(pc.width, pc.height, fps);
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
        Mode last = toKeep(activity, pcUuid, resumingSameGame, now);
        if (last == null) {
            decision.start(null);
            return;
        }
        Toast.makeText(activity, activity.getString(R.string.mode_guard_kept,
                last.describe(activity)), Toast.LENGTH_LONG).show();
        decision.start(last);
    }

    /** The mode the running game was opened with if it has to be kept, or null to use the current one. */
    public static Mode toKeep(Context context, String pcUuid, boolean resumingSameGame, Mode now) {
        Mode last = resumingSameGame && isEnabled(context) ? getLast(context, pcUuid) : null;
        return shouldKeep(last, now) ? last : null;
    }

    static boolean shouldKeep(Mode last, Mode now) {
        return last != null && !last.sameAs(now);
    }
}
