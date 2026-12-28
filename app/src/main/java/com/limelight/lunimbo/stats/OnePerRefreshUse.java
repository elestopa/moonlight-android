package com.limelight.lunimbo.stats;

/**
 * Whether whoever tries "one frame per refresh" keeps it or turns it off again, for the anonymous
 * stats and without any ID. The install remembers on its own where it is, and the session in which
 * that changes carries one word. Each word goes out once per install at most, so the receiver only
 * has to add them up, and it can't tell that two of them came from the same person:
 *
 * first: first session with it on. kept: SETTLED sessions in a row with it on. dropped: after
 * trying it, SETTLED in a row with it off. dropped_later: the same, after "kept".
 *
 * Several sessions in a row because turning it off once is how people compare. Only sessions in
 * which it did act, or was off and could have acted, count: with other settings it says nothing.
 *
 * Pure logic, no Android calls, so it can be unit tested.
 */
final class OnePerRefreshUse {
    static final int SETTLED = 3;

    private static final String TRYING = "trying", KEPT = "kept", DONE = "done";

    /** To be stored until the next session. */
    final String state;
    /** What to send with this session, or null. */
    final String news;

    private OnePerRefreshUse(String state, String news) {
        this.state = state;
        this.news = news;
    }

    /** @param state what the last session left, "" if none; "phase:sessions in a row:on or off" */
    static OnePerRefreshUse after(String state, SessionStats.Session s) {
        boolean on = s.onePerRefresh && s.onePerRefreshAddedMs >= 0;
        boolean off = !s.onePerRefresh && s.sharedRefreshPercent >= 0;
        String[] parts = state.split(":");
        String phase = parts[0];
        if ((!on && !off) || DONE.equals(phase)) {
            return new OnePerRefreshUse(state, null);
        }
        if (!TRYING.equals(phase) && !KEPT.equals(phase)) {
            return on ? new OnePerRefreshUse(TRYING + ":1:on", "first") : new OnePerRefreshUse(state, null);
        }

        String now = on ? "on" : "off";
        int row = 1;
        if (parts.length == 3 && parts[2].equals(now)) {
            try {
                row = Math.min(SETTLED, Integer.parseInt(parts[1]) + 1);
            } catch (NumberFormatException ignored) {
            }
        }
        if (row >= SETTLED) {
            if (off) {
                return new OnePerRefreshUse(DONE, KEPT.equals(phase) ? "dropped_later" : "dropped");
            }
            if (TRYING.equals(phase)) {
                return new OnePerRefreshUse(KEPT + ":" + row + ":on", "kept");
            }
        }
        return new OnePerRefreshUse(phase + ":" + row + ":" + now, null);
    }
}
