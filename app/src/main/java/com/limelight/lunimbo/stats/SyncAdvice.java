package com.limelight.lunimbo.stats;

import android.content.Context;
import android.content.SharedPreferences;

import com.limelight.R;
import com.limelight.binding.video.MediaCodecHelper;
import com.limelight.lunimbo.video.SyncTrials;
import com.limelight.lunimbo.video.SyncTrials.Mode;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.profiles.ProfilesManager;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * From what {@link SyncTrials} worked out in a stream to the settings: which way of showing the frames
 * suits this device. The delay comes first, as long as the picture is smooth. Nothing changes unless
 * the person accepts.
 */
public final class SyncAdvice {
    private SyncAdvice() {}

    /** The person chose the smoothest one: less delay isn't offered again. */
    static final String PREFERS_SMOOTH_PREF = "lunimbo_prefers_smooth";

    /** Delay to win, in ms, for it to be worth asking somebody whose picture is already smooth. */
    static final float WORTH_MS = 3;
    /** Rough stretches to win, of 100, where no mode is really smooth. */
    static final float WORTH_ROUGH = 20;

    static boolean realtek(SessionStats.Session s) {
        return MediaCodecHelper.isRealtekDecoder(s.decoder);
    }

    /** The least delay that looks smooth. */
    public static Mode best(SessionStats.Session s) {
        return s.trials.best(realtek(s));
    }

    public static Mode smoothest(SessionStats.Session s) {
        return s.trials.smoothest(realtek(s));
    }

    /** What to offer after a stream with these numbers; null if what was in use is fine. */
    static Mode better(SyncTrials.Result r, Mode used, boolean realtek, boolean prefersSmooth) {
        if (r == null || !r.has(used)) {
            return null;
        }
        Mode best = prefersSmooth ? r.smoothest(realtek) : r.best(realtek);
        if (best == used) {
            return null;
        }
        if (!r.isSmooth(used)) {
            return r.isSmooth(best) || r.roughPercent(best) <= r.roughPercent(used) - WORTH_ROUGH ? best : null;
        }
        return !prefersSmooth && r.isSmooth(best) && r.delayMs(best) <= r.delayMs(used) - WORTH_MS ? best : null;
    }

    static Mode offer(Context context, SharedPreferences prefs, SessionStats.Session s) {
        // On an uneven network or with losses the numbers are of that day, not of the device
        if (s.trials == null || s.syncMode == null || s.lostPercent > SessionStats.PC_FPS_MAX_LOST ||
                SessionVerdict.networkUneven(s) || SessionVerdict.deviceOverloaded(s) || !inUse(context, s.syncMode, realtek(s))) {
            return null;
        }
        return better(s.trials, s.syncMode, realtek(s), prefs.getBoolean(PREFERS_SMOOTH_PREF, false));
    }

    /** The settings that give that mode. */
    public static Map<String, Object> values(Mode mode) {
        Map<String, Object> values = new LinkedHashMap<>();
        boolean latency = mode == Mode.LATENCY || mode == Mode.ONE_PER_REFRESH;
        values.put(PreferenceConfiguration.FRAME_PACING_PREF_STRING, latency ? "latency" : "balanced");
        if (latency) {
            // With the mark that goes with it, or an old hidden choice would be forgotten
            values.putAll(PreferenceConfiguration.oneFramePerRefreshOn());
            values.put(PreferenceConfiguration.ONE_FRAME_PER_REFRESH_PREF_STRING, mode == Mode.ONE_PER_REFRESH);
        } else {
            values.put(PreferenceConfiguration.VSYNC_PRESENT_PREF_STRING,
                    mode == Mode.INTERMEDIATE ? PreferenceConfiguration.VSYNC_PRESENT_FAST :
                            mode == Mode.ALWAYS ? PreferenceConfiguration.VSYNC_PRESENT_ON :
                                    PreferenceConfiguration.VSYNC_PRESENT_AUTO);
        }
        return values;
    }

    /** Whether the settings of now give that mode: they may have changed since the stream. */
    public static boolean inUse(Context context, Mode mode, boolean realtek) {
        if (mode == Mode.PATIENT && !realtek) {
            return false;
        }
        SharedPreferences p = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);
        for (Map.Entry<String, Object> e : values(mode).entrySet()) {
            Object now;
            if (PreferenceConfiguration.ONE_FRAME_PER_REFRESH_PREF_STRING.equals(e.getKey())) {
                now = p.getBoolean(e.getKey(), false);
            } else if (e.getValue() instanceof Boolean) {
                continue; // Only a mark
            } else {
                now = p.getString(e.getKey(), PreferenceConfiguration.VSYNC_PRESENT_PREF_STRING.equals(e.getKey()) ?
                        PreferenceConfiguration.VSYNC_PRESENT_AUTO : PreferenceConfiguration.DEFAULT_FRAME_PACING);
            }
            if (!e.getValue().equals(now)) {
                return false;
            }
        }
        return true;
    }

    public static boolean inUse(Context context, Mode mode, SessionStats.Session s) {
        return inUse(context, mode, realtek(s));
    }

    public static void rememberChoice(SharedPreferences prefs, boolean smooth) {
        prefs.edit().putBoolean(PREFERS_SMOOTH_PREF, smooth).apply();
    }

    /** What to turn on and off to get it, one setting per line. */
    public static String settings(Context c, Mode mode) {
        boolean latency = mode == Mode.LATENCY || mode == Mode.ONE_PER_REFRESH;
        String text = c.getString(R.string.sync_setting, c.getString(R.string.title_frame_pacing),
                SessionStats.pacingName(c, latency ? "latency" : "balanced")) + "\n";
        if (latency) {
            return text + c.getString(R.string.sync_setting, c.getString(R.string.title_one_frame_per_refresh),
                    c.getString(mode == Mode.ONE_PER_REFRESH ? R.string.sync_on : R.string.sync_off));
        }
        return text + c.getString(R.string.sync_setting, c.getString(R.string.title_vsync_present),
                c.getString(mode == Mode.INTERMEDIATE ? R.string.vsync_present_fast :
                        mode == Mode.ALWAYS ? R.string.vsync_present_on : R.string.vsync_present_auto));
    }

    static String name(Context c, Mode mode) {
        switch (mode) {
            case LATENCY: return c.getString(R.string.sync_latency);
            case ONE_PER_REFRESH: return c.getString(R.string.sync_one_per_refresh);
            case INTERMEDIATE: return c.getString(R.string.sync_intermediate);
            case PATIENT: return c.getString(R.string.sync_automatic);
            default: return c.getString(R.string.sync_always);
        }
    }

    /** Every option with its numbers, one per line. */
    public static String table(Context c, SessionStats.Session s) {
        StringBuilder sb = new StringBuilder();
        for (Mode m : Mode.values()) {
            if (!s.trials.has(m) || m == Mode.PATIENT && !realtek(s)) {
                continue;
            }
            int rough = Math.round(s.trials.roughPercent(m));
            String line = c.getString(R.string.sync_line, name(c, m), Math.round(s.trials.delayMs(m)),
                    rough == 0 ? c.getString(R.string.sync_smooth) : c.getString(R.string.sync_rough, rough));
            sb.append(sb.length() > 0 ? "\n" : "")
                    .append(m == s.syncMode ? c.getString(R.string.presets_in_use, line) : line);
        }
        return sb.toString();
    }
}
