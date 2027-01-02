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
import com.limelight.lunimbo.ui.TvPictureNotice;
import com.limelight.lunimbo.video.SyncTrials;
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
 * Suggestions after a stream that could run better on this device, each with a one-press way. What went
 * wrong is told first, by {@link SessionDiagnosisDialog}. {@link SessionStats#maybeShowAdvice} decides
 * when; {@link SessionVerdict}, whether.
 * Nothing changes unless the person accepts.
 */
final class SessionNotices {
    private SessionNotices() {}

    /** When the last message was shown, whatever it was about. */
    static final String LAST_PREF = "lunimbo_notice_last";
    /** The 1080p120 test was offered once. */
    static final String OFFERED_120_PREF = "lunimbo_120_offered";
    /** The 4K60 test was offered once. */
    static final String OFFERED_4K_PREF = "lunimbo_4k_offered";
    /** The test was offered once because the output has 120 Hz. */
    static final String OFFERED_120_OUTPUT_PREF = "lunimbo_120_output_offered";
    /** The test was offered once because decoding is slow. */
    static final String OFFERED_CODEC_PREF = "lunimbo_codec_offered";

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
        SyncTrials.Mode sync = SyncAdvice.offer(activity, prefs, ended);
        if (sync != null && ask(activity, prefs, history, "sync:" + sync, ended.when,
                activity.getString(R.string.sync_offer_title),
                activity.getString(R.string.sync_offer, SyncAdvice.numbers(activity, ended, ended.syncMode),
                        SyncAdvice.numbers(activity, ended, sync)) + "\n\n" +
                        activity.getString(R.string.sync_calculated) + "\n\n" +
                        activity.getString(R.string.sync_offer_change) + "\n" + SyncAdvice.settings(activity, sync),
                SyncAdvice.values(sync))) {
            return true;
        }
        // Before the next one: this was measured on the TVs it is offered on
        if (offersBalanced(activity, ended) &&
                ask(activity, prefs, history, MISSED_TOPIC, ended.when,
                        activity.getString(R.string.session_missed_title),
                        missedFrames(activity, ended),
                        PreferenceConfiguration.FRAME_PACING_PREF_STRING, "balanced")) {
            return true;
        }
        if (SessionVerdict.oneFramePerRefreshWouldHelp(ended) &&
                PreferenceConfiguration.isOneFramePerRefreshOff(activity) &&
                ended.pacing.equals(PreferenceConfiguration.getSelectedFramePacingName(activity)) &&
                ask(activity, prefs, history, "onerefresh", ended.when,
                        activity.getString(R.string.session_one_per_refresh_title),
                        activity.getString(R.string.session_one_per_refresh, Math.round(ended.sharedRefreshPercent)),
                        PreferenceConfiguration.oneFramePerRefreshOn())) {
            return true;
        }
        if (TvPictureNotice.maybeShow(activity)) {
            return true;
        }
        // First, sharpness: with a strong device and PC, 4K60 is what most people can use
        if (!prefs.getBoolean(OFFERED_4K_PREF, false) && SessionVerdict.worthTrying4k(ended) &&
                PreferenceConfiguration.outputTakes4k60(activity)) {
            prefs.edit().putBoolean(OFFERED_4K_PREF, true).apply();
            offerTest(activity, R.string.session_try_4k_title,
                    activity.getString(R.string.session_try_4k, DeviceSetup.resolutionLabel(ended.resolution)),
                    CodecTestActivity.intentFor4k(activity));
            return true;
        }
        // Not to somebody who plays well at 4K60 on an output that only has 120 Hz at 1080p
        if (!prefs.getBoolean(OFFERED_120_OUTPUT_PREF, false) && SessionVerdict.worthTrying120Output(ended) &&
                PreferenceConfiguration.outputTakes120At(activity, ended.resolution)) {
            prefs.edit().putBoolean(OFFERED_120_OUTPUT_PREF, true).putBoolean(OFFERED_120_PREF, true).apply();
            offerTest(activity, R.string.session_try_120_output_title,
                    activity.getString(R.string.session_try_120_output, ended.fps));
            return true;
        }
        // Once, and not to somebody who has already measured
        int decodeMs = prefs.getBoolean(OFFERED_CODEC_PREF, false) || !CodecTestActivity.lastResult(activity).isEmpty() ?
                0 : SessionVerdict.slowDecoderMs(history);
        if (decodeMs > 0) {
            // The same test answers about 120 fps too
            prefs.edit().putBoolean(OFFERED_CODEC_PREF, true).putBoolean(OFFERED_120_PREF, true).apply();
            int fps = history.get(history.size() - 1).fps;
            offerTest(activity, R.string.session_slow_decoder_title,
                    activity.getString(R.string.session_slow_decoder, decodeMs, Math.round(1000f / fps), fps));
            return true;
        }
        boolean fireTv = DeviceClass.isFireTv(activity);
        // Not on Realtek: on a TCL 1080p120 took 246 ms, against 51-58 at 60
        if (!prefs.getBoolean(OFFERED_120_PREF, false) &&
                SessionVerdict.worthTrying120(history, fireTv || tv && !PreferenceConfiguration.isRealtekSoc())) {
            prefs.edit().putBoolean(OFFERED_120_PREF, true).apply();
            String message = activity.getString(fireTv ? R.string.session_try_120 : R.string.session_try_120_tv,
                    Math.round(ended.latencyMs));
            offerTest(activity, R.string.session_try_120_title, SessionVerdict.above1080(ended) ?
                    message + "\n\n" + activity.getString(R.string.codec_test_extra_120_lower) : message);
            return true;
        }
        return false;
    }

    private static void offerTest(Activity activity, int title, String message) {
        offerTest(activity, title, message, new Intent(activity, CodecTestActivity.class));
    }

    private static void offerTest(Activity activity, int title, String message, Intent test) {
        LimeLog.info("SessionNotices: offering the test: " + activity.getString(title));
        show(new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.device_setup_measure, (d, w) ->
                        activity.startActivity(test))
                .setNegativeButton(R.string.session_advice_later, null));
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

    static final String MISSED_TOPIC = "missed";

    /** Balanced, for the few frames that "lowest latency" didn't show, where Balanced is what suits the device. */
    static boolean offersBalanced(Context context, SessionStats.Session s) {
        return SessionVerdict.balancedWouldShowMore(s) &&
                "balanced".equals(PreferenceConfiguration.recommendedFramePacing(context)) &&
                s.pacing.equals(PreferenceConfiguration.getSelectedFramePacingName(context));
    }

    static String missedFrames(Context context, SessionStats.Session s) {
        return context.getString(R.string.session_missed, s.flow.receivedFps, s.flow.shownFps,
                SessionStats.pacingName(context, "latency"), SessionStats.pacingName(context, "balanced"));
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
        // On a Poco X6 Pro one closed 2 seconds after leaving a game, with a touch or a key still being handled:
        // a stray touch around it is the likely reason, as in SessionDiagnosisDialog
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnCancelListener(d -> LimeLog.warning("SessionNotices: closed with Back"));
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
    }
}
