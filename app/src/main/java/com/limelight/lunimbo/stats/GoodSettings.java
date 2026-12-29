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
    /** As stored; a key that isn't here was unset. */
    final Map<String, Object> values;

    private GoodSettings(long when, String network, boolean remote, String profile, int bitrateKbps,
                         Map<String, Object> values) {
        this.when = when;
        this.network = network;
        this.remote = remote;
        this.profile = profile;
        this.bitrateKbps = bitrateKbps;
        this.values = values;
    }

    // ---- Keeping them ----

    static void remember(Context context, SessionStats.Session s) {
        if (SessionDiagnosis.of(s) != Cause.GOOD || s.flow.movingSec < MIN_MOVING_SEC ||
                SessionNotices.offersBalanced(context, s) || !usedCurrentSettings(context, s)) {
            return;
        }
        try {
            GoodSettings now = current(context, s);
            JSONObject j = new JSONObject().put("when", now.when).put("net", now.network).put("remote", now.remote)
                    .put("profile", now.profile).put("kbps", now.bitrateKbps).put("values", new JSONObject(now.values));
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
        return new GoodSettings(s.when, s.network, s.remote, profileId(), s.bitrateKbps, values);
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
                    j.getString("profile"), j.getInt("kbps"), values);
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

    /** What changes, one per line, and when it went well. */
    static String describe(Context c, SessionStats.Session s, Map<String, Object> changes) {
        GoodSettings good = load(c);
        if (good == null) {
            return "";
        }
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

    private static void line(Context c, StringBuilder sb, int name, String from, String to) {
        sb.append('\n').append(c.getString(R.string.good_settings_line, c.getString(name), from, to));
    }

    static void show(Activity activity, SessionStats.Session s, Map<String, Object> changes) {
        LimeLog.info("GoodSettings: offering " + changes);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.good_settings_title)
                .setMessage(describe(activity, s, changes) + "\n\n" + activity.getString(R.string.good_settings_ask))
                .setPositiveButton(R.string.good_settings_button, (d, w) -> CodecTestActivity.apply(activity, changes))
                .setNegativeButton(R.string.session_advice_later, null)
                .setNeutralButton(R.string.good_settings_why, (d, w) -> SessionDiagnosisDialog.showLast(activity))
                .create();
        // A stray touch when leaving the stream must not close it unread
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
    }
}
