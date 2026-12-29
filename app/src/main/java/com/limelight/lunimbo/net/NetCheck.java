package com.limelight.lunimbo.net;

import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where the network stops now and then: between this device and the router, or beyond it. Both are asked
 * at the same time for half a minute. What stops the first stretch stops both answers at once; what is
 * beyond the router only shows in those of the PC.
 * No Android calls, so it can be unit tested.
 */
final class NetCheck {
    private NetCheck() {}

    static final int STEP_MS = 200;
    static final int SECONDS = 30;
    static final int STEPS = SECONDS * 1000 / STEP_MS;

    /** An answer this much later than usual counts as a delay: about two frames at 60 fps. */
    static final float LATE_MS = 30;
    /** Without an answer in this time, it counts as none. */
    static final int NO_ANSWER_MS = 1000;
    /** Fewer delays than this in half a minute can be chance. */
    static final int MIN_DELAYS = 3;
    /**
     * But a single one this long, in steps (2 s), is a real cut. A lost packet alone doesn't get there:
     * the PC's step waits {@link #NO_ANSWER_MS} for it.
     */
    static final int LONG_CUT_STEPS = 2000 / STEP_MS;
    /** Both sides are asked at almost the same time, not exactly at the same time. */
    private static final int NEARBY_STEPS = 2;
    /** Most of the delays have to be on the same side to name it. */
    private static final float CLEAR_SHARE = 0.75f;

    /** A router late more often than one in this many answers matches the PC's delays by chance. */
    private static final int RELIABLE_SHARE = 20;

    enum Verdict {
        GOOD,
        /** The PC doesn't answer, so there is nothing to compare. */
        NO_PC,
        /** The PC's answers come late, and the router's too at those moments. */
        BEFORE_ROUTER,
        /** Only the PC's answers come late. */
        AFTER_ROUTER,
        /** Late, but the router doesn't answer, or not reliably. */
        ROUTER_UNKNOWN,
        /** Some with the router and some without. */
        BOTH
    }

    /** The answers of one side, one per step in ms; NaN where there was none. */
    static final class Path {
        final float[] ms;
        final boolean[] late;
        final int answered;
        /** Late or missing answers in a row are one delay. */
        final int delays;
        /** The longest of them, in steps. */
        final int longestDelay;
        final float usualMs, worstMs;

        Path(float[] ms) {
            this.ms = ms;
            float[] ok = new float[ms.length];
            int n = 0;
            for (float v : ms) {
                if (!Float.isNaN(v)) {
                    ok[n++] = v;
                }
            }
            ok = Arrays.copyOf(ok, n);
            Arrays.sort(ok);
            answered = n;
            usualMs = n > 0 ? ok[n / 2] : Float.NaN;
            worstMs = n > 0 ? ok[n - 1] : Float.NaN;
            late = new boolean[ms.length];
            int count = 0, row = 0, longest = 0;
            for (int i = 0; i < ms.length; i++) {
                late[i] = Float.isNaN(ms[i]) || ms[i] > usualMs + LATE_MS;
                if (late[i] && (i == 0 || !late[i - 1])) {
                    count++;
                }
                row = late[i] ? row + 1 : 0;
                longest = Math.max(longest, row);
            }
            delays = count;
            longestDelay = longest;
        }

        boolean answers() {
            return answered * 2 >= ms.length && ms.length > 0;
        }

        int lateSteps() {
            int n = 0;
            for (boolean l : late) {
                if (l) n++;
            }
            return n;
        }

        boolean lateNear(int from, int to) {
            for (int i = Math.max(0, from - NEARBY_STEPS); i <= Math.min(late.length - 1, to + NEARBY_STEPS); i++) {
                if (late[i]) {
                    return true;
                }
            }
            return false;
        }
    }

    static Verdict verdict(Path router, Path pc) {
        if (!pc.answers()) {
            return Verdict.NO_PC;
        }
        if (pc.delays < MIN_DELAYS && pc.longestDelay < LONG_CUT_STEPS) {
            // Whatever the router says: many answer pings when they have nothing better to do
            return Verdict.GOOD;
        }
        // A router that is late far more often than the PC behind it is just not in a hurry to answer
        if (!router.answers() || router.lateSteps() > Math.max(2 * pc.lateSteps(), pc.ms.length / RELIABLE_SHARE)) {
            return Verdict.ROUTER_UNKNOWN;
        }
        int together = 0;
        for (int i = 0; i < pc.late.length; i++) {
            if (!pc.late[i] || i > 0 && pc.late[i - 1]) {
                continue;
            }
            int end = i;
            while (end + 1 < pc.late.length && pc.late[end + 1]) {
                end++;
            }
            if (router.lateNear(i, end)) {
                together++;
            }
        }
        if (together >= pc.delays * CLEAR_SHARE) {
            return Verdict.BEFORE_ROUTER;
        }
        return pc.delays - together >= pc.delays * CLEAR_SHARE ? Verdict.AFTER_ROUTER : Verdict.BOTH;
    }

    private static final Pattern PING_LINE = Pattern.compile("seq=(\\d+).*time=([\\d.]+)");

    /** Puts one line of ping's output in its step. False if it isn't an answer. */
    static boolean readPing(String line, float[] ms) {
        Matcher m = PING_LINE.matcher(line);
        if (!m.find()) {
            return false;
        }
        try {
            int step = Integer.parseInt(m.group(1)) - 1;
            float v = Float.parseFloat(m.group(2));
            if (step < 0 || step >= ms.length || v > NO_ANSWER_MS) {
                return false;
            }
            ms[step] = v;
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    static float[] noAnswers() {
        float[] ms = new float[STEPS];
        Arrays.fill(ms, Float.NaN);
        return ms;
    }
}
