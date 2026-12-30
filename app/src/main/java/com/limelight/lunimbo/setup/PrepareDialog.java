package com.limelight.lunimbo.setup;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Toast;

import androidx.preference.PreferenceManager;

import com.limelight.AppView;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.video.MediaCodecDecoderRenderer;
import com.limelight.lunimbo.net.NetCheckDialog;
import com.limelight.lunimbo.stats.PrepareShare;
import com.limelight.lunimbo.stats.SessionStats;
import com.limelight.lunimbo.stats.SyncAdvice;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.lunimbo.video.SyncTrials;
import com.limelight.preferences.CodecTestActivity;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.profiles.ProfilesManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * "Prepare this device": the tests there are, one after the other, and what to change at the end. What
 * the device can decode and how the network is, before playing; how the frames get to the screen, in a
 * real game, because a test video says nothing about it. It picks up where it was left.
 */
public final class PrepareDialog {
    private PrepareDialog() {}

    /** Waiting for a game to finish the preparation. */
    private static final String WAITING_PREF = "lunimbo_prepare_waiting";
    /** Streams that already looked for the answer: looking costs frames, so not for ever. */
    private static final String TRIES_PREF = "lunimbo_prepare_tries";
    static final int MAX_TRIES = 6;
    /** What short games have compared so far, with the video it is of. */
    static final String PARTIAL_PREF = "lunimbo_prepare_partial";
    /** The settings there were before applying the result, to undo it with one press. */
    private static final String UNDO_PREF = "lunimbo_prepare_undo";
    /** The ones it left, to know whether they are still there. */
    private static final String APPLIED_PREF = "lunimbo_prepare_applied";
    /** When it was started again: the streams from before don't count. */
    private static final String SINCE_PREF = "lunimbo_prepare_since";
    private static final long WATCH_MS = 5000;
    /** Without a single stretch to compare after this, something doesn't fit. */
    private static final long NOTHING_MS = 30_000;
    /** Back from the test, to go on with the next step. */
    private static boolean measuring;
    /** The game was opened from here: they expect an answer when they leave, also if it wasn't enough. */
    private static boolean gameOpened;

    /**
     * @param onApplied for Settings, which has to show the new values; null elsewhere
     * @param onMeasure opens the device's test; null for the usual way
     */
    public static void show(Activity activity, Runnable onApplied, Runnable onMeasure) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        show(activity, onApplied, onMeasure, false);
    }

    /** @param played they come from a game opened from here */
    private static void show(Activity activity, Runnable onApplied, Runnable onMeasure, boolean played) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        SessionStats.Session s = lastWithTheseSettings(activity);
        String device = CodecTestActivity.lastResult(activity);
        String network = NetCheckDialog.lastResult(activity);
        boolean canCompare = Build.VERSION.SDK_INT >= 33;
        boolean measured = s != null && s.trials != null;
        boolean compared = measured && SyncAdvice.reliable(s);

        boolean result = compared && !device.isEmpty() && (network != null || !NetCheckDialog.knowsPc());
        // Most phones: 60 fps on a 120 Hz screen. No game would ever finish it
        boolean otherRate = canCompare && !compared && s != null && otherRate(s.fps, s.displayHz);
        prefs.edit().putBoolean(WAITING_PREF, !compared && canCompare && !otherRate).remove(TRIES_PREF).apply();
        if (compared) {
            prefs.edit().remove(PARTIAL_PREF).apply();
        }

        StringBuilder msg = new StringBuilder();
        msg.append(step(activity, 1, R.string.prepare_device, !device.isEmpty())).append('\n')
                .append(device.isEmpty() ? activity.getString(R.string.prepare_device_pending) :
                        activity.getString(R.string.prepare_device_done, DeviceSetup.videoInUse(activity)))
                .append("\n\n").append(step(activity, 2, R.string.prepare_network, network != null)).append('\n')
                .append(network != null ? network : activity.getString(NetCheckDialog.knowsPc() ?
                        R.string.prepare_network_pending : R.string.prepare_network_no_pc))
                .append("\n\n").append(!canCompare ?
                        activity.getString(R.string.prepare_step_not_here, 3, activity.getString(R.string.prepare_game)) :
                        otherRate ? activity.getString(R.string.prepare_step_not_needed, 3, activity.getString(R.string.prepare_game)) :
                        step(activity, 3, R.string.prepare_game, compared)).append('\n');
        if (s != null) {
            msg.append(activity.getString(R.string.prepare_game_arrived, s.flow.receivedFps, s.fps, s.lostPercent,
                    s.decodeMs)).append('\n');
        }
        if (result) {
            showResult(activity, prefs, s, msg, onApplied, onMeasure);
            return;
        }
        if (compared) {
            msg.append(activity.getString(R.string.prepare_game_compared));
        } else if (otherRate) {
            msg.append(activity.getString(R.string.prepare_game_other_rate, s.fps, Math.round(s.displayHz)));
        } else {
            if (measured || played) {
                msg.append(activity.getString(s != null && !SyncAdvice.reliable(s) ? R.string.prepare_game_bad :
                        prefs.contains(PARTIAL_PREF) ? R.string.prepare_game_more : R.string.prepare_game_few)).append('\n');
            }
            msg.append(activity.getString(canCompare ? R.string.prepare_game_pending : R.string.prepare_game_old_android));
        }

        AlertDialog.Builder b = new AlertDialog.Builder(activity).setTitle(R.string.prepare_title);
        if (device.isEmpty()) {
            b.setPositiveButton(R.string.prepare_start, (d, w) -> start(activity, onMeasure));
        } else if (network == null && NetCheckDialog.knowsPc()) {
            b.setPositiveButton(R.string.net_check_button, (d, w) ->
                    NetCheckDialog.startWithLastPc(activity, () -> show(activity, onApplied, onMeasure)));
        } else if (!compared && canCompare && !otherRate && NetCheckDialog.lastPc() != null) {
            b.setPositiveButton(R.string.prepare_choose_game, (d, w) -> openGames(activity));
        }
        if (!device.isEmpty() && (!canCompare || otherRate)) {
            // Elsewhere it is next to the result, which never comes without the game
            b.setNeutralButton(R.string.prepare_again, (d, w) -> startAgain(activity, prefs, onMeasure));
        }
        open(b.setMessage(msg).setNegativeButton(R.string.presets_close, null).create());
    }

    /** Clearly another rate, and not one that the screen lowers for a while: 110 Hz with 120 fps isn't. */
    static boolean otherRate(int fps, float hz) {
        return fps > 0 && hz > 0 && Math.abs(hz - fps) > fps * 0.15f;
    }

    private static void startAgain(Activity activity, SharedPreferences prefs, Runnable onMeasure) {
        NetCheckDialog.forgetResult(activity);
        prefs.edit().putLong(SINCE_PREF, System.currentTimeMillis())
                .putBoolean(WAITING_PREF, true).remove(TRIES_PREF).remove(PARTIAL_PREF).apply();
        start(activity, onMeasure);
    }

    private static void start(Activity activity, Runnable onMeasure) {
        measuring = true;
        if (onMeasure != null) {
            onMeasure.run();
        } else {
            activity.startActivity(new Intent(activity, CodecTestActivity.class));
        }
    }

    /** The device's test was opened from here: it starts by itself and only stops if there is something to decide. */
    public static boolean isMeasuring() {
        return measuring;
    }

    /** Whether the stream that ends now was opened from here. */
    public static boolean isGameOpened() {
        return gameOpened;
    }

    private static void openGames(Activity activity) {
        String[] pc = NetCheckDialog.lastPc();
        if (pc != null) {
            gameOpened = true;
            activity.startActivity(new Intent(activity, AppView.class).putExtra(AppView.UUID_EXTRA, pc[0])
                    .putExtra(AppView.NAME_EXTRA, pc[1]));
        }
    }

    /** When a stream starts: whether it has to compare the ways to show the frames. */
    public static boolean takesPart(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (!prefs.getBoolean(WAITING_PREF, false)) {
            return false;
        }
        int tries = prefs.getInt(TRIES_PREF, 0);
        if (tries >= MAX_TRIES) {
            LimeLog.info("Prepare: no answer after " + tries + " streams, not looking any more");
            prefs.edit().putBoolean(WAITING_PREF, false).remove(TRIES_PREF).apply();
            return false;
        }
        prefs.edit().putInt(TRIES_PREF, tries + 1).apply();
        return true;
    }

    public interface Decoder {
        MediaCodecDecoderRenderer get();
    }

    /**
     * During the game: says that it measures and that the picture may suffer meanwhile, and then, as soon as it
     * knows, how it went. If nothing can be measured it says so too, instead of leaving them waiting.
     */
    public static void watchGame(Activity game, Handler handler, Decoder source) {
        if (!PreferenceManager.getDefaultSharedPreferences(game).getBoolean(WAITING_PREF, false)) {
            return;
        }
        handler.postDelayed(new Runnable() {
            private int before = -1;
            private long waitedMs;

            @Override
            public void run() {
                MediaCodecDecoderRenderer decoder = source.get();
                if (game.isFinishing() || game.isDestroyed() || decoder == null) {
                    return;
                }
                int seconds = decoder.getSyncTrialSeconds();
                if (seconds < 0) {
                    return; // These settings can't be compared
                }
                SyncTrials.Result result = decoder.getSyncTrials();
                if (result != null) {
                    say(game, enough(result, decoder.getSyncMode()));
                    return;
                }
                if (before < 0) {
                    before = seconds;
                    say(game, R.string.prepare_game_measuring);
                }
                waitedMs += WATCH_MS;
                if (decoder.isSyncTrialAtOtherRate()) {
                    // Nothing they can do in the game changes it, so not what is said below
                    say(game, R.string.prepare_game_other_rate_now);
                    return;
                }
                if (waitedMs == NOTHING_MS && seconds == before) {
                    say(game, R.string.prepare_game_nothing);
                }
                handler.postDelayed(this, WATCH_MS);
            }
        }, WATCH_MS);
    }

    static int enough(SyncTrials.Result result, SyncTrials.Mode used) {
        return result.has(used) && !result.isSmooth(used) ? R.string.prepare_game_rough : R.string.prepare_game_enough;
    }

    private static void say(Activity game, int text) {
        Toast.makeText(game, text, Toast.LENGTH_LONG).show();
    }

    private static String partialKey(String resolution, int fps, String decoder) {
        return resolution + "@" + fps + " " + (decoder == null ? "" : decoder) + "\n";
    }

    /** What earlier short games already compared with the same video; null if nothing. */
    public static String partial(Context context, String resolution, int fps, String decoder) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        String kept = prefs.getString(PARTIAL_PREF, "");
        String key = partialKey(resolution, fps, decoder);
        return prefs.getBoolean(WAITING_PREF, false) && kept.startsWith(key) ? kept.substring(key.length()) : null;
    }

    /** At the end of a stream. One with cuts or losses adds nothing, and what there was stays. */
    public static void keepPartial(Context context, SessionStats.Session s, String state) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        if (state != null && !state.isEmpty() && prefs.getBoolean(WAITING_PREF, false) && SyncAdvice.reliable(s)) {
            prefs.edit().putString(PARTIAL_PREF, partialKey(s.resolution, s.fps, s.decoder) + state).apply();
        }
    }

    private static void open(AlertDialog dialog) {
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
    }

    /** For the tests. */
    static final String OPTIONS_TAG = "prepare_options";

    /**
     * The end: best latency, in between or smoothest, with what each one gives on this device, and the way
     * back if it was already applied. The names of the settings are only in the details.
     */
    private static void showResult(Activity activity, SharedPreferences prefs, SessionStats.Session s,
                                   CharSequence steps, Runnable onApplied, Runnable onMeasure) {
        Map<SyncTrials.Mode, Integer> options = SyncAdvice.options(activity, s);
        SyncTrials.Mode best = options.keySet().iterator().next();
        List<SyncTrials.Mode> modes = new ArrayList<>(options.keySet());
        Map<String, Object> before = undoable(activity, prefs);

        if (modes.size() == 1 && before == null && SyncAdvice.inUse(activity, best, s)) {
            // Nothing to choose: only that it is fine
            open(new AlertDialog.Builder(activity)
                    .setTitle(R.string.prepare_title)
                    .setMessage(activity.getString(R.string.prepare_all_set, SyncAdvice.numbers(activity, s, best)))
                    .setPositiveButton(R.string.presets_close, (d, w) ->
                            PrepareShare.afterResult(activity, s, best, PrepareShare.NOTHING))
                    .setNeutralButton(R.string.prepare_details, (d, w) ->
                            showDetails(activity, prefs, s, modes, options, steps, onApplied, onMeasure))
                    .create());
            return;
        }

        RadioGroup group = new RadioGroup(activity);
        group.setTag(OPTIONS_TAG);
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        group.setPadding(pad, pad / 4, pad, 0);
        int checked = 0;
        for (int i = 0; i < modes.size(); i++) {
            SyncTrials.Mode m = modes.get(i);
            boolean now = SyncAdvice.inUse(activity, m, s);
            String name = activity.getString(options.get(m));
            if (now) {
                name = activity.getString(R.string.presets_in_use, name);
            } else if (m == best && modes.size() > 1) {
                name = activity.getString(R.string.prepare_recommended, name);
            }
            addOption(group, i, name + "\n" + activity.getString(info(options.get(m))) + "\n" +
                    SyncAdvice.numbers(activity, s, m));
            if (now && SyncAdvice.prefersSmooth(prefs)) {
                checked = i; // Their own choice, from the last time
            }
        }
        if (before != null) {
            addOption(group, modes.size(), activity.getString(R.string.prepare_undo));
        }
        group.check(checked);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(group);

        open(new AlertDialog.Builder(activity)
                .setTitle(R.string.prepare_title)
                .setMessage(SyncAdvice.inUse(activity, best, s) ? R.string.prepare_ready : R.string.prepare_best)
                .setView(scroll)
                .setPositiveButton(R.string.prepare_apply, (d, w) -> {
                    int which = group.getCheckedRadioButtonId();
                    if (which == modes.size() && before != null) {
                        undo(activity, prefs, before, onApplied);
                        return;
                    }
                    SyncTrials.Mode mode = modes.get(Math.max(0, which));
                    boolean change = !SyncAdvice.inUse(activity, mode, s);
                    if (change) {
                        apply(activity, prefs, mode, mode != best, onApplied);
                    }
                    PrepareShare.afterResult(activity, s, best, !change ? PrepareShare.NOTHING : mode == best ?
                            PrepareShare.BEST : options.get(mode) == R.string.prepare_middle ?
                            PrepareShare.MIDDLE : PrepareShare.SMOOTHEST);
                })
                .setNegativeButton(R.string.presets_close, (d, w) ->
                        PrepareShare.afterResult(activity, s, best, PrepareShare.NOTHING))
                .setNeutralButton(R.string.prepare_details, (d, w) ->
                        showDetails(activity, prefs, s, modes, options, steps, onApplied, onMeasure))
                .create());
    }

    private static void showDetails(Activity activity, SharedPreferences prefs, SessionStats.Session s,
                                    List<SyncTrials.Mode> modes, Map<SyncTrials.Mode, Integer> options,
                                    CharSequence steps, Runnable onApplied, Runnable onMeasure) {
        StringBuilder msg = new StringBuilder(steps).append('\n').append(SyncAdvice.table(activity, s))
                .append('\n').append(activity.getString(R.string.sync_calculated));
        for (SyncTrials.Mode m : modes) {
            msg.append("\n\n").append(activity.getString(options.get(m))).append('\n')
                    .append(SyncAdvice.settings(activity, m));
        }
        boolean[] again = {false};
        TvFocus.style(new AlertDialog.Builder(activity)
                .setTitle(R.string.prepare_details)
                .setMessage(msg)
                .setPositiveButton(R.string.presets_back, null)
                .setNeutralButton(R.string.prepare_again, (x, y) -> {
                    again[0] = true;
                    startAgain(activity, prefs, onMeasure);
                })
                .setOnDismissListener(x -> {
                    if (!again[0] && !activity.isFinishing() && !activity.isDestroyed()) {
                        showResult(activity, prefs, s, steps, onApplied, onMeasure);
                    }
                })
                .show());
    }

    private static int info(int name) {
        return name == R.string.prepare_sooner ? R.string.prepare_sooner_info :
                name == R.string.prepare_middle ? R.string.prepare_middle_info : R.string.prepare_smoother_info;
    }

    private static void addOption(RadioGroup group, int id, String text) {
        RadioButton button = new RadioButton(group.getContext());
        button.setId(id);
        button.setText(text);
        int pad = Math.round(8 * group.getResources().getDisplayMetrics().density);
        button.setPadding(pad, pad, pad, pad);
        group.addView(button, new RadioGroup.LayoutParams(RadioGroup.LayoutParams.MATCH_PARENT,
                RadioGroup.LayoutParams.WRAP_CONTENT));
    }

    private static void apply(Activity activity, SharedPreferences prefs, SyncTrials.Mode mode, boolean smooth,
                              Runnable onApplied) {
        String before = SyncAdvice.snapshot(activity);
        CodecTestActivity.apply(activity, SyncAdvice.values(mode));
        prefs.edit().putString(UNDO_PREF, before).putString(APPLIED_PREF, SyncAdvice.snapshot(activity)).apply();
        SyncAdvice.rememberChoice(prefs, smooth);
        LimeLog.info("Prepare: applied " + mode);
        if (onApplied != null) {
            onApplied.run();
        }
    }

    /** The settings from before applying the result; null if they were changed by hand since, which counts more. */
    private static Map<String, Object> undoable(Activity activity, SharedPreferences prefs) {
        return SyncAdvice.snapshot(activity).equals(prefs.getString(APPLIED_PREF, null)) ?
                SyncAdvice.fromSnapshot(prefs.getString(UNDO_PREF, "")) : null;
    }

    private static void undo(Activity activity, SharedPreferences prefs, Map<String, Object> before, Runnable onApplied) {
        CodecTestActivity.apply(activity, before);
        prefs.edit().remove(UNDO_PREF).remove(APPLIED_PREF).apply();
        SyncAdvice.rememberChoice(prefs, false);
        LimeLog.info("Prepare: undone");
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
        long since = PreferenceManager.getDefaultSharedPreferences(activity).getLong(SINCE_PREF, 0);
        return s != null && s.when >= since && s.resolution.equals(p.getString(PreferenceConfiguration.RESOLUTION_PREF_STRING,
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
        if (NetCheckDialog.lastResult(activity) == null && NetCheckDialog.knowsPc()) {
            NetCheckDialog.startWithLastPc(activity, () -> show(activity, onApplied, onMeasure));
        } else {
            show(activity, onApplied, onMeasure);
        }
        return true;
    }

    /** After a stream, if the preparation was only waiting for it. True if it showed the result. */
    public static boolean maybeFinish(Activity activity, SessionStats.Session ended) {
        if (ended == null) {
            return false;
        }
        boolean expected = gameOpened;
        gameOpened = false;
        if (!expected && (ended.trials == null || !SyncAdvice.reliable(ended)) ||
                !PreferenceManager.getDefaultSharedPreferences(activity).getBoolean(WAITING_PREF, false) ||
                !expected && lastWithTheseSettings(activity) == null) {
            return false;
        }
        show(activity, null, null, expected);
        return true;
    }
}
