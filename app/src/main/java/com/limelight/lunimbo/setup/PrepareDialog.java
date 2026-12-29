package com.limelight.lunimbo.setup;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.preference.PreferenceManager;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.net.NetCheckDialog;
import com.limelight.lunimbo.stats.SessionStats;
import com.limelight.lunimbo.stats.SyncAdvice;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.lunimbo.video.SyncTrials;
import com.limelight.preferences.CodecTestActivity;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.profiles.ProfilesManager;

/**
 * "Prepare this device": the tests there are, one after the other, and what to change at the end. What
 * the device can decode and how the network is, before playing; how the frames get to the screen, in a
 * real game, because a test video says nothing about it. It picks up where it was left.
 */
public final class PrepareDialog {
    private PrepareDialog() {}

    /** Waiting for a game to finish the preparation. */
    private static final String WAITING_PREF = "lunimbo_prepare_waiting";
    /** Back from the test, to go on with the next step. */
    private static boolean measuring;

    /**
     * @param onApplied for Settings, which has to show the new values; null elsewhere
     * @param onMeasure opens the device's test; null for the usual way
     */
    public static void show(Activity activity, Runnable onApplied, Runnable onMeasure) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        SessionStats.Session s = lastWithTheseSettings(activity);
        String device = CodecTestActivity.lastResult(activity);
        String network = NetCheckDialog.lastResult(activity);
        boolean canCompare = Build.VERSION.SDK_INT >= 33;
        boolean compared = s != null && s.trials != null;

        StringBuilder msg = new StringBuilder();
        msg.append(step(activity, 1, R.string.prepare_device, !device.isEmpty())).append('\n')
                .append(device.isEmpty() ? activity.getString(R.string.prepare_device_pending) :
                        activity.getString(R.string.prepare_device_done, DeviceSetup.videoInUse(activity)))
                .append("\n\n").append(step(activity, 2, R.string.prepare_network, network != null)).append('\n')
                .append(network != null ? network : activity.getString(NetCheckDialog.knowsPc() ?
                        R.string.prepare_network_pending : R.string.prepare_network_no_pc))
                .append("\n\n").append(step(activity, 3, R.string.prepare_game, s != null && (compared || !canCompare))).append('\n');
        if (s != null) {
            msg.append(activity.getString(R.string.prepare_game_arrived, s.flow.receivedFps, s.fps, s.lostPercent,
                    s.decodeMs)).append('\n');
        }
        if (compared) {
            msg.append(SyncAdvice.table(activity, s)).append('\n').append(activity.getString(R.string.sync_calculated));
        } else {
            msg.append(activity.getString(canCompare ? R.string.prepare_game_pending : R.string.prepare_game_old_android));
        }

        AlertDialog.Builder b = new AlertDialog.Builder(activity).setTitle(R.string.prepare_title);
        if (device.isEmpty()) {
            b.setPositiveButton(R.string.presets_measure, (d, w) -> {
                measuring = true;
                if (onMeasure != null) {
                    onMeasure.run();
                } else {
                    activity.startActivity(new Intent(activity, CodecTestActivity.class));
                }
            });
        } else if (network == null && NetCheckDialog.knowsPc()) {
            b.setPositiveButton(R.string.net_check_button, (d, w) ->
                    NetCheckDialog.startWithLastPc(activity, () -> show(activity, onApplied, onMeasure)));
        } else if (compared) {
            finish(activity, prefs, s, msg, b, onApplied);
        }
        prefs.edit().putBoolean(WAITING_PREF, !compared && canCompare).apply();
        AlertDialog dialog = b.setMessage(msg)
                .setNegativeButton(R.string.presets_close, null)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
    }

    /** What to turn on and off, and the buttons to do it. */
    private static void finish(Activity activity, SharedPreferences prefs, SessionStats.Session s, StringBuilder msg,
                               AlertDialog.Builder b, Runnable onApplied) {
        SyncTrials.Mode best = SyncAdvice.best(s), smoothest = SyncAdvice.smoothest(s);
        boolean ready = SyncAdvice.inUse(activity, best, s);
        msg.append("\n\n").append(activity.getString(ready ? R.string.prepare_ready : R.string.prepare_best)).append('\n')
                .append(SyncAdvice.settings(activity, best));
        if (!ready) {
            b.setPositiveButton(R.string.device_setup_use, (d, w) -> apply(activity, prefs, best, false, onApplied));
        }
        if (smoothest != best && !SyncAdvice.inUse(activity, smoothest, s)) {
            msg.append("\n\n").append(activity.getString(R.string.prepare_smoother)).append('\n')
                    .append(SyncAdvice.settings(activity, smoothest));
            b.setNeutralButton(R.string.preset_smoother, (d, w) -> apply(activity, prefs, smoothest, true, onApplied));
        }
    }

    private static void apply(Activity activity, SharedPreferences prefs, SyncTrials.Mode mode, boolean smooth,
                              Runnable onApplied) {
        CodecTestActivity.apply(activity, SyncAdvice.values(mode));
        SyncAdvice.rememberChoice(prefs, smooth);
        LimeLog.info("Prepare: applied " + mode);
        if (onApplied != null) {
            onApplied.run();
        }
    }

    private static String step(Activity activity, int number, int name, boolean done) {
        return activity.getString(done ? R.string.prepare_step_done : R.string.prepare_step, number, activity.getString(name));
    }

    /** The last stream, unless the resolution or the frame rate have changed since: it would say nothing of the new ones. */
    private static SessionStats.Session lastWithTheseSettings(Activity activity) {
        SessionStats.Session s = SessionStats.last(activity);
        SharedPreferences p = ProfilesManager.getInstance().getOverlayingSharedPreferences(activity);
        return s != null && s.resolution.equals(p.getString(PreferenceConfiguration.RESOLUTION_PREF_STRING,
                PreferenceConfiguration.DEFAULT_RESOLUTION)) && Integer.toString(s.fps).equals(
                p.getString(PreferenceConfiguration.FPS_PREF_STRING, PreferenceConfiguration.DEFAULT_FPS)) ? s : null;
    }

    /** Back from the device's test, if it was opened from here. True if it goes on. */
    public static boolean continueAfterTest(Activity activity, Runnable onApplied, Runnable onMeasure) {
        if (!measuring) {
            return false;
        }
        measuring = false;
        // Left halfway: not again at once
        if (CodecTestActivity.lastResult(activity).isEmpty()) {
            return false;
        }
        show(activity, onApplied, onMeasure);
        return true;
    }

    /** After a stream, if the preparation was only waiting for it. True if it showed the result. */
    public static boolean maybeFinish(Activity activity, SessionStats.Session ended) {
        if (ended == null || ended.trials == null ||
                !PreferenceManager.getDefaultSharedPreferences(activity).getBoolean(WAITING_PREF, false) ||
                lastWithTheseSettings(activity) == null) {
            return false;
        }
        show(activity, null, null);
        return true;
    }
}
