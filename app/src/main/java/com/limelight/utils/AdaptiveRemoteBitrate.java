package com.limelight.utils;

import android.content.Context;
import android.content.SharedPreferences;

import com.limelight.LimeLog;
import com.limelight.preferences.PreferenceConfiguration;

/**
 * Automatic bitrate cap for Internet streams, learned per PC.
 *
 * Sunshine/Apollo can't change the bitrate mid-stream, so we adapt between sessions:
 * a clean remote session raises next session's cap a little, a session with repeated
 * "poor connection" warnings lowers it. Only used while the Internet bitrate setting
 * is 0 (automatic); a manual value is always respected.
 *
 * Metered networks (mobile data, hotspots) are learned apart and stay lower, so they
 * don't burn through a data plan or drag down the value learned on Wi-Fi.
 */
public class AdaptiveRemoteBitrate {
    private static final String PREFS = "diana_remote_bitrate";

    static final int MIN_CAP = 5000;
    static final int MAX_CAP = 100000;
    static final int METERED_START = 10000;
    static final int METERED_MAX_CAP = 20000;
    static final int STEP_UP = 5000;
    // Sessions shorter than this say too little about the connection
    static final long MIN_SESSION_MS = 2 * 60 * 1000;

    public static int getCap(Context context, String pcUuid, int userBitrate, boolean metered) {
        int fallback = Math.min(userBitrate,
                metered ? METERED_START : PreferenceConfiguration.DEFAULT_REMOTE_BITRATE_CAP);
        if (pcUuid == null) {
            return fallback;
        }
        int learned = prefs(context).getInt(key(pcUuid, metered), 0);
        return learned > 0 ? Math.min(learned, userBitrate) : fallback;
    }

    public static void recordSession(Context context, String pcUuid, boolean remote, int usedBitrate,
                                     int userBitrate, long durationMs, int poorEvents, boolean metered) {
        if (pcUuid == null || !remote || durationMs < MIN_SESSION_MS || usedBitrate <= 0) {
            return;
        }
        int next = nextCap(usedBitrate, userBitrate, durationMs, poorEvents, metered);
        LimeLog.info("Adaptive remote bitrate: " + usedBitrate + " -> " + next + " Kbps (" +
                poorEvents + " poor events in " + (durationMs / 1000) + " s)");
        prefs(context).edit().putInt(key(pcUuid, metered), next).apply();
    }

    private static String key(String pcUuid, boolean metered) {
        return metered ? pcUuid + ":metered" : pcUuid;
    }

    static int nextCap(int usedBitrate, int userBitrate, long durationMs, int poorEvents, boolean metered) {
        // Warnings per 10 minutes of play
        double rate = poorEvents * 600000.0 / durationMs;
        int next = usedBitrate;
        if (poorEvents == 0) {
            next = usedBitrate + STEP_UP;
        } else if (rate >= 3) {
            next = usedBitrate * 3 / 4;
        }
        next = Math.min(next, Math.min(userBitrate, metered ? METERED_MAX_CAP : MAX_CAP));
        return Math.max(next, Math.min(MIN_CAP, userBitrate));
    }

    public static void reset(Context context) {
        prefs(context).edit().clear().apply();
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
