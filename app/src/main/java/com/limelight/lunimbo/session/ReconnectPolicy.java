package com.limelight.lunimbo.session;

import com.limelight.nvstream.jni.MoonBridge;

/**
 * Decides whether a stream that dropped by itself should be connected again without asking.
 * All attempts after one drop share the same time window, so a network that takes a while to come
 * back (a router changing channel needs 20-40 s) doesn't end in an error dialog, and one that is
 * really gone doesn't keep us trying forever.
 */
public final class ReconnectPolicy {
    public static final long WINDOW_MS = 60_000;
    public static final long MIN_STREAM_MS = 10_000;
    /** How long to wait for this device to get any network back after a drop. */
    public static final long MAX_NO_NETWORK_MS = 90_000;

    private ReconnectPolicy() {}

    /** @param firstDropAt when the first drop happened, or -1 if this isn't a reconnection */
    public static boolean insideWindow(long firstDropAt, long now) {
        return firstDropAt >= 0 && now >= firstDropAt && now - firstDropAt < WINDOW_MS;
    }

    /**
     * While this device has no network at all, keep waiting for it (up to 90 s from the
     * drop) instead of trying to connect and failing. The minute of attempts starts again when
     * the network comes back after it ran out.
     */
    public static boolean keepWaitingForNetwork(long firstDropAt, long now) {
        return firstDropAt >= 0 && now >= firstDropAt && now - firstDropAt < MAX_NO_NETWORK_MS;
    }

    /** A running stream was cut. */
    public static boolean afterDrop(long firstDropAt, long now, long streamedMs) {
        if (insideWindow(firstDropAt, now)) {
            return true;
        }
        // Only a stream that was really playing, so a setup that never works doesn't loop
        return streamedMs >= MIN_STREAM_MS;
    }

    /** False if the stream ended for a reason that connecting again won't fix. */
    public static boolean canHelp(int errorCode, int portTestResult) {
        switch (errorCode) {
            case MoonBridge.ML_ERROR_GRACEFUL_TERMINATION:
            case MoonBridge.ML_ERROR_UNEXPECTED_EARLY_TERMINATION:
            case MoonBridge.ML_ERROR_PROTECTED_CONTENT:
            case MoonBridge.ML_ERROR_FRAME_CONVERSION:
                // The host ended the stream or the stream can't work
                return false;
        }

        // Blocked ports won't fix themselves
        return portTestResult == MoonBridge.ML_TEST_RESULT_INCONCLUSIVE || portTestResult == 0;
    }

    /** A connection attempt failed before any video. */
    public static boolean afterFailedAttempt(long firstDropAt, long now, int errorCode) {
        if (isRefusal(errorCode)) {
            return false;
        }
        return insideWindow(firstDropAt, now);
    }

    /** The host answered and said no: retrying won't help, and its own message says why. */
    public static boolean isRefusal(int errorCode) {
        switch (errorCode) {
            case 0:   // not paired, can't launch
            case 401:
            case 403:
            case 599: // the session belongs to another device
                return true;
            default:
                return false;
        }
    }
}
