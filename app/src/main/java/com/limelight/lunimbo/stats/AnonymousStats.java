package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.widget.Button;

import androidx.preference.PreferenceManager;

import com.limelight.BuildConfig;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.lunimbo.update.PackageMigration;
import com.limelight.lunimbo.update.UpdateChecker;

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
 * "One frame per refresh" adds how many frames it would save (off) or how much delay it adds (on),
 * and whether whoever tries it keeps it: {@link OnePerRefreshUse}, also without any ID. Balanced
 * synced to the screen adds how many frames waited one more refresh and how many were skipped.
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

    public static final String PREF_STRING = "checkbox_anonymous_stats";
    public static final String TESTER_PREF_STRING = "checkbox_stats_tester";
    private static final String PING_DAY_PREF = "diana_stats_ping_day";
    private static final String PING_WEEK_PREF = "diana_stats_ping_week";
    private static final String PING_MONTH_PREF = "diana_stats_ping_month";
    private static final String QUEUE_PREF = "diana_anonymous_stats_queue";
    /** The user was asked once, or has ticked or unticked the box: never ask again. */
    private static final String ASKED_PREF = "lunimbo_stats_asked";
    /** The first try was answered and the question hasn't been shown yet. */
    private static final String ASK_PENDING_PREF = "lunimbo_stats_ask_pending";
    /** Where this install is with "one frame per refresh": only {@link OnePerRefreshUse} reads it. */
    private static final String ONE_REFRESH_USE_PREF = "lunimbo_stats_one_refresh_use";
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

    public static void setEnabled(Context context, boolean enabled) {
        SharedPreferences.Editor ed = PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putBoolean(PREF_STRING, enabled)
                .putBoolean(ASKED_PREF, true);
        if (!enabled) {
            ed.remove(QUEUE_PREF);
        }
        ed.apply();
    }

    /** The first try's answer has been closed: the question may be asked from now on. */
    static void askLater(Context context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean(ASK_PENDING_PREF, true).apply();
    }

    /**
     * Asks once whether to send stats, if nothing shows the user already decided. Yes and no
     * weigh the same, and closing it with Back counts as no. True if the question was shown.
     */
    static boolean maybeAsk(Activity activity) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        // A ping or a send result means the box was ticked at some point, before ASKED_PREF existed
        if (!isAvailable() || !prefs.getBoolean(ASK_PENDING_PREF, false) || prefs.getBoolean(ASKED_PREF, false) ||
                prefs.getBoolean(PREF_STRING, false) || prefs.contains(PING_DAY_PREF) ||
                everSent(getLastStatus(activity))) {
            return false;
        }
        prefs.edit().putBoolean(ASKED_PREF, true).remove(ASK_PENDING_PREF).apply();
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.stats_ask_title)
                .setMessage(R.string.stats_ask_message)
                .setPositiveButton(R.string.stats_ask_yes, (d, w) -> setEnabled(activity, true))
                .setNegativeButton(R.string.stats_ask_no, null)
                .create();
        // A stray touch when leaving the stream must not close it unread
        dialog.setCanceledOnTouchOutside(false);
        // On a TV the focus starts on "No": a second press of OK must not turn sending on
        dialog.setOnShowListener(d -> focusNo(dialog));
        dialog.show();
        TvFocus.style(dialog);
        Button no = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        if (no != null) {
            // Some TVs (TCL, Realtek) leave nothing focused after onShow
            no.post(() -> focusNo(dialog));
        }
        return true;
    }

    /** "skipped" is also noted for sessions under a minute with the box unticked, like a first try. */
    static boolean everSent(String lastStatus) {
        return !lastStatus.isEmpty() && !lastStatus.endsWith("|skipped");
    }

    static void focusNo(AlertDialog dialog) {
        Button no = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
        if (no != null && !no.hasFocus() && DeviceClass.isTv(dialog.getContext())) {
            no.setFocusable(true);
            no.setFocusableInTouchMode(true);
            no.requestFocus();
        }
    }

    /** Set once the version entry in Settings has been pressed 7 times: shows the tester box */
    static final String TESTER_UNLOCKED_PREF = "stats_tester_unlocked";

    /** The tester box is hidden from the public: only shown once unlocked, or if it was already ticked */
    public static boolean isTesterOptionVisible(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return prefs.getBoolean(TESTER_UNLOCKED_PREF, false) || prefs.getBoolean(TESTER_PREF_STRING, false);
    }

    public static void unlockTesterOption(Context context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean(TESTER_UNLOCKED_PREF, true).apply();
    }

    public static boolean isTester(Context context) {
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
        return siblingUrl("/v1/ping");
    }

    private static String siblingUrl(String path) {
        String url = BuildConfig.STATS_URL;
        int i = url.lastIndexOf("/v1/session");
        return (i >= 0 ? url.substring(0, i) : url.replaceAll("/+$", "")) + path;
    }

    /** The result of "Prepare this device", which the person has just agreed to share. Tried once. */
    static void sendPrepared(JSONObject item) {
        new Thread(() -> post(item, siblingUrl("/v1/prepare")), "AnonymousStatsPrepare").start();
    }

    public static String deviceType(Context context) {
        return DeviceClass.isFireTv(context) ? "firetv" : DeviceClass.isTv(context) ? "tv" :
                context.getResources().getConfiguration().smallestScreenWidthDp >= 600 ? "tablet" : "phone";
    }

    /** Called on a background thread after each stream. Does nothing unless the box is ticked. */
    static void maybeSend(Context context, SessionStats.Session s) {
        if (!isEnabled(context)) {
            return;
        }
        if (s.evenMotion) {
            // An experiment: it would spoil the figures of "Prefer lowest latency" for that model
            LimeLog.info("AnonymousStats: not sent, the experimental even motion was on");
            return;
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        JSONArray queue;
        try {
            queue = new JSONArray(prefs.getString(QUEUE_PREF, "[]"));
        } catch (Exception e) {
            queue = new JSONArray();
        }
        OnePerRefreshUse use = OnePerRefreshUse.after(prefs.getString(ONE_REFRESH_USE_PREF, ""), s);
        try {
            JSONObject item = build(context, s);
            if (use.news != null) {
                item.put("one_refresh_use", use.news);
            }
            queue.put(item);
        } catch (Exception e) {
            LimeLog.warning("AnonymousStats: " + e);
            return;
        }

        JSONArray left = new JSONArray();
        boolean ok = true;
        lastPostStatus = "";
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
        setLastStatus(context, lastPostStatus.isEmpty() ? "ok" : lastPostStatus);
        // Keep only the newest ones
        JSONArray trimmed = new JSONArray();
        for (int i = Math.max(0, left.length() - MAX_QUEUE); i < left.length(); i++) {
            trimmed.put(left.opt(i));
        }
        // The user may have unticked the box while this ran
        if (isEnabled(context)) {
            prefs.edit().putString(QUEUE_PREF, trimmed.toString())
                    .putString(ONE_REFRESH_USE_PREF, use.state).apply();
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
                .put("resolution", s.resolution != null && s.resolution.matches("\\d{3,5}x\\d{3,5}") ? s.resolution : "0000x0000")
                .put("fps", clamp(s.fps, 1, 480))
                .put("codec", cut(s.codec, 16))
                .put("bitrate_kbps", clamp(s.bitrateKbps, 0, 10_000_000))
                .put("frame_pacing", pacing(s))
                .put("network", s.network)
                .put("remote", s.remote)
                .put("perf_overlay", s.overlay)
                .put("latency_ms", num(s.latencyMs, 0, 5000, 10))
                .put("decode_ms", clamp(s.decodeMs, 0, 5000))
                .put("shown_fps", num(s.shownFps, -1, 480, 10))
                // Ignored by Workers that don't store it yet (they only read the fields they know)
                .put("rx_fps", num(s.rxFps, -1, 480, 10))
                .put("peak_rx_fps", num(s.peakRxFps, -1, 480, 10))
                .put("peak_shown_fps", num(s.peakShownFps, -1, 480, 10))
                .put("display_hz", num(s.displayHz, -1, 480, 10))
                // How many stops of 100 ms or more, not when they happened; -1 if unknown
                .put("pauses", clamp(s.flow.pauses, -1, 100_000))
                // Where they come from: with lost frames, already on the PC (-1 if unknown), and the longest
                .put("pauses_lost", s.flow.pauses < 0 ? -1 : clamp(s.flow.pausesWithLoss, 0, 100_000))
                .put("pauses_pc", s.flow.pauses < 0 ? -1 : clamp(s.flow.pausesFromPc, -1, 100_000))
                .put("pause_max_ms", s.flow.pauses < 0 ? -1 : clamp(s.flow.longestPauseMs, 0, 10_000))
                // Network round trip to the PC, only how long it takes; -1 if unknown
                .put("rtt_ms", clamp(s.rttMs, -1, 60_000))
                .put("rtt_max_ms", clamp(s.rttMaxMs, -1, 60_000))
                .put("rtt_var_ms", num(s.rttVarMs, -1, 60_000, 10))
                .put("channel", channel(context))
                .put("lost_pct", num(s.lostPercent, 0, 100, 100))
                .put("duration_min", clamp(Math.round(s.durationSec / 60f), 1, 24 * 60))
                // "One frame per refresh": frames it would have saved (when off), delay it added (when on).
                // -1 if unknown or the other way round
                .put("shared_pct", s.onePerRefresh ? -1 : num(s.sharedRefreshPercent, -1, 100, 10))
                .put("one_refresh_added_ms", s.onePerRefresh ? num(s.onePerRefreshAddedMs, -1, 100, 100) : -1)
                // Decoder settings of the session (optional for the receiver, like tester)
                .put("ull", s.ull)
                .put("mtk_game", s.mtkGame)
                .put("tight", s.tight)
                .put("lfr", s.lfr)
                .put("async_dec", s.asyncDecoder)
                .put("vsync_present", s.vsyncPresent == null || s.vsyncPresent.isEmpty() ? "auto" : s.vsyncPresent)
                // Balanced synced to the screen: only the counts; -1 if it was off
                .put("waited_pct", num(s.waitedPercent, -1, 100, 10))
                .put("skipped_min", num(s.skippedPerMin, -1, 3600, 10))
                .put("decoder", cut(s.decoder == null ? "" : s.decoder.replaceAll("[^A-Za-z0-9._-]", "_"), 64))
                // Optional for the receiver: no schema bump needed (missing means false)
                .put("tester", isTester(context));
    }

    // The receiver refuses a whole session for one value out of range, and a refused session is
    // dropped (4xx is never retried), so keep every value inside its limits here.
    private static int clamp(long v, int min, int max) {
        return (int) Math.max(min, Math.min(max, v));
    }

    private static double num(float v, double min, double max, int scale) {
        if (Float.isNaN(v) || Float.isInfinite(v)) {
            return min;
        }
        return Math.max(min, Math.min(max, Math.round(v * scale) / (double) scale));
    }

    /** Which builds this device gets. Lunimbo 120 has no channels. */
    private static String channel(Context context) {
        return PackageMigration.isLunimbo120(context) ? "lunimbo120" :
                UpdateChecker.isTestingChannel(context) ? "testing" : "stable";
    }

    /**
     * "One frame per refresh" goes as a pacing of its own: it would spoil the figures of "Prefer
     * lowest latency" for that model.
     */
    static String pacing(SessionStats.Session s) {
        if (s.onePerRefresh) {
            return "latency-one";
        }
        String v = s.pacing;
        v = v == null ? "" : v.trim().toLowerCase(java.util.Locale.ROOT);
        return v.matches("[a-z0-9-]{1,16}") ? v : "unknown";
    }

    /** Last result of a session send, shown under the stats option: "ok", "skipped", "http 400 ...", ... */
    static final String LAST_STATUS_PREF = "diana_stats_last_status";

    static void setLastStatus(Context context, String status) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .putString(LAST_STATUS_PREF, System.currentTimeMillis() + "|" + status).apply();
    }

    /** "" if nothing was tried yet, else "<millis>|<status>". */
    public static String getLastStatus(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context).getString(LAST_STATUS_PREF, "");
    }

    public static int queuedCount(Context context) {
        try {
            return new JSONArray(PreferenceManager.getDefaultSharedPreferences(context)
                    .getString(QUEUE_PREF, "[]")).length();
        } catch (Exception e) {
            return 0;
        }
    }

    /** The receiver refuses empty or longer texts, so keep within its limits. */
    private static String cut(String v, int max) {
        v = v == null ? "" : v.trim();
        if (v.isEmpty()) {
            return "unknown";
        }
        return v.length() > max ? v.substring(0, max) : v;
    }

    private static volatile String lastPostStatus = "";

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
            String status = "ok";
            if (code / 100 != 2) {
                String reason = "";
                try (java.io.InputStream es = conn.getErrorStream()) {
                    if (es != null) {
                        byte[] buf = new byte[200];
                        int n = es.read(buf);
                        reason = n > 0 ? new String(buf, 0, n, StandardCharsets.UTF_8).replaceAll("\\s+", " ").trim() : "";
                    }
                } catch (Exception ignored) {
                }
                status = "http " + code + (reason.isEmpty() ? "" : " " + reason);
                LimeLog.warning("AnonymousStats: server answered " + status);
            }
            lastPostStatus = status;
            return done;
        } catch (Exception e) {
            lastPostStatus = "no conn " + e.getClass().getSimpleName();
            LimeLog.info("AnonymousStats: not sent now: " + e.getClass().getSimpleName());
            return false;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }
}
