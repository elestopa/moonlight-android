package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.net.NetCheckDialog;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.lunimbo.video.SyncTrials.Mode;

import org.json.JSONObject;

import java.util.Locale;

/**
 * Sharing the result of "Prepare this device", only if the person says so, once the result is already
 * in front of them and whatever they chose. It carries no ID and nothing about the PC or the games.
 * Whoever already sends the stats isn't asked each time: they are told once, and can say no.
 */
public final class PrepareShare {
    private PrepareShare() {}

    /** Those who send the stats have been told that they now include this: true to send it, false if they said no. */
    static final String WITH_STATS_PREF = "lunimbo_prepare_share_with_stats";
    /** When the last result that was asked about was played, so that it isn't asked twice. */
    static final String LAST_PREF = "lunimbo_prepare_shared";

    public static final String NOTHING = "none", BEST = "best", MIDDLE = "middle", SMOOTHEST = "smoothest";

    /** @param applied one of the above: what they did with the result */
    public static void afterResult(Activity activity, SessionStats.Session s, Mode proposed, String applied) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        if (!AnonymousStats.isAvailable() || activity.isFinishing() || prefs.getLong(LAST_PREF, 0) == s.when) {
            return;
        }
        final JSONObject item;
        try {
            item = build(activity, s, proposed, applied);
        } catch (Exception e) {
            LimeLog.warning("PrepareShare: " + e);
            return;
        }
        prefs.edit().putLong(LAST_PREF, s.when).apply();
        if (!AnonymousStats.isEnabled(activity)) {
            ask(activity, item, R.string.share_title, R.string.share_message, R.string.share_yes, R.string.session_advice_later, false);
        } else if (!prefs.contains(WITH_STATS_PREF)) {
            ask(activity, item, R.string.share_told_title, R.string.share_told, R.string.share_told_ok, R.string.share_told_no, true);
        } else if (prefs.getBoolean(WITH_STATS_PREF, false)) {
            AnonymousStats.sendPrepared(item);
        }
    }

    private static void ask(Activity activity, JSONObject item, int title, int message, int yes, int no, boolean withStats) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(yes, (d, w) -> {
                    if (withStats) {
                        prefs.edit().putBoolean(WITH_STATS_PREF, true).apply();
                    }
                    AnonymousStats.sendPrepared(item);
                })
                .setNegativeButton(no, (d, w) -> {
                    if (withStats) {
                        prefs.edit().putBoolean(WITH_STATS_PREF, false).apply();
                    }
                })
                .setNeutralButton(R.string.share_what, (d, w) -> TvFocus.style(new AlertDialog.Builder(activity)
                        .setTitle(R.string.share_what)
                        .setMessage(readable(item))
                        .setPositiveButton(R.string.presets_back, null)
                        .setOnDismissListener(x -> {
                            if (!activity.isFinishing() && !activity.isDestroyed()) {
                                ask(activity, item, title, message, yes, no, withStats);
                            }
                        })
                        .show()))
                .create();
        // Neither a stray touch nor Back sends anything
        dialog.setCanceledOnTouchOutside(false);
        // On a TV the focus starts on "No": a second press of OK must not send
        dialog.setOnShowListener(d -> AnonymousStats.focusNo(dialog));
        dialog.show();
        TvFocus.style(dialog);
    }

    /** Exactly what is sent, one value per line. */
    static String readable(JSONObject item) {
        StringBuilder sb = new StringBuilder();
        for (java.util.Iterator<String> it = item.keys(); it.hasNext(); ) {
            String key = it.next();
            sb.append(key).append(": ").append(item.opt(key)).append('\n');
        }
        return sb.toString().trim();
    }

    /** Keep PREPARE_FIELDS in stats-server/src/index.js in step with this. */
    static JSONObject build(Context context, SessionStats.Session s, Mode proposed, String applied) throws Exception {
        JSONObject all = AnonymousStats.build(context, s);
        JSONObject item = new JSONObject();
        // The same values, with the same limits, as in the stats of a stream
        for (String key : new String[]{"schema", "app_build", "manufacturer", "model", "soc", "device_type", "android_sdk",
                "resolution", "fps", "codec", "decoder", "network", "rx_fps", "lost_pct", "decode_ms", "display_hz", "tester"}) {
            item.put(key, all.get(key));
        }
        String[] net = NetCheckDialog.lastNumbers(context);
        item.put("net_verdict", net == null ? "none" : net[0]);
        item.put("net_ms", net == null ? -1 : Math.max(0, Math.min(1000, Math.round(Float.parseFloat(net[1])))));
        item.put("net_delays", net == null ? -1 : Math.min(150, Integer.parseInt(net[2])));
        for (Mode m : Mode.values()) {
            if (s.trials.has(m)) {
                item.put(name(m) + "_ms", Math.round(Math.max(0, Math.min(1000, s.trials.delayMs(m))) * 10) / 10.0);
                item.put(name(m) + "_rough", Math.round(s.trials.roughPercent(m)));
            }
        }
        item.put("used", s.syncMode == null ? "other" : name(s.syncMode));
        item.put("proposed", name(proposed));
        item.put("applied", applied);
        return item;
    }

    private static String name(Mode mode) {
        return mode.name().toLowerCase(Locale.ROOT);
    }
}
