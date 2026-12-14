package com.limelight.preferences;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.preference.PreferenceManager;

import com.limelight.utils.TvFocus;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.profiles.ProfilesManager;
import com.limelight.profiles.SettingsProfile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Phase 1 of the stats: everything stays on the device.
 *
 * After each stream Diana keeps a few numbers (latency, frames shown, frames lost) together with
 * the settings that produced them. When the history shows that another "Frame pacing" option
 * worked clearly better on this device, with the same video settings and the same kind of
 * network, the next time the user is back on the PC or app list Diana says so and offers to
 * switch. Example measured on a Fire TV Stick 4K Max: Balanced ~105 ms, "Prefer lowest
 * latency" ~60 ms.
 *
 * Nothing here leaves the device. Sending (opt-in) is {@link AnonymousStats}.
 */
public final class SessionStats {
    private SessionStats() {}

    static final String ADVICE_PREF_STRING = "checkbox_session_advice";
    private static final String HISTORY_PREF = "diana_session_history_v1";
    private static final String PENDING_PREF = "diana_session_advice_pending";
    private static final String SNOOZE_PREF_PREFIX = "diana_session_advice_snooze:";

    /** Sessions shorter than this say little (connection tests, quick checks). */
    static final long MIN_SESSION_SEC = 60;
    private static final int MAX_HISTORY = 60;
    /** After "Not now", ask again about the same switch only after this many newer sessions. */
    private static final int SNOOZE_SESSIONS = 10;

    /** One finished stream. Only numbers and setting names: nothing about the PC or the games. */
    public static final class Session {
        public String pacing = "";
        public String resolution = "";
        public int fps;
        public String codec = "";
        public int bitrateKbps;
        public boolean remote;
        public String network = "other";
        /** Performance overlay on: drawing it adds latency (~17 ms on a Fire TV), so compare apart */
        public boolean overlay;
        /** Arrival to screen when the system reports it (Android 6+), otherwise Moonlight's end-to-end. */
        public float latencyMs;
        public int decodeMs;
        public float shownFps;
        public float lostPercent;
        public long durationSec;
        public long when;

        /** Same video settings and the same kind of connection, so latencies can be compared. */
        boolean sameContext(Session o) {
            return resolution.equals(o.resolution) && fps == o.fps && codec.equals(o.codec)
                    && remote == o.remote && network.equals(o.network) && overlay == o.overlay;
        }

        JSONObject toJson() throws Exception {
            return new JSONObject()
                    .put("pacing", pacing).put("res", resolution).put("fps", fps).put("codec", codec)
                    .put("kbps", bitrateKbps).put("remote", remote).put("net", network).put("overlay", overlay)
                    .put("lat", latencyMs).put("dec", decodeMs).put("shown", shownFps)
                    .put("lost", lostPercent).put("dur", durationSec).put("when", when);
        }

        static Session fromJson(JSONObject j) {
            Session s = new Session();
            s.pacing = j.optString("pacing");
            s.resolution = j.optString("res");
            s.fps = j.optInt("fps");
            s.codec = j.optString("codec");
            s.bitrateKbps = j.optInt("kbps");
            s.remote = j.optBoolean("remote");
            s.network = j.optString("net", "other");
            s.overlay = j.optBoolean("overlay");
            s.latencyMs = (float) j.optDouble("lat", 0);
            s.decodeMs = j.optInt("dec");
            s.shownFps = (float) j.optDouble("shown", -1);
            s.lostPercent = (float) j.optDouble("lost", 0);
            s.durationSec = j.optLong("dur");
            s.when = j.optLong("when");
            return s;
        }
    }

    /** A better "Frame pacing" for this device, from the user's own history. */
    static final class Advice {
        final String from, to;
        final int fromMs, toMs;
        /** false: "to" was never tried here, it's what Diana recommends for this device */
        final boolean measured;

        Advice(String from, String to, int fromMs, int toMs, boolean measured) {
            this.from = from;
            this.to = to;
            this.fromMs = fromMs;
            this.toMs = toMs;
            this.measured = measured;
        }
    }

    // ---- Recording (called from Game when a stream ends) ----

    /** Stores the session and sends it if the user opted in. Safe to call from the UI thread. */
    public static void record(final Context context, final Session s) {
        if (s == null || s.durationSec < MIN_SESSION_SEC || s.latencyMs <= 0) {
            return;
        }
        final Context app = context.getApplicationContext();
        new Thread(() -> {
            try {
                SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(app);
                List<Session> history = load(prefs);
                history.add(s);
                while (history.size() > MAX_HISTORY) {
                    history.remove(0);
                }
                save(prefs, history);
                if (prefs.getBoolean(ADVICE_PREF_STRING, true)) {
                    prefs.edit().putBoolean(PENDING_PREF, true).apply();
                    // The app list usually comes back before Game.onStop() records the stream,
                    // so ask the screen that is already showing instead of waiting for the next one
                    new Handler(Looper.getMainLooper()).post(() -> {
                        Activity a = visibleScreen.get();
                        if (a != null) {
                            maybeShowAdvice(a);
                        }
                    });
                }
                LimeLog.info("SessionStats: " + s.pacing + " " + s.resolution + "@" + s.fps + " " + s.network +
                        " -> " + Math.round(s.latencyMs) + " ms, " + Math.round(s.shownFps) + " fps, " +
                        s.lostPercent + "% lost, " + s.durationSec + " s");
            } catch (Throwable t) {
                LimeLog.warning("SessionStats: " + t);
            }
            AnonymousStats.maybeSend(app, s);
        }, "SessionStats").start();
    }

    /** wifi, ethernet, mobile or other: the kind of connection, never which one. */
    public static String networkType(Context context) {
        try {
            ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) {
                return "other";
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Network n = cm.getActiveNetwork();
                NetworkCapabilities caps = n != null ? cm.getNetworkCapabilities(n) : null;
                if (caps != null) {
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return "ethernet";
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return "wifi";
                    if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return "mobile";
                }
            } else {
                NetworkInfo info = cm.getActiveNetworkInfo();
                if (info != null) {
                    switch (info.getType()) {
                        case ConnectivityManager.TYPE_ETHERNET: return "ethernet";
                        case ConnectivityManager.TYPE_WIFI: return "wifi";
                        case ConnectivityManager.TYPE_MOBILE: return "mobile";
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return "other";
    }

    static List<Session> load(SharedPreferences prefs) {
        List<Session> list = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(prefs.getString(HISTORY_PREF, "[]"));
            for (int i = 0; i < a.length(); i++) {
                list.add(Session.fromJson(a.getJSONObject(i)));
            }
        } catch (Exception e) {
            LimeLog.warning("SessionStats: history reset: " + e);
        }
        return list;
    }

    private static void save(SharedPreferences prefs, List<Session> history) throws Exception {
        JSONArray a = new JSONArray();
        for (Session s : history) {
            a.put(s.toJson());
        }
        prefs.edit().putString(HISTORY_PREF, a.toString()).apply();
    }

    /** Settings > "Forget the measurements": drops the history kept on this device. */
    static void clear(Context context) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
                .remove(HISTORY_PREF).remove(PENDING_PREF).apply();
    }

    static int count(Context context) {
        return load(PreferenceManager.getDefaultSharedPreferences(context)).size();
    }

    // ---- Deciding ----

    /**
     * Looks at the sessions that match the latest one (same video settings and connection kind)
     * and compares "Frame pacing" options. Pure logic, no Android calls, so it can be unit tested.
     *
     * @param current     the pacing in use now
     * @param recommended the pacing Diana recommends for this device
     */
    static Advice decide(List<Session> history, String current, String recommended) {
        if (history.isEmpty()) {
            return null;
        }
        Session last = history.get(history.size() - 1);
        Map<String, List<Session>> byPacing = new LinkedHashMap<>();
        for (Session s : history) {
            if (s.durationSec >= MIN_SESSION_SEC && s.latencyMs > 0 && s.sameContext(last)) {
                List<Session> l = byPacing.get(s.pacing);
                if (l == null) {
                    byPacing.put(s.pacing, l = new ArrayList<>());
                }
                l.add(s);
            }
        }
        List<Session> mine = byPacing.get(current);
        if (mine == null || mine.size() < 2) {
            return null;
        }
        float myLat = medianLatency(mine);
        float myFps = median(mine, true);
        float myLost = medianLost(mine);

        Advice best = null;
        for (Map.Entry<String, List<Session>> e : byPacing.entrySet()) {
            if (e.getKey().equals(current)) {
                continue;
            }
            List<Session> other = e.getValue();
            float lat = medianLatency(other);
            float fps = median(other, true);
            // Clearly faster (at least 15 ms and 20 %), about as smooth, no more frames lost
            boolean faster = lat <= myLat - 15 && lat <= myLat * 0.8f;
            boolean smooth = myFps <= 0 || fps <= 0 || fps >= myFps * 0.95f;
            boolean clean = medianLost(other) <= myLost + 1f;
            if (faster && smooth && clean && (best == null || lat < best.toMs)) {
                best = new Advice(current, e.getKey(), Math.round(myLat), Math.round(lat), true);
            }
        }
        if (best != null) {
            return best;
        }
        // Never tried the recommended option here and it's slow as is: suggest trying it once
        if (recommended != null && !recommended.equals(current) && !byPacing.containsKey(recommended)
                && mine.size() >= 3 && myLat >= 70) {
            return new Advice(current, recommended, Math.round(myLat), 0, false);
        }
        return null;
    }

    private static float medianLatency(List<Session> l) {
        List<Float> v = new ArrayList<>();
        for (Session s : l) v.add(s.latencyMs);
        return median(v);
    }

    private static float medianLost(List<Session> l) {
        List<Float> v = new ArrayList<>();
        for (Session s : l) v.add(s.lostPercent);
        return median(v);
    }

    private static float median(List<Session> l, boolean shownFps) {
        List<Float> v = new ArrayList<>();
        for (Session s : l) {
            if (s.shownFps > 0) v.add(s.shownFps);
        }
        return v.isEmpty() ? -1 : median(v);
    }

    private static float median(List<Float> v) {
        Collections.sort(v);
        int n = v.size();
        return n % 2 == 1 ? v.get(n / 2) : (v.get(n / 2 - 1) + v.get(n / 2)) / 2f;
    }

    // ---- Asking (called when the PC list or app list comes back after a stream) ----

    /** The PC list or app list while it's on screen (set on resume, cleared on pause). */
    private static WeakReference<Activity> visibleScreen = new WeakReference<>(null);

    public static void onScreenPaused(Activity activity) {
        if (visibleScreen.get() == activity) {
            visibleScreen = new WeakReference<>(null);
        }
    }

    public static void maybeShowAdvice(final Activity activity) {
        try {
            if (activity == null || activity.isFinishing()) {
                return;
            }
            visibleScreen = new WeakReference<>(activity);
            final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
            if (!prefs.getBoolean(PENDING_PREF, false)) {
                return;
            }
            prefs.edit().putBoolean(PENDING_PREF, false).apply();
            if (!prefs.getBoolean(ADVICE_PREF_STRING, true)) {
                return;
            }
            List<Session> history = load(prefs);
            final String current = PreferenceConfiguration.getSelectedFramePacingName(activity);
            final Advice advice = decide(history, current,
                    PreferenceConfiguration.recommendedFramePacing(activity));
            if (advice == null) {
                return;
            }
            // "Not now" stores the time of the newest session then. Times, not counts: the
            // history is capped, so a count would stop growing at MAX_HISTORY.
            final String snoozeKey = SNOOZE_PREF_PREFIX + advice.from + ">" + advice.to;
            if (!snoozeOver(history, readSnooze(prefs, snoozeKey))) {
                return;
            }
            final long newest = history.get(history.size() - 1).when;

            String fromName = pacingName(activity, advice.from);
            String toName = pacingName(activity, advice.to);
            String msg = advice.measured ?
                    activity.getString(R.string.session_advice_measured, fromName, advice.fromMs, toName, advice.toMs,
                            advice.fromMs - advice.toMs) :
                    activity.getString(R.string.session_advice_try, fromName, advice.fromMs, toName);

            AlertDialog dialog = new AlertDialog.Builder(activity)
                    .setTitle(R.string.session_advice_title)
                    .setMessage(msg)
                    .setPositiveButton(R.string.session_advice_switch, (d, w) -> {
                        applyFramePacing(activity, prefs, advice.to);
                        LimeLog.info("SessionStats: frame pacing " + advice.from + " -> " + advice.to);
                    })
                    .setNegativeButton(R.string.session_advice_later, (d, w) ->
                            prefs.edit().putLong(snoozeKey, newest).apply())
                    .setNeutralButton(R.string.session_advice_never, (d, w) ->
                            prefs.edit().putBoolean(ADVICE_PREF_STRING, false).apply())
                    .create();
            dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
            dialog.show();
            TvFocus.style(dialog);
        } catch (Throwable t) {
            LimeLog.warning("SessionStats: " + t);
        }
    }

    /** Snooze mark, or 0. Builds before this stored an int (a session count): start over then. */
    private static long readSnooze(SharedPreferences prefs, String key) {
        try {
            return prefs.getLong(key, 0);
        } catch (ClassCastException e) {
            prefs.edit().remove(key).apply();
            return 0;
        }
    }

    /** True once there are SNOOZE_SESSIONS sessions newer than the "Not now" mark (or no mark). */
    static boolean snoozeOver(List<Session> history, long snoozedAt) {
        if (snoozedAt <= 0) {
            return true;
        }
        int newer = 0;
        for (Session s : history) {
            if (s.when > snoozedAt) {
                newer++;
            }
        }
        return newer >= SNOOZE_SESSIONS;
    }

    /**
     * Writes the frame pacing where Game reads it: the normal settings and, if the active profile
     * sets its own frame pacing (it wins over the normal settings), that profile too.
     */
    private static void applyFramePacing(Context context, SharedPreferences prefs, String value) {
        SharedPreferences.Editor ed = prefs.edit();
        PreferenceConfiguration.putFramePacing(ed, value);
        ed.apply();
        try {
            ProfilesManager pm = ProfilesManager.getInstance();
            SettingsProfile active = pm.getActive();
            if (active != null && active.getOptions() != null &&
                    active.getOptions().containsKey(PreferenceConfiguration.FRAME_PACING_PREF_STRING)) {
                Map<String, Object> options = new LinkedHashMap<>(active.getOptions());
                options.put(PreferenceConfiguration.FRAME_PACING_PREF_STRING, value);
                active.setOptions(options);
                active.setModifiedUtc(System.currentTimeMillis());
                pm.update(active);
                LimeLog.info("SessionStats: frame pacing also set in profile " + active.getName());
            }
        } catch (Throwable t) {
            LimeLog.warning("SessionStats: profile not updated: " + t);
        }
    }

    private static String pacingName(Context context, String value) {
        String[] values = context.getResources().getStringArray(R.array.video_frame_pacing_values);
        String[] names = context.getResources().getStringArray(R.array.video_frame_pacing_names);
        for (int i = 0; i < values.length && i < names.length; i++) {
            if (values[i].equals(value)) {
                return names[i];
            }
        }
        return value;
    }
}
