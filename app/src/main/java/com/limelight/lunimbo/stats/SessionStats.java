package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.preference.PreferenceManager;

import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.video.FrameFlow;
import com.limelight.lunimbo.setup.DeviceSetup;
import com.limelight.preferences.CodecTestActivity;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.preferences.StreamSettings;
import com.limelight.profiles.ProfilesManager;
import com.limelight.profiles.SettingsProfile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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
    /** "Don't warn again" of the notice about the PC's frame rate: only that one, not the other advice. */
    private static final String PC_FPS_NEVER_PREF = "diana_pc_fps_notice_never";
    /** First try on this device: 0 not started, 1.. times announced, FIRST_TRY_DONE once answered. */
    private static final String FIRST_TRY_PREF = "diana_first_try";
    private static final int FIRST_TRY_DONE = -1;
    private static final int FIRST_TRY_MAX = 3;
    static final String SNOOZE_PREF_PREFIX = "diana_session_advice_snooze:";

    private static final String PC_FPS_SNOOZE_PREFIX = SNOOZE_PREF_PREFIX + "pcfps:";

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
        /**
         * 1 if latencyMs goes all the way to the screen, 0 if Android doesn't say when the frames are
         * shown and the wait for the screen is missing (see ScreenTime); -1 in older builds.
         */
        public int toScreen = -1;
        public int decodeMs;
        public float shownFps;
        /** Frames per second that arrived from the PC; -1 if unknown (older builds). */
        public float rxFps = -1;
        /** 90th percentile of the per-second fps while video flows; -1 if unknown (older builds). */
        public float peakRxFps = -1, peakShownFps = -1;
        /** Refresh rate the screen had for most of the stream, and the lowest it went to; -1 if unknown. */
        public float displayHz = -1, displayHzLow = -1;
        /** Short side of the phone's or tablet's own screen, in pixels; 0 on a TV or an external screen. */
        public int panelLines;
        /** Network round trip to the PC, average and highest of the samples; -1 if unknown. */
        public int rttMs = -1, rttMaxMs = -1;
        /** How much that round trip usually varied (median of the seconds); -1 if unknown. */
        public float rttVarMs = -1;
        public float lostPercent;
        public long durationSec;
        public long when;
        /** Decoder settings in use, so the stats can tell which ones help on each model. */
        public boolean ull, mtkGame, tight, lfr, asyncDecoder;
        public String vsyncPresent = "";
        /** The experimental "even motion" (120 fps on 60 Hz) was on. */
        public boolean evenMotion;
        /** The experimental "one frame per refresh" was on. */
        public boolean onePerRefresh;
        /** MediaCodec decoder name (e.g. c2.mtk.hevc.decoder); "" if unknown. */
        public String decoder = "";
        /** What the PC sent, the worst seconds and the pauses; empty in older builds. */
        public FrameFlow.Summary flow = new FrameFlow.Summary();

        /** Same video settings and the same kind of connection, so latencies can be compared. */
        boolean sameContext(Session o) {
            return resolution.equals(o.resolution) && fps == o.fps && codec.equals(o.codec)
                    && remote == o.remote && network.equals(o.network) && overlay == o.overlay
                    && (toScreen < 0 || o.toScreen < 0 || toScreen == o.toScreen)
                    // Aiming at a refresh moves the wait from one side of the measure to the other
                    && vsyncMode().equals(o.vsyncMode()) && evenMotion == o.evenMotion
                    && onePerRefresh == o.onePerRefresh;
        }

        String vsyncMode() {
            return vsyncPresent.isEmpty() ? "auto" : vsyncPresent;
        }

        JSONObject toJson() throws Exception {
            return new JSONObject()
                    .put("pacing", pacing).put("res", resolution).put("fps", fps).put("codec", codec)
                    .put("kbps", bitrateKbps).put("remote", remote).put("net", network).put("overlay", overlay)
                    .put("lat", latencyMs).put("scr", toScreen).put("dec", decodeMs).put("shown", shownFps)
                    .put("rx", rxFps).put("prx", peakRxFps).put("pshown", peakShownFps).put("hz", displayHz)
                    .put("rtt", rttMs).put("rttmax", rttMaxMs).put("rttvar", rttVarMs)
                    .put("hzlow", displayHzLow).put("panel", panelLines)
                    .put("lost", lostPercent).put("dur", durationSec).put("when", when)
                    .put("ull", ull).put("mtk", mtkGame).put("tight", tight).put("lfr", lfr)
                    .put("async", asyncDecoder).put("vsync", vsyncPresent).put("even", evenMotion).put("onerefresh", onePerRefresh).put("decoder", decoder)
                    .put("flow", flow.toJson());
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
            s.toScreen = j.optInt("scr", -1);
            s.decodeMs = j.optInt("dec");
            s.shownFps = (float) j.optDouble("shown", -1);
            s.rxFps = (float) j.optDouble("rx", -1);
            s.peakRxFps = (float) j.optDouble("prx", -1);
            s.peakShownFps = (float) j.optDouble("pshown", -1);
            s.displayHz = (float) j.optDouble("hz", -1);
            s.rttMs = j.optInt("rtt", -1);
            s.rttMaxMs = j.optInt("rttmax", -1);
            s.rttVarMs = (float) j.optDouble("rttvar", -1);
            s.displayHzLow = (float) j.optDouble("hzlow", -1);
            s.panelLines = j.optInt("panel");
            s.lostPercent = (float) j.optDouble("lost", 0);
            s.durationSec = j.optLong("dur");
            s.when = j.optLong("when");
            s.ull = j.optBoolean("ull");
            s.mtkGame = j.optBoolean("mtk");
            s.tight = j.optBoolean("tight");
            s.lfr = j.optBoolean("lfr");
            s.asyncDecoder = j.optBoolean("async");
            s.vsyncPresent = j.optString("vsync");
            s.evenMotion = j.optBoolean("even");
            s.onePerRefresh = j.optBoolean("onerefresh");
            s.decoder = j.optString("decoder");
            s.flow = FrameFlow.Summary.fromJson(j.optJSONObject("flow"));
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
            // Say why: otherwise "stats are on but nothing arrives" can't be told apart from a send failure
            LimeLog.info("SessionStats: not recorded" + (s == null ? "" :
                    " (" + s.durationSec + " s, latency " + s.latencyMs + " ms; needs " + MIN_SESSION_SEC + " s and a latency)"));
            AnonymousStats.setLastStatus(context, "skipped");
            if (s != null) {
                // Not kept, but a quick try is when a hint about how it went helps most
                endedSession = s;
                askVisibleScreen();
            }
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
                }
                endedSessionSec = s.durationSec;
                endedSession = s;
                // The app list usually comes back before Game.onStop() records the stream,
                // so ask the screen that is already showing instead of waiting for the next one
                askVisibleScreen();
                LimeLog.info("SessionStats: " + s.pacing + " " + s.resolution + "@" + s.fps + " " + s.network +
                        " -> " + Math.round(s.latencyMs) + " ms, " + Math.round(s.shownFps) + " fps shown / " +
                        Math.round(s.rxFps) + " received, " +
                        s.lostPercent + "% lost, " + s.durationSec + " s");
            } catch (Throwable t) {
                LimeLog.warning("SessionStats: " + t);
            }
            AnonymousStats.maybeSend(app, s);
        }, "SessionStats").start();
    }

    private static void askVisibleScreen() {
        new Handler(Looper.getMainLooper()).post(() -> {
            Activity a = visibleScreen.get();
            if (a != null) {
                maybeShowAdvice(a);
            }
        });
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
    public static void clear(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        SharedPreferences.Editor ed = prefs.edit();
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith(SNOOZE_PREF_PREFIX)) {
                ed.remove(key);
            }
        }
        ed.remove(HISTORY_PREF).remove(PENDING_PREF).remove(PC_FPS_NEVER_PREF).remove(FIRST_TRY_PREF)
                .remove(SessionNotices.LAST_PREF).remove(SessionNotices.OFFERED_120_PREF).apply();
    }

    /** For "Send a report": the latest sessions, one line each, newest first. Only the date, not the time. */
    public static String recentLines(Context context, int max) {
        List<Session> history = load(PreferenceManager.getDefaultSharedPreferences(context));
        StringBuilder sb = new StringBuilder();
        for (int i = history.size() - 1; i >= Math.max(0, history.size() - max); i--) {
            sb.append(line(history.get(i))).append('\n');
        }
        return sb.toString();
    }

    public static String rttText(int avgMs, int maxMs) {
        return rttText(avgMs, maxMs, -1);
    }

    public static String rttText(int avgMs, int maxMs, float varMs) {
        return avgMs < 0 ? "unknown" : avgMs + " ms (highest " + maxMs + " ms" +
                (varMs >= 0 ? String.format(Locale.US, ", varies %.1f ms", varMs) : "") + ")";
    }

    /** "120 Hz", or "120 Hz (down to 60)" if it changed during the stream. */
    public static String hzText(float hz, float low) {
        return String.format(Locale.US, "%.0f Hz", hz) +
                (low > 0 && low < hz * SCREEN_BELOW_FPS ? String.format(Locale.US, " (down to %.0f)", low) : "");
    }

    static String line(Session s) {
        // Older versions didn't keep the decoder settings: without a decoder name they are not "off"
        String settings = s.decoder.isEmpty() ? "decoder settings unknown, older version" :
                String.format(Locale.US, "ull=%b mtk=%b tight=%b lfr=%b async=%b vsync=%s%s",
                        s.ull, s.mtkGame, s.tight, s.lfr, s.asyncDecoder,
                        s.vsyncMode(), (s.evenMotion ? " even-motion" : "") + (s.onePerRefresh ? " one-per-refresh" : ""));
        String flow = s.flow.text();
        return String.format(Locale.US,
                "- %tF %s@%d %s %s, %.0f Mbps, %s%s, pacing %s: %.0f ms%s (decode %d), %.1f fps shown / %.1f received, " +
                        "%.2f%% lost, screen %s, network round trip %s, %d min [%s%s]%s",
                s.when, s.resolution, s.fps, s.codec, s.decoder, s.bitrateKbps / 1000f, s.network,
                s.remote ? " (remote)" : "", s.pacing, s.latencyMs,
                s.toScreen == 0 ? " without the wait for the screen" : "", s.decodeMs, s.shownFps, s.rxFps,
                s.lostPercent, hzText(s.displayHz, s.displayHzLow), rttText(s.rttMs, s.rttMaxMs, s.rttVarMs), Math.round(s.durationSec / 60f),
                settings, s.overlay ? " overlay" : "", flow.isEmpty() ? "" : "; " + flow);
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
            // On an uneven network "Lowest latency" measures less delay and stutters: that is why
            // Balanced is suggested there, so don't suggest going back
            if ("latency".equals(e.getKey()) && (SessionVerdict.networkUneven(last) || mostlyUneven(other))) {
                continue;
            }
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
        if (recommended != null && !recommended.equals(current) &&
                !("latency".equals(recommended) && SessionVerdict.networkUneven(last)) && !byPacing.containsKey(recommended)
                && mine.size() >= 3 && myLat >= 70) {
            return new Advice(current, recommended, Math.round(myLat), 0, false);
        }
        return null;
    }

    private static boolean mostlyUneven(List<Session> l) {
        int uneven = 0;
        for (Session s : l) {
            if (SessionVerdict.networkUneven(s)) uneven++;
        }
        return uneven * 2 > l.size();
    }

    /** Frame rate to drop to when this device can't show what the PC sends. */
    static final class FpsAdvice {
        /** Frames arrive but this device drops them (decoder, GPU or compositor). */
        static final int CAUSE_DEVICE = 0;
        /** The screen ran below the stream's frame rate (e.g. a phone left at 60 Hz). */
        static final int CAUSE_SCREEN = 1;

        final int from, to;
        final int rxFps, shownFps;
        final int cause;
        final int displayHz;

        FpsAdvice(int from, int to, int rxFps, int shownFps, int cause, int displayHz) {
            this.from = from;
            this.to = to;
            this.rxFps = rxFps;
            this.shownFps = shownFps;
            this.cause = cause;
            this.displayHz = displayHz;
        }
    }

    /** Sessions needed before saying the device can't keep up (one bad game says little). */
    static final int FPS_ADVICE_MIN_SESSIONS = 3;
    /**
     * The PC keeps up: share of the requested fps that arrive. With the per-second peak (90th
     * percentile while video flows) menus and still scenes don't count, so it can be strict.
     * The whole-session average includes them, so it stays looser (builds before the peak).
     */
    static final float PC_KEEPS_UP_PEAK = 0.85f;
    static final float PC_KEEPS_UP_AVG = 0.75f;
    /** The device drops frames: shown / received at or below this, per session (median). */
    static final float DEVICE_DROPS_RATIO = 0.80f;
    /** The screen can't show the stream: reported refresh rate below this share of the fps. */
    static final float SCREEN_BELOW_FPS = 0.90f;

    /**
     * At 90 fps or more, whether this device drops a good part of the frames that do arrive.
     * Seen in the anonymous stats of a Dimensity 7300 phone (2712x1220 HEVC): asked for 120 fps,
     * shown 45-48 fps, with the same ~11 ms latency as at 60. Those numbers alone can't tell a PC
     * that renders ~50 fps from a phone that drops frames, so this compares the frames received
     * with the frames shown: only when most of the requested frames arrive (the PC keeps up) and
     * clearly fewer reach the screen does it suggest 60 fps. If the screen also reported less than
     * the stream's rate (a phone at 60 Hz), the suggestion has its own message. A 60 Hz screen on
     * its own is no reason to drop to 60: a Fire TV Stick 4K Max takes all 120 fps, and there they
     * lower the latency (measured in a game: ~34 ms at 120, ~61 ms at 60). The bitrate follows the
     * frame rate on its own while the user hasn't set one. Pure logic, unit tested.
     */
    static FpsAdvice decideFps(List<Session> history) {
        if (history.isEmpty()) {
            return null;
        }
        Session last = history.get(history.size() - 1);
        if (last.fps < 90) {
            return null;
        }
        List<Float> rx = new ArrayList<>();
        List<Float> shown = new ArrayList<>();
        List<Float> ratio = new ArrayList<>();
        List<Float> keepUp = new ArrayList<>();
        List<Float> hz = new ArrayList<>();
        for (Session s : history) {
            if (s.durationSec >= MIN_SESSION_SEC && s.rxFps > 0 && s.shownFps > 0 &&
                    s.sameContext(last) && s.pacing.equals(last.pacing)) {
                rx.add(s.rxFps);
                shown.add(s.shownFps);
                ratio.add(Math.min(1f, s.shownFps / s.rxFps));
                // Share of the requested fps that arrive, by the best measure this session has
                keepUp.add(s.peakRxFps > 0 ? s.peakRxFps / (s.fps * PC_KEEPS_UP_PEAK)
                        : s.rxFps / (s.fps * PC_KEEPS_UP_AVG));
                if (s.displayHz > 0) {
                    hz.add(s.displayHz);
                }
            }
        }
        if (rx.size() < FPS_ADVICE_MIN_SESSIONS) {
            return null;
        }
        float rxMed = median(rx);
        float shownMed = median(shown);
        boolean pcKeepsUp = median(keepUp) >= 1f;
        if (!pcKeepsUp) {
            return null;
        }
        if (median(ratio) > DEVICE_DROPS_RATIO) {
            // What arrives gets shown, also on a 60 Hz screen: more fps still means less latency
            return null;
        }
        // Most sessions with a known refresh rate say the screen ran below the stream
        if (hz.size() * 2 > rx.size()) {
            float hzMed = median(hz);
            if (hzMed < last.fps * SCREEN_BELOW_FPS && hzMed >= 50) {
                return new FpsAdvice(last.fps, 60, Math.round(rxMed), Math.round(shownMed),
                        FpsAdvice.CAUSE_SCREEN, Math.round(hzMed));
            }
        }
        // At 60 it must still be a real gain: what is shown now is below 60
        if (shownMed < 60) {
            return new FpsAdvice(last.fps, 60, Math.round(rxMed), Math.round(shownMed),
                    FpsAdvice.CAUSE_DEVICE, -1);
        }
        return null;
    }

    /**
     * Moving picture needed before the frame rate says something about the PC. Short on purpose:
     * someone trying the app closes it at the first stutter. A short session weighs loading
     * screens and 30 fps scenes more, so until PC_FPS_LONG_SEC it has to be a clearer case.
     */
    static final int PC_FPS_MIN_MOVING_SEC = FrameFlow.MIN_SECONDS;
    static final int PC_FPS_LONG_SEC = 120;
    /** The PC falls clearly short: median sent per second below this share of the requested fps. */
    static final float PC_FALLS_SHORT = 0.75f;
    static final float PC_FALLS_SHORT_BRIEF = 0.6f;
    /** With more loss than this the network is the first thing to fix. */
    static final float PC_FPS_MAX_LOST = 3f;

    /**
     * Whether the PC sent far fewer frames than requested in this session. Seen in two reports of
     * stutter at 120 fps: ~57 and ~85 arrived and the phone showed them all. Frames lost on the
     * way count as sent and seconds with a still picture don't count ({@link FrameFlow}). In a
     * short session its last 30 seconds must fall short too: a slow start followed by a game that
     * keeps up says nothing, and a fast menu before a slow game doesn't hide it. A game capped on purpose looks the same, so the notice says so.
     * Pure logic, unit tested.
     */
    static boolean pcFallsShort(Session s) {
        FrameFlow.Summary f = s.flow;
        if (s.fps < 60 || f.sentFps <= 0 || f.movingSec < PC_FPS_MIN_MOVING_SEC || s.lostPercent > PC_FPS_MAX_LOST) {
            return false;
        }
        if (f.movingSec >= PC_FPS_LONG_SEC) {
            return f.sentFps < s.fps * PC_FALLS_SHORT;
        }
        return f.sentFps < s.fps * PC_FALLS_SHORT_BRIEF && f.recentSentFps < s.fps * PC_FALLS_SHORT_BRIEF;
    }

    /** How the first try on a device went, worst problem first. */
    enum FirstTry { TOO_SHORT, OVERLOADED, NETWORK, PC, SCREEN, DEVICE, PAUSES, UNEVEN, SLOW, GOOD }

    /** Latency from which it's worth trying another "Frame pacing" (same limit as decide()). */
    static final float SLOW_LATENCY_MS = 70;
    /** Pauses that nobody would call going well. */
    static final int FIRST_TRY_PAUSES = 3;

    /** Pure logic, unit tested. */
    static FirstTry firstTry(Session s) {
        FrameFlow.Summary f = s.flow;
        if (f.sentFps <= 0 || f.movingSec < PC_FPS_MIN_MOVING_SEC) {
            return FirstTry.TOO_SHORT;
        }
        boolean lost = s.lostPercent > PC_FPS_MAX_LOST || f.pausesWithLoss >= FIRST_TRY_PAUSES;
        boolean aboveScreen = s.fps >= 90 && s.displayHz >= 48 && s.displayHz < s.fps * SCREEN_BELOW_FPS;
        if ((lost || aboveScreen) && SessionVerdict.deviceOverloaded(s)) {
            return FirstTry.OVERLOADED;
        }
        if (lost) {
            return FirstTry.NETWORK;
        }
        if (pcFallsShort(s)) {
            return FirstTry.PC;
        }
        if (f.shownFps > 0 && f.shownFps <= f.receivedFps * DEVICE_DROPS_RATIO) {
            return s.displayHz >= 50 && s.displayHz < s.fps * SCREEN_BELOW_FPS ? FirstTry.SCREEN : FirstTry.DEVICE;
        }
        if (f.pauses >= FIRST_TRY_PAUSES) {
            return FirstTry.PAUSES;
        }
        if (f.sentFps < s.fps * 0.9f) {
            return FirstTry.UNEVEN;
        }
        return s.latencyMs >= SLOW_LATENCY_MS ? FirstTry.SLOW : FirstTry.GOOD;
    }

    /** q-quantile of a histogram with 1 fps bins; -1 with fewer than 30 samples. */
    public static float histPercentile(int[] hist, float q) {
        return histPercentile(hist, q, 30);
    }

    public static float histPercentile(int[] hist, float q, int minSamples) {
        int n = 0;
        for (int c : hist) n += c;
        if (n < minSamples) {
            return -1f;
        }
        int target = (int) Math.ceil(n * q);
        int acc = 0;
        for (int i = 0; i < hist.length; i++) {
            acc += hist[i];
            if (acc >= target) {
                return i;
            }
        }
        return hist.length - 1;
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

    /** Length of the stream that just ended, until a screen has had the chance to ask about it. */
    private static volatile long endedSessionSec;

    /** The stream that just ended, short ones too, until a screen has looked at it. */
    private static volatile Session endedSession;

    /** Back from a stream: at most one message (result of the first try,
     * a better setting, the PC falling short, or an offer to send a report), and one a day besides
     * the first try, however many streams there are. */
    public static void maybeShowAdvice(final Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        visibleScreen = new WeakReference<>(activity);
        Session ended = endedSession;
        endedSession = null;
        boolean asked = false;
        try {
            asked = ended != null && maybeShowFirstTry(activity, ended);
            if (!asked) {
                // The stats question left pending, e.g. because the first answer led to Settings
                asked = AnonymousStats.maybeAsk(activity);
            }
        } catch (Throwable t) {
            LimeLog.warning("SessionStats: " + t);
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        if (!asked && !SessionNotices.quietOver(prefs)) {
            // Forget it instead of bringing it up tomorrow, when it's no longer about what was just played
            prefs.edit().putBoolean(PENDING_PREF, false).apply();
            endedSessionSec = 0;
            return;
        }
        try {
            if (!asked) {
                asked = ended != null && SessionNotices.maybeShow(activity, ended) || showAdvice(activity) ||
                        ended != null && pcFallsShort(ended) && maybeShowPcFpsNotice(activity, ended, null) ||
                        ended != null && SessionVerdict.wentBadly(ended) && DeviceReport.maybeAskAfterBadSession(activity);
            }
        } catch (Throwable t) {
            LimeLog.warning("SessionStats: " + t);
        }
        long sessionSec = endedSessionSec;
        endedSessionSec = 0;
        if (!asked && sessionSec > 0) {
            try {
                asked = DeviceReport.maybeAskAfterSession(activity, sessionSec);
            } catch (Throwable t) {
                LimeLog.warning("SessionStats: " + t);
            }
        }
        if (asked) {
            SessionNotices.markShown(prefs);
        }
    }

    /** True if it asked something. */
    private static boolean showAdvice(final Activity activity) {
        try {
            final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
            if (!prefs.getBoolean(PENDING_PREF, false)) {
                return false;
            }
            prefs.edit().putBoolean(PENDING_PREF, false).apply();
            if (!prefs.getBoolean(ADVICE_PREF_STRING, true)) {
                return false;
            }
            List<Session> history = load(prefs);
            final String current = PreferenceConfiguration.getSelectedFramePacingName(activity);
            final Advice advice = decide(history, current,
                    PreferenceConfiguration.recommendedFramePacing(activity));
            if (advice == null) {
                return maybeShowFpsAdvice(activity, prefs, history);
            }
            // "Not now" stores the time of the newest session then. Times, not counts: the
            // history is capped, so a count would stop growing at MAX_HISTORY.
            final String snoozeKey = SNOOZE_PREF_PREFIX + advice.from + ">" + advice.to;
            if (!snoozeOver(history, readSnooze(prefs, snoozeKey))) {
                return false;
            }
            final long newest = history.get(history.size() - 1).when;

            String fromName = pacingName(activity, advice.from);
            String toName = pacingName(activity, advice.to);
            String msg = advice.measured ?
                    activity.getString(history.get(history.size() - 1).toScreen == 0 ?
                            R.string.session_advice_measured_unseen : R.string.session_advice_measured, fromName, advice.fromMs, toName, advice.toMs,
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
            return true;
        } catch (Throwable t) {
            LimeLog.warning("SessionStats: " + t);
            return false;
        }
    }

    private static boolean maybeShowFpsAdvice(final Activity activity, final SharedPreferences prefs,
                                           List<Session> history) {
        final FpsAdvice advice = decideFps(history);
        if (advice == null) {
            return false;
        }
        // Only if the setting in use is still the one measured (the user may have changed it)
        String curFps = ProfilesManager.getInstance().getOverlayingSharedPreferences(activity)
                .getString(PreferenceConfiguration.FPS_PREF_STRING, PreferenceConfiguration.DEFAULT_FPS);
        if (!Integer.toString(advice.from).equals(curFps)) {
            return false;
        }
        final String snoozeKey = SNOOZE_PREF_PREFIX + "fps:" + advice.from + ">" + advice.to;
        if (!snoozeOver(history, readSnooze(prefs, snoozeKey))) {
            return false;
        }
        final long newest = history.get(history.size() - 1).when;
        LimeLog.info("SessionStats: fps advice " + advice.from + " -> " + advice.to +
                " (received " + advice.rxFps + ", shown " + advice.shownFps +
                ", cause " + advice.cause + ", screen " + advice.displayHz + " Hz)");
        final String msg = advice.cause == FpsAdvice.CAUSE_SCREEN ?
                activity.getString(R.string.session_advice_fps_screen, advice.from, advice.displayHz,
                        advice.rxFps, advice.shownFps, advice.to) :
                activity.getString(R.string.session_advice_fps, advice.from, advice.rxFps,
                        advice.shownFps, advice.to);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.session_advice_fps_title, advice.from))
                .setMessage(msg)
                .setPositiveButton(R.string.session_advice_switch, (d, w) -> {
                    applyFps(prefs, advice.to);
                    LimeLog.info("SessionStats: fps " + advice.from + " -> " + advice.to);
                })
                .setNegativeButton(R.string.session_advice_later, (d, w) ->
                        prefs.edit().putLong(snoozeKey, newest).apply())
                .setNeutralButton(R.string.session_advice_never, (d, w) ->
                        prefs.edit().putBoolean(ADVICE_PREF_STRING, false).apply())
                .create();
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
        return true;
    }

    /** Whether the next stream still counts as the first try. Also once after updating to this version. */
    public static boolean isFirstTry(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        int state = prefs.getInt(FIRST_TRY_PREF, 0);
        return prefs.getBoolean(ADVICE_PREF_STRING, true) && state >= 0 && state < FIRST_TRY_MAX;
    }

    /** Text for the start of the stream on the first try, or null. Counts as announced. */
    public static String announceFirstTry(Context context) {
        try {
            if (!isFirstTry(context)) {
                return null;
            }
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
            prefs.edit().putInt(FIRST_TRY_PREF, prefs.getInt(FIRST_TRY_PREF, 0) + 1).apply();
            return context.getString(R.string.first_try_hint);
        } catch (Throwable t) {
            LimeLog.warning("SessionStats: " + t);
            return null;
        }
    }

    /** The answer promised by announceFirstTry(): always something, good or bad. */
    private static boolean maybeShowFirstTry(final Activity activity, Session s) {
        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        int state = prefs.getInt(FIRST_TRY_PREF, 0);
        if (state <= 0) {
            return false;
        }
        FirstTry result = firstTry(s);
        LimeLog.info("SessionStats: first try: " + result + ", " + s.flow.text());
        if (result != FirstTry.TOO_SHORT || state >= FIRST_TRY_MAX) {
            prefs.edit().putInt(FIRST_TRY_PREF, FIRST_TRY_DONE).apply();
        }
        // Once the answer is closed, whether it went well or badly; not if nothing was measured
        final boolean measured = result != FirstTry.TOO_SHORT;
        final boolean[] toSettings = {false};
        final DialogInterface.OnDismissListener thenAsk = d -> {
            if (measured) {
                AnonymousStats.askLater(activity);
                if (!toSettings[0] && visibleScreen.get() == activity && !activity.isFinishing()) {
                    AnonymousStats.maybeAsk(activity);
                }
            }
        };
        if (result == FirstTry.PC && maybeShowPcFpsNotice(activity, s, thenAsk)) {
            return true;
        }
        int shown = Math.min(s.fps, s.flow.shownFps > 0 ? s.flow.shownFps : s.flow.receivedFps);
        final Map<String, String> back = SessionNotices.backTo60(activity, s);
        final boolean backTo60 = result == FirstTry.OVERLOADED && s.fps > 60 &&
                SessionNotices.inUse(activity, PreferenceConfiguration.FPS_PREF_STRING,
                        PreferenceConfiguration.DEFAULT_FPS, Integer.toString(s.fps));
        String msg;
        switch (result) {
            case TOO_SHORT: msg = activity.getString(R.string.first_try_short); break;
            case OVERLOADED:
                msg = activity.getString(R.string.first_try_overloaded, s.fps, Math.round(Math.max(s.latencyMs, s.decodeMs))) +
                        "\n\n" + activity.getString(!backTo60 ? R.string.first_try_overloaded_lower :
                        back.size() > 1 ? R.string.first_try_overloaded_1440 : R.string.first_try_overloaded_60);
                break;
            case NETWORK:
                msg = activity.getString("ethernet".equals(s.network) ?
                        R.string.first_try_network_cable : R.string.first_try_network, s.lostPercent);
                break;
            case SCREEN: msg = activity.getString(R.string.first_try_screen, Math.round(s.displayHz), shown, s.flow.receivedFps); break;
            case DEVICE: msg = activity.getString(R.string.first_try_device, shown, s.flow.receivedFps); break;
            case PAUSES: msg = activity.getString(R.string.first_try_pauses, s.flow.pauses, s.flow.longestPauseMs); break;
            case SLOW: msg = activity.getString(R.string.first_try_slow, shown, s.fps, Math.round(s.latencyMs)); break;
            case GOOD: msg = activity.getString(s.toScreen == 0 ? R.string.first_try_good_unseen : R.string.first_try_good, shown, s.fps, Math.round(s.latencyMs)); break;
            default: msg = activity.getString(R.string.first_try_uneven, s.flow.sentFps, s.fps); break;
        }
        AlertDialog.Builder b = new AlertDialog.Builder(activity)
                .setTitle(result == FirstTry.GOOD ? R.string.first_try_title_good : R.string.first_try_title)
                .setMessage(msg);
        if (backTo60) {
            b.setPositiveButton(back.size() > 1 ? R.string.first_try_use_1440_60 : R.string.first_try_use_60, (d, w) -> {
                LimeLog.info("SessionStats: first try, fps " + s.fps + " -> " + back);
                CodecTestActivity.apply(activity, back);
            }).setNegativeButton(R.string.session_advice_later, null);
        } else {
            b.setPositiveButton(android.R.string.ok, null);
        }
        if (result != FirstTry.GOOD && result != FirstTry.TOO_SHORT) {
            b.setNeutralButton(R.string.first_try_settings, (d, w) -> {
                toSettings[0] = true;
                activity.startActivity(new Intent(activity, StreamSettings.class));
            });
        }
        AlertDialog dialog = b.create();
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.setOnDismissListener(thenAsk);
        dialog.show();
        TvFocus.style(dialog);
        return true;
    }

    /** Changes nothing: says that the missing fps come from the PC and what to look at there. */
    private static boolean maybeShowPcFpsNotice(final Activity activity, Session last,
                                                DialogInterface.OnDismissListener onDismiss) {
        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        if (!prefs.getBoolean(ADVICE_PREF_STRING, true) || prefs.getBoolean(PC_FPS_NEVER_PREF, false)) {
            return false;
        }
        int sent = last.flow.sentFps;
        final String snoozeKey = PC_FPS_SNOOZE_PREFIX + last.fps;
        if (!snoozeOver(load(prefs), readSnooze(prefs, snoozeKey))) {
            return false;
        }
        // It only informs, so once shown it counts as read, also if closed with Back
        prefs.edit().putLong(snoozeKey, last.when).apply();
        LimeLog.info("SessionStats: the PC sent " + sent + " of " + last.fps + " fps");
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.session_pc_fps_title, sent, last.fps))
                .setMessage(activity.getString(R.string.session_pc_fps, last.fps, sent))
                .setPositiveButton(android.R.string.ok, null)
                .setNeutralButton(R.string.session_advice_never, (d, w) ->
                        prefs.edit().putBoolean(PC_FPS_NEVER_PREF, true).apply())
                .create();
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.setOnDismissListener(onDismiss);
        dialog.show();
        TvFocus.style(dialog);
        return true;
    }

    /** Same as applyFramePacing(), for the frame rate. The bitrate, if never set, follows it. */
    private static void applyFps(SharedPreferences prefs, int fps) {
        String value = Integer.toString(fps);
        prefs.edit().putString(PreferenceConfiguration.FPS_PREF_STRING, value).apply();
        try {
            ProfilesManager pm = ProfilesManager.getInstance();
            SettingsProfile active = pm.getActive();
            if (active != null && active.getOptions() != null &&
                    active.getOptions().containsKey(PreferenceConfiguration.FPS_PREF_STRING)) {
                Map<String, Object> options = new LinkedHashMap<>(active.getOptions());
                options.put(PreferenceConfiguration.FPS_PREF_STRING, value);
                active.setOptions(options);
                active.setModifiedUtc(System.currentTimeMillis());
                pm.update(active);
                LimeLog.info("SessionStats: fps also set in profile " + active.getName());
            }
        } catch (Throwable t) {
            LimeLog.warning("SessionStats: profile not updated: " + t);
        }
    }

    /** Snooze mark, or 0. Builds before this stored an int (a session count): start over then. */
    static long readSnooze(SharedPreferences prefs, String key) {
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

    static String pacingName(Context context, String value) {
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
