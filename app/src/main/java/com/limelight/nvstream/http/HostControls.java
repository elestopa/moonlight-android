package com.limelight.nvstream.http;

import java.util.Locale;

/**
 * Host control tiles that Vibepollo adds to the app list (Resume, Disconnect Monitor...).
 * They are not streamable apps: the host runs the action and answers /launch with a
 * status code. Apollo and Sunshine never use these UUIDs, so nothing here touches them.
 */
public final class HostControls {
    // Vibepollo src/remote_session.cpp: "9a1c5a25-58fe-40e0-b9aa-7d3f0000000" + control number
    private static final String VIBEPOLLO_PREFIX = "9a1c5a25-58fe-40e0-b9aa-7d3f0000000";
    public static final int RESUME = 1;
    public static final int DISCONNECT_MONITOR = 2;
    public static final int DISCONNECT_INPUT = 3;
    public static final int TERMINATE = 4;

    /** What the client should do with a failed /launch of a host control. */
    public enum Outcome {
        /** Not a host control, or a real error (503, 500...): keep the normal error dialog. */
        ERROR,
        /** The host did it (410 is how Apollo/Vibepollo report "done"). */
        DONE,
        /** The monitor or input was already gone (409 on Disconnect): nothing left to do. */
        ALREADY_DISCONNECTED,
        /** Resume of a session that already ended (404): the tile was stale. */
        SESSION_ENDED,
    }

    private HostControls() {}

    /** Control number (1..7) of a Vibepollo control UUID, or 0. */
    public static int control(String appUuid) {
        if (appUuid == null || appUuid.length() != VIBEPOLLO_PREFIX.length() + 1) {
            return 0;
        }
        String lower = appUuid.toLowerCase(Locale.ROOT);
        if (!lower.startsWith(VIBEPOLLO_PREFIX)) {
            return 0;
        }
        char c = lower.charAt(lower.length() - 1);
        return c >= '1' && c <= '7' ? c - '0' : 0;
    }

    public static Outcome classify(String appUuid, int errorCode) {
        int control = control(appUuid);
        if (control == 0) {
            return Outcome.ERROR;
        }
        switch (control) {
            case DISCONNECT_MONITOR:
            case DISCONNECT_INPUT:
                if (errorCode == 410) return Outcome.DONE;
                if (errorCode == 409) return Outcome.ALREADY_DISCONNECTED;
                return Outcome.ERROR;
            case TERMINATE:
                return errorCode == 410 ? Outcome.DONE : Outcome.ERROR;
            case RESUME:
                return errorCode == 404 ? Outcome.SESSION_ENDED : Outcome.ERROR;
            default:
                return Outcome.ERROR;
        }
    }
}
