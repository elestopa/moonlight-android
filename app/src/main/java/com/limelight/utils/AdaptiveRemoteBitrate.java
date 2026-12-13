package com.limelight.utils;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.TrafficStats;
import android.os.Build;
import android.os.Process;
import android.os.SystemClock;

import com.limelight.LimeLog;

import java.util.TreeSet;

/**
 * Automatic bitrate for Internet streams, learned per PC and per network.
 *
 * Sunshine/Apollo can't change the bitrate mid-stream, so we adapt between sessions. A clean
 * session doubles the next one's bitrate until it reaches the normal (home) video bitrate,
 * which is the only ceiling: it already reflects the resolution, the fps and the device.
 * A bad session drops straight to what actually got through while the connection was
 * choking, which covers both the PC's upload and the client's download.
 * Only used while the setting is 0 (automatic); a manual value is always respected.
 *
 * Metered networks (mobile data, hotspots) stay lower to protect the data plan.
 */
public class AdaptiveRemoteBitrate {
    private static final String PREFS = "diana_remote_bitrate";
    private static final String LAST_KEY = "last_recommended";

    static final int MIN_CAP = 5000;
    static final int START = 30000;
    static final int METERED_START = 10000;
    static final int METERED_MAX_CAP = 20000;
    // A clean session has to last this long to count; a bad one shows much sooner
    static final long MIN_CLEAN_MS = 2 * 60 * 1000;
    static final long MIN_BAD_MS = 15 * 1000;

    /** Time and data received while the stream reported a poor connection. */
    public static class Meter {
        private long poorSinceMs = -1, poorSinceBytes;
        private long poorMs, poorBytes;
        private int events;

        public void setPoor(boolean poor) {
            setPoor(poor, SystemClock.elapsedRealtime(), TrafficStats.getUidRxBytes(Process.myUid()));
        }

        synchronized void setPoor(boolean poor, long nowMs, long rxBytes) {
            if (poor && poorSinceMs < 0) {
                events++;
                poorSinceMs = nowMs;
                poorSinceBytes = rxBytes;
            } else if (!poor && poorSinceMs >= 0) {
                poorMs += nowMs - poorSinceMs;
                if (rxBytes > poorSinceBytes && poorSinceBytes >= 0) {
                    poorBytes += rxBytes - poorSinceBytes;
                }
                poorSinceMs = -1;
            }
        }

        synchronized int getEvents() {
            return events;
        }

        synchronized long getPoorMs() {
            return poorMs;
        }

        /** Kbps that got through while the connection was poor, or 0 if there's too little data. */
        synchronized int getDeliveredKbps() {
            return poorMs < 3000 ? 0 : (int) Math.min(Integer.MAX_VALUE, poorBytes * 8 / poorMs);
        }
    }

    /** Identifies PC + current network. Read it when the stream starts: the network may change later. */
    public static String key(Context context, String pcUuid, boolean metered) {
        if (pcUuid == null) {
            return null;
        }
        return metered ? pcUuid + ":metered" : pcUuid + ":" + networkId(context);
    }

    public static int getCap(Context context, String key, int userBitrate, boolean metered) {
        int learned = key == null ? 0 : prefs(context).getInt(key, 0);
        int cap = learned > 0 ? learned : firstCap(getDownlinkKbps(context), metered);
        return Math.min(cap, userBitrate);
    }

    // The client's download is the only thing known before the first session with a PC
    static int firstCap(int downlinkKbps, boolean metered) {
        int start = metered ? METERED_START : START;
        if (downlinkKbps > 0) {
            start = (int) Math.min(start, downlinkKbps * 6L / 10);
        }
        return Math.max(start, MIN_CAP);
    }

    public static void recordSession(Context context, String key, int usedBitrate, long durationMs,
                                     Meter meter, boolean metered) {
        if (key == null || usedBitrate <= 0) {
            return;
        }
        SharedPreferences prefs = prefs(context);
        int learned = prefs.getInt(key, 0);
        boolean hadBad = prefs.getBoolean(key + ":bad", false);
        boolean bad = isBad(durationMs, meter.getEvents(), meter.getPoorMs());
        int next = nextCap(usedBitrate, learned, durationMs, bad, meter.getEvents(),
                meter.getDeliveredKbps(), hadBad, metered);
        LimeLog.info("Adaptive remote bitrate: " + usedBitrate + " -> " + next + " Kbps (" +
                meter.getEvents() + " poor events, " + meter.getPoorMs() / 1000 + " s poor at " +
                meter.getDeliveredKbps() + " Kbps, in " + (durationMs / 1000) + " s)");
        if (next > 0) {
            prefs.edit().putInt(key, next).putBoolean(key + ":bad", hadBad || bad)
                    .putInt(LAST_KEY, next).apply();
        }
    }

    static boolean isBad(long durationMs, int events, long poorMs) {
        return durationMs >= MIN_BAD_MS && events > 0 &&
                (events * 600000.0 / durationMs >= 3 || poorMs * 20 >= durationMs);
    }

    /** Returns what to use next time, or 0 if nothing is known yet. */
    static int nextCap(int used, int learned, long durationMs, boolean bad, int events,
                       int deliveredKbps, boolean hadBad, boolean metered) {
        int next;
        if (bad) {
            next = used * 3 / 4;
            if (deliveredKbps > 0) {
                // Video is ~80% of the traffic (the rest is error correction), plus some margin.
                // Never below a quarter at once, in case the connection just dropped out.
                next = Math.max(Math.min(next, (int) (deliveredKbps * 65L / 100)), used / 4);
            }
        } else if (events == 0 && durationMs >= MIN_CLEAN_MS) {
            // Go up carefully once we know this connection has a limit.
            // "used" may be below what was learned if the normal bitrate is lower.
            next = Math.max(learned, (int) Math.min(hadBad ? used * 5L / 4 : used * 2L, Integer.MAX_VALUE));
        } else {
            return learned;
        }
        if (metered) {
            next = Math.min(next, METERED_MAX_CAP);
        }
        return Math.max(next, MIN_CAP);
    }

    /** What automatic would use after the last session away from home, or 0 if there wasn't one. */
    public static int getLastRecommended(Context context) {
        return prefs(context).getInt(LAST_KEY, 0);
    }

    public static void reset(Context context) {
        prefs(context).edit().clear().apply();
    }

    private static int getDownlinkKbps(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return 0;
        }
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities caps = cm.getNetworkCapabilities(cm.getActiveNetwork());
        return caps == null ? 0 : caps.getLinkDownstreamBandwidthKbps();
    }

    // The Wi-Fi name needs the location permission, so tell networks apart by gateway and DNS.
    // Two homes with the same router setup share a value, which then just adapts again.
    private static String networkId(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return "any";
        }
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        Network network = cm.getActiveNetwork();
        LinkProperties link = network == null ? null : cm.getLinkProperties(network);
        if (link == null) {
            return "any";
        }
        TreeSet<String> parts = new TreeSet<>();
        for (RouteInfo route : link.getRoutes()) {
            if (route.isDefaultRoute() && route.getGateway() != null) {
                parts.add(String.valueOf(route.getGateway().getHostAddress()).replaceAll("%.*", ""));
            }
        }
        for (java.net.InetAddress dns : link.getDnsServers()) {
            parts.add(String.valueOf(dns.getHostAddress()).replaceAll("%.*", ""));
        }
        return Integer.toHexString(parts.hashCode());
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
