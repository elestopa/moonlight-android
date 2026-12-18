package com.limelight.preferences;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.preference.PreferenceManager;

import com.limelight.BuildConfig;
import com.limelight.LimeLog;
import com.limelight.utils.DeviceClass;
import com.limelight.utils.DeviceReport;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Calendar;

/**
 * Phase 2 of the stats: anonymous and only if the user ticks the box (off by default).
 *
 * After each stream it sends one small JSON with the device model and chip, the Android and
 * Diana versions, the video settings and the measured latency, frames shown and frames lost,
 * and whether it ran over Wi-Fi or cable. Never the IP (the receiver doesn't store it), the PC
 * name or address, the games, the user's accounts or any ID that ties two sends together.
 *
 * With the same box ticked, it also sends at most one tiny "used today" ping a day (Diana build,
 * device type, and whether it's the first one this week or this month), so the summary can count
 * active installs without any ID. A device marked "for testing" (the developer's) flags both
 * kinds of sends, and the summary leaves them out.
 *
 * The receiver is the Cloudflare Worker in stats-server/. Its address is set at build time
 * (DIANA_STATS_URL, see stats-server/README.md); without one the option is hidden and nothing
 * is ever sent.
 */
public final class AnonymousStats {
    private AnonymousStats() {}

    static final String PREF_STRING = "checkbox_anonymous_stats";
    static final String TESTER_PREF_STRING = "checkbox_stats_tester";
    private static final String PING_DAY_PREF = "diana_stats_ping_day";
    private static final String PING_WEEK_PREF = "diana_stats_ping_week";
    private static final String PING_MONTH_PREF = "diana_stats_ping_month";
    private static final String QUEUE_PREF = "diana_anonymous_stats_queue";
    /** Sends that failed (offline, server down) wait here for the next stream. */
    private static final int MAX_QUEUE = 10;
    private static final int TIMEOUT_MS = 8000;
    static final int SCHEMA = 1;

    /** True when this build knows where to send. Otherwise the option isn't shown at all. */
    public static boolean isAvailable() {
        return BuildConfig.STATS_URL != null && BuildConfig.STATS_URL.startsWith("https://");
    }

    public static boolean isEnabled(Context context) {
        return isAvailable() && PreferenceManager.getDefaultSharedPreferences(context).getBoolean(PREF_STRING, false);
    }

    static void setEnabled(Context context, boolean enabled) {
        SharedPreferences.Editor ed = PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putBoolean(PREF_STRING, enabled);
        if (!enabled) {
            ed.remove(QUEUE_PREF);
        }
        ed.apply();
    }

    /** Set once the version entry in Settings has been pressed 7 times: shows the tester box */
    static final String TESTER_UNLOCKED_PREF = "stats_tester_unlocked";

    /** The tester box is hidden from the public: only shown once unlocked, or if it was already ticked */
    static boolean isTesterOptionVisible(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return prefs.getBoolean(TESTER_UNLOCKED_PREF, false) || prefs.getBoolean(TESTER_PREF_STRING, false);
    }

    static void unlockTesterOption(Context context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean(TESTER_UNLOCKED_PREF, true).apply();
    }

    static boolean isTester(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getBoolean(TESTER_PREF_STRING, false);
    }

    /**
     * At most once a day, on a background thread: "this install was used today". Does nothing
     * unless the box is ticked. Called when Diana's main screen opens.
     */
    public static void maybePingInBackground(Context context) {
        if (!isEnabled(context)) {
            return;
        }
        final Context app = context.getApplicationContext();
        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(app);
        Calendar now = Calendar.getInstance();
        final String day = String.format(java.util.Locale.ROOT, "%04d-%02d-%02d",
                now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
        if (day.equals(prefs.getString(PING_DAY_PREF, ""))) {
            return;
        }
        // Weeks from Monday, like the receiver's summary
        Calendar monday = (Calendar) now.clone();
        monday.setFirstDayOfWeek(Calendar.MONDAY);
        int back = (monday.get(Calendar.DAY_OF_WEEK) + 5) % 7; // Monday 0 ... Sunday 6
        monday.add(Calendar.DAY_OF_MONTH, -back);
        final String week = String.format(java.util.Locale.ROOT, "%04d-%02d-%02d",
                monday.get(Calendar.YEAR), monday.get(Calendar.MONTH) + 1, monday.get(Calendar.DAY_OF_MONTH));
        final String month = day.substring(0, 7);

        new Thread(() -> {
            try {
                JSONObject ping = new JSONObject()
                        .put("schema", SCHEMA)
                        .put("app_build", BuildConfig.DIANA_BUILD)
                        .put("device_type", deviceType(app))
                        .put("new_week", !week.equals(prefs.getString(PING_WEEK_PREF, "")))
                        .put("new_month", !month.equals(prefs.getString(PING_MONTH_PREF, "")))
                        .put("tester", isTester(app));
                // Only mark the day as done once the receiver has it (or refused it for good)
                if (post(ping, pingUrl()) && isEnabled(app)) {
                    prefs.edit()
                            .putString(PING_DAY_PREF, day)
                            .putString(PING_WEEK_PREF, week)
                            .putString(PING_MONTH_PREF, month)
                            .apply();
                }
            } catch (Exception e) {
                LimeLog.warning("AnonymousStats: " + e);
            }
        }, "AnonymousStatsPing").start();
    }

    /** STATS_URL ends in /v1/session; the ping goes next to it. */
    static String pingUrl() {
        String url = BuildConfig.STATS_URL;
        int i = url.lastIndexOf("/v1/session");
        return (i >= 0 ? url.substring(0, i) : url.replaceAll("/+$", "")) + "/v1/ping";
    }

    private static String deviceType(Context context) {
        return DeviceClass.isFireTv(context) ? "firetv" : DeviceClass.isTv(context) ? "tv" :
                context.getResources().getConfiguration().smallestScreenWidthDp >= 600 ? "tablet" : "phone";
    }

    /** Called on a background thread after each stream. Does nothing unless the box is ticked. */
    static void maybeSend(Context context, SessionStats.Session s) {
        if (!isEnabled(context)) {
            return;
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        JSONArray queue;
        try {
            queue = new JSONArray(prefs.getString(QUEUE_PREF, "[]"));
        } catch (Exception e) {
            queue = new JSONArray();
        }
        try {
            queue.put(build(context, s));
        } catch (Exception e) {
            LimeLog.warning("AnonymousStats: " + e);
            return;
        }

        JSONArray left = new JSONArray();
        boolean ok = true;
        for (int i = 0; i < queue.length(); i++) {
            JSONObject item = queue.optJSONObject(i);
            if (item == null) {
                continue;
            }
            // After the first failure, keep the rest for next time instead of waiting on each
            if (ok && post(item, BuildConfig.STATS_URL)) {
                continue;
            }
            ok = false;
            left.put(item);
        }
        // Keep only the newest ones
        JSONArray trimmed = new JSONArray();
        for (int i = Math.max(0, left.length() - MAX_QUEUE); i < left.length(); i++) {
            trimmed.put(left.opt(i));
        }
        // The user may have unticked the box while this ran
        if (isEnabled(context)) {
            prefs.edit().putString(QUEUE_PREF, trimmed.toString()).apply();
        }
    }

    /** What is sent. Keep stats-server/src/index.js and the README in step with this. */
    static JSONObject build(Context context, SessionStats.Session s) throws Exception {
        String type = deviceType(context);
        // Only the date, not the time: enough to see trends, nothing about when someone plays
        return new JSONObject()
                .put("schema", SCHEMA)
                .put("app_version", cut(BuildConfig.VERSION_NAME, 64))
                .put("app_build", BuildConfig.DIANA_BUILD)
                .put("manufacturer", cut(Build.MANUFACTURER, 64))
                .put("model", cut(Build.MODEL, 64))
                .put("soc", cut(DeviceReport.getSoc(), 64))
                .put("device_type", type)
                .put("android_sdk", Build.VERSION.SDK_INT)
                .put("resolution", s.resolution)
                .put("fps", s.fps)
                .put("codec", cut(s.codec, 16))
                .put("bitrate_kbps", s.bitrateKbps)
                .put("frame_pacing", s.pacing)
                .put("network", s.network)
                .put("remote", s.remote)
                .put("perf_overlay", s.overlay)
                .put("latency_ms", Math.round(s.latencyMs * 10) / 10.0)
                .put("decode_ms", s.decodeMs)
                .put("shown_fps", Math.round(s.shownFps * 10) / 10.0)
                // Ignored by Workers that don't store it yet (they only read the fields they know)
                .put("rx_fps", Math.round(s.rxFps * 10) / 10.0)
                .put("peak_rx_fps", Math.round(s.peakRxFps * 10) / 10.0)
                .put("peak_shown_fps", Math.round(s.peakShownFps * 10) / 10.0)
                .put("display_hz", Math.round(s.displayHz * 10) / 10.0)
                .put("lost_pct", Math.round(s.lostPercent * 100) / 100.0)
                .put("duration_min", Math.max(1, Math.round(s.durationSec / 60f)))
                // Optional for the receiver: no schema bump needed (missing means false)
                .put("tester", isTester(context));
    }

    /** The receiver refuses empty or longer texts, so keep within its limits. */
    private static String cut(String v, int max) {
        v = v == null ? "" : v.trim();
        if (v.isEmpty()) {
            return "unknown";
        }
        return v.length() > max ? v.substring(0, max) : v;
    }

    private static boolean post(JSONObject item, String url) {
        HttpURLConnection conn = null;
        try {
            byte[] body = item.toString().getBytes(StandardCharsets.UTF_8);
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(TIMEOUT_MS);
            conn.setReadTimeout(TIMEOUT_MS);
            conn.setDoOutput(true);
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setFixedLengthStreamingMode(body.length);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body);
            }
            int code = conn.getResponseCode();
            // 4xx: the server will never take this one (bad data, old schema), so don't retry it
            boolean done = code < 500;
            if (code / 100 != 2) {
                LimeLog.warning("AnonymousStats: server answered " + code);
            }
            return done;
        } catch (Exception e) {
            LimeLog.info("AnonymousStats: not sent now: " + e.getClass().getSimpleName());
            return false;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
