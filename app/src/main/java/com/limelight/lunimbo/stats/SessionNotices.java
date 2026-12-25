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
import java.util.List;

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
            return ask(activity, prefs, history, "tvfps:" + ended.fps, ended.when,
                    activity.getString(R.string.session_tv_fps_title, ended.fps),
                    activity.getString(R.string.session_tv_fps, ended.fps, Math.round(ended.displayHz),
                            Math.round(ended.latencyMs)),
                    PreferenceConfiguration.FPS_PREF_STRING, "60");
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

    /** The settings may have changed since that stream. */
    private static boolean inUse(Context context, String key, String byDefault, String value) {
        return value.equals(ProfilesManager.getInstance().getOverlayingSharedPreferences(context).getString(key, byDefault));
    }

    private static boolean ask(Activity activity, SharedPreferences prefs, List<SessionStats.Session> history,
                               String topic, long when, String title, String message, String key, String value) {
        String snoozeKey = SessionStats.SNOOZE_PREF_PREFIX + topic;
        if (!SessionStats.snoozeOver(history, SessionStats.readSnooze(prefs, snoozeKey))) {
            return false;
        }
        LimeLog.info("SessionNotices: " + topic + ", offering " + value);
        // Counts as answered from now on, also if it is closed with Back
        prefs.edit().putLong(snoozeKey, when).apply();
        show(new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.session_advice_switch, (d, w) ->
                        CodecTestActivity.apply(activity, Collections.singletonMap(key, value)))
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
