package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.preferences.CodecTestActivity;
import com.limelight.lunimbo.setup.DeviceSetup;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.profiles.ProfilesManager;
import com.limelight.lunimbo.setup.DeviceClass;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Messages after a stream about something this device or network does badly, each with a one-press
 * way out. {@link SessionStats#maybeShowAdvice} decides when; {@link SessionVerdict}, whether.
 * Nothing changes unless the person accepts.
 */
final class SessionNotices {
    private SessionNotices() {}

    /** When the last message was shown, whatever it was about. */
    static final String LAST_PREF = "lunimbo_notice_last";
    /** The 1080p120 test was offered once. */
    static final String OFFERED_120_PREF = "lunimbo_120_offered";

    static boolean quietOver(SharedPreferences prefs) {
        return SessionVerdict.quietOver(prefs.getLong(LAST_PREF, 0), System.currentTimeMillis());
    }

    static void markShown(SharedPreferences prefs) {
        prefs.edit().putLong(LAST_PREF, System.currentTimeMillis()).apply();
    }

    /** True if it showed something. */
    static boolean maybeShow(Activity activity, SessionStats.Session ended) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        if (!prefs.getBoolean(SessionStats.ADVICE_PREF_STRING, true)) {
            return false;
        }
        List<SessionStats.Session> history = SessionStats.load(prefs);
        boolean tv = DeviceClass.isTv(activity);

        if (SessionVerdict.balancedWouldHelp(ended) &&
                ended.pacing.equals(PreferenceConfiguration.getSelectedFramePacingName(activity))) {
            return ask(activity, prefs, history, "uneven", ended.when,
                    activity.getString(R.string.session_uneven_title),
                    activity.getString(R.string.session_uneven, Math.round(ended.rttVarMs),
                            SessionStats.pacingName(activity, "latency"), SessionStats.pacingName(activity, "balanced")),
                    PreferenceConfiguration.FRAME_PACING_PREF_STRING, "balanced");
        }
        if (SessionVerdict.highFpsHurts(ended, tv) &&
                inUse(activity, PreferenceConfiguration.FPS_PREF_STRING, PreferenceConfiguration.DEFAULT_FPS,
                        Integer.toString(ended.fps))) {
            Map<String, String> back = backTo60(activity, ended);
            return ask(activity, prefs, history, "tvfps:" + ended.fps, ended.when,
                    activity.getString(R.string.session_tv_fps_title, ended.fps),
                    activity.getString(R.string.session_tv_fps, ended.fps, Math.round(ended.displayHz),
                            Math.round(ended.latencyMs)) + "\n\n" + activity.getString(back.size() > 1 ?
                            R.string.first_try_overloaded_1440 : R.string.first_try_overloaded_60), back);
        }
        int bitrate = SessionVerdict.lowerBitrate(history, ended);
        // Not if that stream used another one: the game's own, or the one for metered networks
        if (bitrate > 0 && ended.bitrateKbps == ProfilesManager.getInstance().getOverlayingSharedPreferences(activity)
                .getInt(PreferenceConfiguration.BITRATE_PREF_STRING, PreferenceConfiguration.getDefaultBitrate(activity))) {
            return ask(activity, prefs, history, "bitrate", ended.when,
                    activity.getString(R.string.session_lost_title),
                    activity.getString(R.string.session_lost, ended.lostPercent,
                            Math.round(ended.bitrateKbps / 1000f), bitrate / 1000),
                    Collections.singletonMap(PreferenceConfiguration.BITRATE_PREF_STRING, bitrate));
        }
        String smaller = tv ? null : SessionVerdict.enoughResolution(history);
        if (smaller != null && ended.panelLines > 0 &&
                inUse(activity, PreferenceConfiguration.RESOLUTION_PREF_STRING,
                        PreferenceConfiguration.DEFAULT_RESOLUTION, ended.resolution)) {
            return ask(activity, prefs, history, "res:" + smaller, ended.when,
                    activity.getString(R.string.session_too_big_title),
                    activity.getString(R.string.session_too_big, DeviceSetup.resolutionLabel(ended.resolution),
                            DeviceSetup.resolutionLabel(smaller), ended.panelLines),
                    PreferenceConfiguration.RESOLUTION_PREF_STRING, smaller);
        }
        if (!prefs.getBoolean(OFFERED_120_PREF, false) &&
                SessionVerdict.worthTrying120(history, DeviceClass.isFireTv(activity))) {
            prefs.edit().putBoolean(OFFERED_120_PREF, true).apply();
            show(new AlertDialog.Builder(activity)
                    .setTitle(R.string.session_try_120_title)
                    .setMessage(activity.getString(R.string.session_try_120, Math.round(ended.latencyMs)))
                    .setPositiveButton(R.string.device_setup_measure, (d, w) ->
                            activity.startActivity(new Intent(activity, CodecTestActivity.class)))
                    .setNegativeButton(R.string.session_advice_later, null));
            return true;
        }
        return false;
    }

    /**
     * What to change to go back to 60 fps. On a Realtek TV that plays HEVC at 1080p also the
     * resolution, to the 1440p it starts with: at 1080p it smears colours, with the same delay.
     */
    static Map<String, String> backTo60(Context context, SessionStats.Session s) {
        Map<String, String> values = new LinkedHashMap<>();
        values.put(PreferenceConfiguration.FPS_PREF_STRING, "60");
        if (SessionVerdict.hevcBelow1440(s) && DeviceClass.isTv(context) && PreferenceConfiguration.isRealtekSoc()) {
            String[] best = PreferenceConfiguration.pickDeviceVideoDefaults(context);
            if (best != null && PreferenceConfiguration.RES_1440P.equals(best[0])) {
                values.put(PreferenceConfiguration.RESOLUTION_PREF_STRING, best[0]);
            }
        }
        return values;
    }

    /** The settings may have changed since that stream. */
    static boolean inUse(Context context, String key, String byDefault, String value) {
        return value.equals(ProfilesManager.getInstance().getOverlayingSharedPreferences(context).getString(key, byDefault));
    }

    private static boolean ask(Activity activity, SharedPreferences prefs, List<SessionStats.Session> history,
                               String topic, long when, String title, String message, String key, String value) {
        return ask(activity, prefs, history, topic, when, title, message, Collections.singletonMap(key, value));
    }

    private static boolean ask(Activity activity, SharedPreferences prefs, List<SessionStats.Session> history,
                               String topic, long when, String title, String message, Map<String, ?> values) {
        String snoozeKey = SessionStats.SNOOZE_PREF_PREFIX + topic;
        if (!SessionStats.snoozeOver(history, SessionStats.readSnooze(prefs, snoozeKey))) {
            return false;
        }
        LimeLog.info("SessionNotices: " + topic + ", offering " + values);
        // Counts as answered from now on, also if it is closed with Back
        prefs.edit().putLong(snoozeKey, when).apply();
        show(new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.session_advice_switch, (d, w) ->
                        CodecTestActivity.apply(activity, values))
                .setNegativeButton(R.string.session_advice_later, null)
                .setNeutralButton(R.string.session_advice_never, (d, w) ->
                        prefs.edit().putBoolean(SessionStats.ADVICE_PREF_STRING, false).apply()));
        return true;
    }

    private static void show(AlertDialog.Builder builder) {
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
    }
}
