package com.limelight.utils;

/**
 * Decides whether a stream that dropped by itself should be connected again without asking.
 * All attempts after one drop share the same time window, so a network that takes a while to come
 * back (a router changing channel needs 20-40 s) doesn't end in an error dialog, and one that is
 * really gone doesn't keep us trying forever.
 */
public final class ReconnectPolicy {
    public static final long WINDOW_MS = 60_000;
    public static final long MIN_STREAM_MS = 10_000;

    private ReconnectPolicy() {}

    /** @param firstDropAt when the first drop happened, or -1 if this isn't a reconnection */
    public static boolean insideWindow(long firstDropAt, long now) {
        return firstDropAt >= 0 && now >= firstDropAt && now - firstDropAt < WINDOW_MS;
    }

    /** A running stream was cut. */
    public static boolean afterDrop(long firstDropAt, long now, long streamedMs) {
        if (insideWindow(firstDropAt, now)) {
            return true;
        }
        // Only a stream that was really playing, so a setup that never works doesn't loop
        return streamedMs >= MIN_STREAM_MS;
    }

    /** A connection attempt failed before any video. */
    public static boolean afterFailedAttempt(long firstDropAt, long now, int errorCode) {
        switch (errorCode) {
            case 0:   // the host answered and said no (not paired, can't launch)
            case 401:
            case 403:
            case 599: // the session belongs to another device
                return false;
        }
        return insideWindow(firstDropAt, now);
    }
}
