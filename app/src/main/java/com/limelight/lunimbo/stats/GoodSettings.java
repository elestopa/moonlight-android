package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.text.format.DateUtils;

import androidx.preference.PreferenceManager;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.setup.DeviceSetup;
import com.limelight.lunimbo.stats.SessionDiagnosis.Cause;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.preferences.CodecTestActivity;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.profiles.ProfilesManager;
import com.limelight.profiles.SettingsProfile;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Keeps the video settings of the last stream that went well, and offers them back when another one goes
 * badly after changing them. Only on this device, and nothing changes unless the person accepts.
 */
final class GoodSettings {
    static final String PREF = "lunimbo_good_settings";
    static final String TOPIC = SessionStats.SNOOZE_PREF_PREFIX + "goodsettings";
    /** Moving picture that a stream needs to be the example to go back to. */
    static final int MIN_MOVING_SEC = 120;

    final long when;
    final String network, profile;
    final boolean remote;
    final int bitrateKbps;
    /** How even it looked ({@link #rough}, {@link #shown}); -1 if unknown. */
    final float rough, shown;
    /** As stored; a key that isn't here was unset. */
    final Map<String, Object> values;

    private GoodSettings(long when, String network, boolean remote, String profile, int bitrateKbps,
                         float rough, float shown, Map<String, Object> values) {
        this.when = when;
        this.network = network;
        this.remote = remote;
        this.profile = profile;
        this.bitrateKbps = bitrateKbps;
        this.rough = rough;
        this.shown = shown;
        this.values = values;
    }

    // ---- Keeping them ----

    static void remember(Context context, SessionStats.Session s) {
        if (SessionDiagnosis.of(s) != Cause.GOOD || s.flow.movingSec < MIN_MOVING_SEC ||
                SessionNotices.offersBalanced(context, s) || !usedCurrentSettings(context, s)) {
            return;
        }
        if (worse(context, s) != null) {
            // Nothing failed, but the ones to go back to are still the others
            LimeLog.info("GoodSettings: worse than with the ones before");
            return;
        }
        try {
            GoodSettings now = current(context, s);
            JSONObject j = new JSONObject().put("when", now.when).put("net", now.network).put("remote", now.remote)
                    .put("profile", now.profile).put("kbps", now.bitrateKbps)
                    .put("rough", now.rough).put("shown", now.shown).put("values", new JSONObject(now.values));
            PreferenceManager.getDefaultSharedPreferences(context).edit().putString(PREF, j.toString()).apply();
        } catch (JSONException e) {
            LimeLog.warning("GoodSettings: not kept: " + e);
        }
    }

    private static GoodSettings current(Context context, SessionStats.Session s) {
        Map<String, ?> all = ProfilesManager.getInstance().getOverlayingSharedPreferences(context).getAll();
        Map<String, Object> values = new LinkedHashMap<>();
        for (String key : PreferenceConfiguration.VIDEO_KEYS) {
            Object value = all.get(key);
            if (value != null) {
                // Read back from a saved profile, whole numbers come as Double
                values.put(key, value instanceof Number ? (Object) ((Number) value).intValue() : value);
            }
        }
        return new GoodSettings(s.when, s.network, s.remote, profileId(), s.bitrateKbps, rough(s), shown(s), values);
    }

    private static String profileId() {
        SettingsProfile active = ProfilesManager.getInstance().getActive();
        return active == null ? "" : active.getUuid().toString();
    }

    /** Not if it had others: the game's own, the ones for metered networks or those of a game already open. */
    private static boolean usedCurrentSettings(Context context, SessionStats.Session s) {
        SharedPreferences prefs = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);
        try {
            return s.resolution.equals(prefs.getString(PreferenceConfiguration.RESOLUTION_PREF_STRING,
                    PreferenceConfiguration.DEFAULT_RESOLUTION)) &&
                    s.fps == Math.round(Float.parseFloat(prefs.getString(PreferenceConfiguration.FPS_PREF_STRING,
                            PreferenceConfiguration.DEFAULT_FPS))) &&
                    s.pacing.equals(PreferenceConfiguration.getSelectedFramePacingName(context)) &&
                    s.bitrateKbps == prefs.getInt(PreferenceConfiguration.BITRATE_PREF_STRING,
                            PreferenceConfiguration.getDefaultBitrate(context));
        } catch (RuntimeException e) {
            return false;
        }
    }

    private static GoodSettings load(Context context) {
        String json = PreferenceManager.getDefaultSharedPreferences(context).getString(PREF, null);
        if (json == null) {
            return null;
        }
        try {
            JSONObject j = new JSONObject(json);
            JSONObject stored = j.getJSONObject("values");
            Map<String, Object> values = new LinkedHashMap<>();
            for (Iterator<String> i = stored.keys(); i.hasNext(); ) {
                String key = i.next();
                values.put(key, stored.get(key));
            }
            return new GoodSettings(j.getLong("when"), j.getString("net"), j.getBoolean("remote"),
                    j.getString("profile"), j.getInt("kbps"),
                    (float) j.optDouble("rough", -1), (float) j.optDouble("shown", -1), values);
        } catch (JSONException e) {
            LimeLog.warning("GoodSettings: unreadable: " + e);
            return null;
        }
    }

    // ---- Offering them ----

    /** What to change to go back to them after this stream; a null value unsets it. Null if it makes no sense. */
    static Map<String, Object> changes(Context context, SessionStats.Session s, Cause cause) {
        GoodSettings good = load(context);
        if (good == null || good.when >= s.when || !good.network.equals(s.network) || good.remote != s.remote ||
                !good.profile.equals(profileId()) || !usedCurrentSettings(context, s)) {
            return null;
        }
        Map<String, Object> now = current(context, s).values;
        Map<String, Object> changes = new LinkedHashMap<>();
        for (String key : PreferenceConfiguration.VIDEO_KEYS) {
            if (!Objects.equals(now.get(key), good.values.get(key))) {
                changes.put(key, good.values.get(key));
            }
        }
        if (changes.isEmpty()) {
            return null;
        }
        switch (cause) {
            case HANGS:
            case OVERLOADED:
            case MIXED:
            case DEVICE:
            case SCREEN:
                return changes;
            case NETWORK:
                // Any other change has nothing to do with what the network loses
                return good.bitrateKbps < s.bitrateKbps ? changes : null;
            case UNEVEN_NETWORK:
                return changes.containsKey(PreferenceConfiguration.FRAME_PACING_PREF_STRING) ? changes : null;
            default:
                // The PC or the game
                return null;
        }
    }

    /** Stretches with micro-stutter, of 100, from which it went worse and not just different. */
    static final float WORSE_ROUGH = 20;
    /** The same for the frames shown of those received: 3 a second at 60. */
    static final float WORSE_SHOWN = 0.05f;

    /** Of 100 stretches, those with micro-stutter in the way the frames were shown; -1 if unknown. */
    private static float rough(SessionStats.Session s) {
        return s.trials != null && s.syncMode != null && s.trials.has(s.syncMode) ? s.trials.roughPercent(s.syncMode) : -1;
    }

    /** Frames shown of those received; -1 if unknown or if the screen can't show them all. */
    private static float shown(SessionStats.Session s) {
        return s.toScreen == 1 && s.flow.shownFps > 0 && s.flow.receivedFps > 0 &&
                s.displayHz >= s.fps * SessionStats.SCREEN_BELOW_FPS ?
                Math.min(1, (float) s.flow.shownFps / s.flow.receivedFps) : -1;
    }

    /**
     * No fault to name, but clearly more micro-stutter than before changing the settings: what to change to go
     * back. Null if not, and also if the network or the PC could be the reason: it needs all the frames arriving,
     * at an even pace and without pauses. A longer delay alone isn't worse: whoever chose smoother asked for it.
     */
    static Map<String, Object> worse(Context context, SessionStats.Session s) {
        Cause cause = SessionDiagnosis.of(s);
        GoodSettings good = load(context);
        if (good == null || cause != Cause.GOOD && cause != Cause.SLOW || s.flow.movingSec < MIN_MOVING_SEC ||
                !SyncAdvice.reliable(s)) {
            return null;
        }
        float rough = rough(s), shown = shown(s);
        boolean worse = good.rough >= 0 && rough >= good.rough + WORSE_ROUGH ||
                good.shown > 0 && shown > 0 && shown <= good.shown - WORSE_SHOWN;
        return worse ? changes(context, s, Cause.DEVICE) : null;
    }

    /** After a stream without faults. True if it showed. */
    static boolean maybeShowWorse(Activity activity, SessionStats.Session s) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        if (!prefs.getBoolean(SessionStats.ADVICE_PREF_STRING, true) ||
                !SessionStats.snoozeOver(SessionStats.load(prefs), SessionStats.readSnooze(prefs, TOPIC))) {
            return false;
        }
        Map<String, Object> back = worse(activity, s);
        if (back == null) {
            return false;
        }
        prefs.edit().putLong(TOPIC, s.when).apply();
        GoodSettings good = load(activity);
        boolean byRough = good.rough >= 0 && rough(s) >= good.rough + WORSE_ROUGH;
        show(activity, s, back, activity.getString(byRough ? R.string.good_settings_rough : R.string.good_settings_shown,
                Math.round(byRough ? rough(s) : 100 - 100 * shown(s)),
                Math.round(byRough ? good.rough : 100 - 100 * good.shown)));
        return true;
    }

    /** What changes, one per line, and when it went well. */
    static String describe(Context c, SessionStats.Session s, Map<String, Object> changes) {
        GoodSettings good = load(c);
        if (good == null) {
            return "";
        }
        Map<String, Object> now = current(c, s).values;
        StringBuilder sb = new StringBuilder();
        boolean others = false;
        for (Map.Entry<String, Object> e : changes.entrySet()) {
            String value = e.getValue() == null ? null : e.getValue().toString();
            switch (e.getKey()) {
                case PreferenceConfiguration.RESOLUTION_PREF_STRING:
                    line(c, sb, R.string.good_settings_resolution, DeviceSetup.resolutionLabel(s.resolution),
                            DeviceSetup.resolutionLabel(value != null ? value : PreferenceConfiguration.DEFAULT_RESOLUTION));
                    break;
                case PreferenceConfiguration.FPS_PREF_STRING:
                    line(c, sb, R.string.good_settings_fps, Integer.toString(s.fps),
                            value != null ? value : PreferenceConfiguration.DEFAULT_FPS);
                    break;
                case PreferenceConfiguration.FRAME_PACING_PREF_STRING:
                    line(c, sb, R.string.title_frame_pacing, SessionStats.pacingName(c, s.pacing), SessionStats.pacingName(c,
                            value != null ? value : PreferenceConfiguration.DEFAULT_FRAME_PACING));
                    break;
                case PreferenceConfiguration.VSYNC_PRESENT_PREF_STRING:
                    line(c, sb, R.string.title_vsync_present, sync(c, now.get(e.getKey())), sync(c, value));
                    break;
                case PreferenceConfiguration.ONE_FRAME_PER_REFRESH_PREF_STRING:
                    line(c, sb, R.string.title_one_frame_per_refresh, onOff(c, now.get(e.getKey())), onOff(c, value));
                    break;
                case PreferenceConfiguration.BITRATE_PREF_STRING:
                    break;
                default:
                    others = true;
                    break;
            }
        }
        if (good.bitrateKbps != s.bitrateKbps) {
            line(c, sb, R.string.title_seekbar_bitrate, Math.round(s.bitrateKbps / 1000f) + " Mbps",
                    Math.round(good.bitrateKbps / 1000f) + " Mbps");
        }
        if (others) {
            sb.append('\n').append(c.getString(R.string.good_settings_others));
        }
        return c.getString(R.string.good_settings, DateUtils.getRelativeTimeSpanString(good.when)) + "\n" + sb;
    }

    private static String sync(Context c, Object value) {
        return c.getString(PreferenceConfiguration.VSYNC_PRESENT_FAST.equals(value) ? R.string.vsync_present_fast :
                PreferenceConfiguration.VSYNC_PRESENT_ON.equals(value) ? R.string.vsync_present_on :
                        PreferenceConfiguration.VSYNC_PRESENT_OFF.equals(value) ? R.string.vsync_present_off :
                                R.string.vsync_present_auto);
    }

    private static String onOff(Context c, Object value) {
        return c.getString(value != null && "true".equals(value.toString()) ? R.string.sync_on : R.string.sync_off);
    }

    private static void line(Context c, StringBuilder sb, int name, String from, String to) {
        sb.append('\n').append(c.getString(R.string.good_settings_line, c.getString(name), from, to));
    }

    static void show(Activity activity, SessionStats.Session s, Map<String, Object> changes) {
        show(activity, s, changes, null);
    }

    /** @param worse what was worse, when nothing failed; else null */
    private static void show(Activity activity, SessionStats.Session s, Map<String, Object> changes, String worse) {
        LimeLog.info("GoodSettings: offering " + changes);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.good_settings_title)
                .setMessage((worse != null ? worse + "\n\n" : "") + describe(activity, s, changes) + "\n\n" + activity.getString(R.string.good_settings_ask))
                .setPositiveButton(R.string.good_settings_button, (d, w) -> CodecTestActivity.apply(activity, changes))
                .setNegativeButton(R.string.session_advice_later, (d, w) -> {
                    if (worse != null) {
                        // They keep the new ones: from now on those are what to compare with
                        PreferenceManager.getDefaultSharedPreferences(activity).edit().remove(PREF).apply();
                    }
                })
                .setNeutralButton(R.string.good_settings_why, (d, w) -> SessionDiagnosisDialog.showLast(activity))
                .create();
        // A stray touch when leaving the stream must not close it unread
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
    }
}
