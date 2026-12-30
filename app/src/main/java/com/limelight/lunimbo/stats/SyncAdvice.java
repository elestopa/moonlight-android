package com.limelight.lunimbo.stats;

import android.content.Context;
import android.content.SharedPreferences;

import com.limelight.R;
import com.limelight.binding.video.MediaCodecHelper;
import com.limelight.lunimbo.video.SyncTrials;
import com.limelight.lunimbo.video.SyncTrials.Mode;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.profiles.ProfilesManager;

import org.json.JSONException;
import org.json.JSONObject;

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
    private static Mode best(SessionStats.Session s) {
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

    /**
     * Whether that stream says something about the device. On an uneven network, with losses, or with the
     * decoder hanging or falling behind, the numbers are of that, and another one is needed.
     */
    public static boolean reliable(SessionStats.Session s) {
        return s.lostPercent <= SessionStats.PC_FPS_MAX_LOST && !SessionVerdict.networkUneven(s) &&
                !SessionVerdict.deviceOverloaded(s) && s.hangs == 0;
    }

    /** What to propose: what is in use already, unless another one is clearly better. */
    public static Mode recommended(Context context, SessionStats.Session s) {
        for (Mode m : Mode.values()) {
            if (s.trials.has(m) && inUse(context, m, s)) {
                Mode better = better(s.trials, m, realtek(s), false);
                return better != null ? better : m;
            }
        }
        return best(s);
    }

    /**
     * What to choose from, with its name for people who don't know the settings: the proposed one first and,
     * if there is something smoother, that one and the one in between.
     */
    public static Map<Mode, Integer> options(Context context, SessionStats.Session s) {
        Map<Mode, Integer> options = new LinkedHashMap<>();
        Mode first = recommended(context, s), last = smoothest(s), middle = null;
        options.put(first, R.string.prepare_sooner);
        if (last == first || s.trials.delayMs(last) <= s.trials.delayMs(first)) {
            return options;
        }
        for (Mode m : Mode.values()) {
            if (s.trials.has(m) && (m != Mode.PATIENT || realtek(s)) && s.trials.isSmooth(m) &&
                    s.trials.delayMs(m) >= s.trials.delayMs(first) + WORTH_MS &&
                    s.trials.delayMs(m) <= s.trials.delayMs(last) - WORTH_MS &&
                    s.trials.unevenPercent(m) < s.trials.unevenPercent(first) &&
                    (middle == null || s.trials.unevenPercent(m) < s.trials.unevenPercent(middle))) {
                middle = m;
            }
        }
        if (middle != null) {
            options.put(middle, R.string.prepare_middle);
        }
        options.put(last, R.string.prepare_smoother);
        return options;
    }

    public static boolean prefersSmooth(SharedPreferences prefs) {
        return prefs.getBoolean(PREFERS_SMOOTH_PREF, false);
    }

    /** "45 ms, smooth". Frames and not stretches: at 120 fps a few in each one are hardly seen, and "100 % of the time" was. */
    public static String numbers(Context c, SessionStats.Session s, Mode mode) {
        return c.getString(R.string.sync_numbers, Math.round(s.trials.delayMs(mode)),
                s.trials.roughPercent(mode) == 0 ? c.getString(R.string.sync_smooth) :
                        c.getString(R.string.sync_rough, Math.max(1, Math.round(s.trials.unevenPercent(mode)))));
    }

    static Mode offer(Context context, SharedPreferences prefs, SessionStats.Session s) {
        if (s.trials == null || s.syncMode == null || !reliable(s) || !inUse(context, s.syncMode, realtek(s))) {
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

    /** The settings of now, to be able to go back. */
    public static String snapshot(Context context) {
        SharedPreferences p = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);
        JSONObject j = new JSONObject();
        try {
            j.put(PreferenceConfiguration.FRAME_PACING_PREF_STRING,
                    p.getString(PreferenceConfiguration.FRAME_PACING_PREF_STRING, PreferenceConfiguration.DEFAULT_FRAME_PACING));
            j.put(PreferenceConfiguration.VSYNC_PRESENT_PREF_STRING,
                    p.getString(PreferenceConfiguration.VSYNC_PRESENT_PREF_STRING, PreferenceConfiguration.VSYNC_PRESENT_AUTO));
            j.put(PreferenceConfiguration.ONE_FRAME_PER_REFRESH_PREF_STRING,
                    p.getBoolean(PreferenceConfiguration.ONE_FRAME_PER_REFRESH_PREF_STRING, false));
        } catch (JSONException e) {
            return "";
        }
        return j.toString();
    }

    /** Null if there is nothing to go back to. */
    public static Map<String, Object> fromSnapshot(String snapshot) {
        try {
            JSONObject j = new JSONObject(snapshot);
            Map<String, Object> values = new LinkedHashMap<>();
            for (String key : new String[]{PreferenceConfiguration.FRAME_PACING_PREF_STRING,
                    PreferenceConfiguration.VSYNC_PRESENT_PREF_STRING, PreferenceConfiguration.ONE_FRAME_PER_REFRESH_PREF_STRING}) {
                values.put(key, j.get(key));
            }
            return values;
        } catch (JSONException e) {
            return null;
        }
    }

    public static void rememberChoice(SharedPreferences prefs, boolean smooth) {
        // New settings: if they go worse, it has to be said, whatever was said about the old ones
        prefs.edit().remove(GoodSettings.TOPIC).apply();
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
            String line = c.getString(R.string.sync_setting, name(c, m), numbers(c, s, m));
            sb.append(sb.length() > 0 ? "\n" : "")
                    .append(m == s.syncMode ? c.getString(R.string.presets_in_use, line) : line);
        }
        return sb.toString();
    }
}
