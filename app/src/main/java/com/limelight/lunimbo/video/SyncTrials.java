package com.limelight.lunimbo.video;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * What each way of handing the frames over to the screen would have given in this stream, worked out
 * at the same time and with the same frames: when they arrived, when the decoder had them ready and
 * where the refreshes were. Playing twice says less, because no two streams are alike.
 *
 * It only calculates: the frames go out with the settings in use. What it can't know is what the
 * frames that wait would do to the decoder, which has fewer buffers left meanwhile.
 *
 * Only for a stream with as many fps as the screen has Hz: with more refreshes to spare lowest
 * latency has nothing to lose, and with fewer some frames have to go whatever is done.
 *
 * Pure logic, no Android calls, so it can be unit tested. add() runs on the renderer thread.
 */
public final class SyncTrials {
    public enum Mode {
        /** Lowest latency. */
        LATENCY,
        /** Lowest latency with one frame per refresh. */
        ONE_PER_REFRESH,
        /** Balanced, synced: intermediate. */
        INTERMEDIATE,
        /** Balanced, synced: what "automatic" does on Realtek. Elsewhere automatic doesn't sync. */
        PATIENT,
        /** Balanced, synced: always. */
        ALWAYS
    }

    /**
     * Uneven frames, of 100, from which a stretch looks rough: 3-4 a second at 120 fps, 2 at 60. The
     * same limit as the offer of "one frame per refresh".
     */
    static final float ROUGH_STRETCH = 3;
    /**
     * Rough stretches, of 100, from which a mode isn't smooth. It goes by stretches and not by the average
     * because lowest latency depends on how the PC and the screen happen to line up, which drifts: on
     * a TCL it went from 0.5 to 15 uneven frames of 100 within the same game.
     */
    public static final float SMOOTH_PERCENT = 10;
    static final int STRETCH_SECONDS = 5;
    /**
     * Three minutes of video, if it isn't clear before. On the frames recorded on that TCL, two minutes in a
     * row gave the answer of the whole game 7 times out of 10, and three, always.
     */
    static final int MIN_STRETCHES = 36;
    /** Rough stretches that rule a mode out, and seconds without one that are enough for {@link #settled}. */
    static final int RULED_OUT = 3, CLEAR_STRETCHES = 9;
    /** A stretch that took longer than this had fewer fps than asked for: it says little. */
    private static final double FULL_RATE = 1.1;
    /** Seconds not counted after each start, until the rules settle. */
    private static final int SETTLE_SECONDS = 2;
    /** Long enough not to be the screen changing its rate when the stream starts. */
    private static final int OTHER_RATE_SECONDS = 15;
    /** Closer than this in delay, the smoother one is worth more. */
    private static final float SAME_DELAY_MS = 1;
    /** As smooth as another one, in uneven frames of 100. */
    private static final float SAME_UNEVEN = 0.3f;
    /** A step this much of a refresh away from the one the PC gave is uneven. */
    private static final double UNEVEN_STEP = 0.75;
    /** More than this between two frames: the PC or the network stopped, and nothing here avoids it. */
    private static final long STOP_NS = 100_000_000L;
    /** From the release to the buffer being ready for the system to take, as in OneFramePerRefresh. */
    private static final long MARGIN_NS = 1_000_000L;

    private final int fps;
    private final long streamPeriodNs;
    private final Trial[] trials = new Trial[Mode.values().length];
    private long lastArrivalNs;
    private int settling;
    private int inStretch, stretches;
    /** Nothing seen since the last gap: it is called for every frame while nobody is looking. */
    private boolean clean;
    private long stretchNs;
    /** Frames in a row with the screen at a rate that isn't the stream's. */
    private int otherRate;

    public SyncTrials(float streamFps) {
        fps = Math.max(1, Math.round(streamFps));
        streamPeriodNs = 1_000_000_000L / fps;
        for (Mode m : Mode.values()) {
            trials[m.ordinal()] = new Trial(m);
        }
        gap();
    }

    /** What came before says nothing about the next frame. */
    public synchronized void gap() {
        if (clean) {
            // Starting over makes 15 KB of new objects, too much for every frame
            return;
        }
        clean = true;
        lastArrivalNs = 0;
        settling = SETTLE_SECONDS * fps;
        inStretch = 0;
        stretchNs = 0;
        for (Trial t : trials) {
            t.restart(fps);
        }
    }

    /**
     * A frame is out of the decoder.
     * @param presentNs  when the next refresh Choreographer knows about will be on screen
     * @param deadlineNs the deadline to reach it
     */
    public synchronized void add(long arrivalNs, long nowNs, long presentNs, long deadlineNs, long periodNs) {
        if (Math.abs(periodNs - streamPeriodNs) > streamPeriodNs / 20) {
            otherRate++;
            return;
        }
        otherRate = 0;
        long sinceLast = arrivalNs - lastArrivalNs;
        if (lastArrivalNs != 0 && (sinceLast <= 0 || sinceLast > STOP_NS)) {
            gap();
        }
        clean = false;
        lastArrivalNs = arrivalNs;
        boolean counts = settling <= 0;
        if (!counts) {
            settling--;
        } else {
            inStretch++;
            stretchNs += sinceLast;
        }
        long k = refreshesToWait(nowNs + MARGIN_NS, deadlineNs, periodNs);
        long earliest = presentNs + k * periodNs;
        for (Trial t : trials) {
            long target = t.pick(arrivalNs, nowNs, presentNs, deadlineNs, periodNs, earliest);
            if (counts) {
                t.count(target, arrivalNs, sinceLast, periodNs);
            }
            t.lastTargetNs = target;
        }
        if (inStretch == STRETCH_SECONDS * fps) {
            boolean full = stretchNs <= STRETCH_SECONDS * 1e9 * FULL_RATE;
            stretches += full ? 1 : 0;
            for (Trial t : trials) {
                t.endStretch(full, inStretch);
            }
            inStretch = 0;
            stretchNs = 0;
        }
    }

    private static long refreshesToWait(long readyNs, long deadlineNs, long periodNs) {
        return deadlineNs >= readyNs ? 0 : (readyNs - deadlineNs + periodNs - 1) / periodNs;
    }

    /** Of video that counts, so far. */
    public synchronized int seconds() {
        return stretches * STRETCH_SECONDS;
    }

    /** The screen has had other Hz than the stream has fps for so long that there is nothing to wait for. */
    public synchronized boolean atOtherRate() {
        return otherRate >= OTHER_RATE_SECONDS * fps;
    }

    /** Whether there is an answer: nothing more to look at. */
    public synchronized boolean enough() {
        return stretches >= MIN_STRETCHES || stretches >= CLEAR_STRETCHES && settled(true) && settled(false);
    }

    /**
     * That a mode stutters shows soon; that it doesn't, takes longer, because how the PC and the screen line up
     * drifts. So it stops early only when everything with less delay has already stuttered, and what is
     * left holds the frames to the refreshes and hasn't once.
     */
    private boolean settled(boolean realtek) {
        Result r = current();
        Mode best = r.best(realtek);
        if (best == Mode.LATENCY || best == Mode.INTERMEDIATE || trials[best.ordinal()].rough > 0) {
            return false;
        }
        for (Trial t : trials) {
            if ((t.mode != Mode.PATIENT || realtek) && r.delayMs(t.mode) < r.delayMs(best) &&
                    (t.rough < RULED_OUT || r.isSmooth(t.mode))) {
                return false;
            }
        }
        return true;
    }

    /** Null if there was too little to tell. */
    public synchronized Result result() {
        return enough() ? current() : null;
    }

    /** What there is so far, to go on in another stream: several short games add up. Empty if nothing. */
    public synchronized String state() {
        if (stretches == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder().append(stretches);
        for (Trial t : trials) {
            sb.append(';').append(t.mode.name()).append(' ').append(Math.round(t.delayNs / 1000)).append(' ')
                    .append(t.uneven).append(' ').append(t.rough);
        }
        return sb.toString();
    }

    /** Goes on from {@link #state()}. Before the first frame; anything else in it is ignored. */
    public synchronized void restore(String state) {
        if (state == null || state.isEmpty()) {
            return;
        }
        try {
            String[] parts = state.split(";");
            int before = Integer.parseInt(parts[0]);
            long[][] sums = new long[trials.length][];
            for (int i = 1; i < parts.length; i++) {
                String[] p = parts[i].split(" ");
                sums[Mode.valueOf(p[0]).ordinal()] =
                        new long[]{Long.parseLong(p[1]), Long.parseLong(p[2]), Long.parseLong(p[3])};
            }
            for (long[] sum : sums) {
                if (sum == null) {
                    return;
                }
            }
            stretches = before;
            for (Trial t : trials) {
                long[] sum = sums[t.mode.ordinal()];
                t.delayNs = sum[0] * 1000.0;
                t.uneven = (int) sum[1];
                t.rough = (int) sum[2];
            }
        } catch (RuntimeException ignored) {
            // From another version: start from nothing
        }
    }

    private Result current() {
        Result r = new Result();
        float frames = (float) stretches * STRETCH_SECONDS * fps;
        for (Trial t : trials) {
            r.put(t.mode, (float) (t.delayNs / 1e6 / frames), 100f * t.uneven / frames, 100f * t.rough / stretches);
        }
        return r;
    }

    private static final class Trial {
        final Mode mode;
        private VsyncPresentPolicy sync;
        private OneFramePerRefresh perRefresh;
        long lastTargetNs;
        // Of the full stretches, and of the one under way
        double delayNs, delayNowNs;
        int uneven, unevenNow;
        int rough;

        Trial(Mode mode) {
            this.mode = mode;
        }

        void restart(int fps) {
            lastTargetNs = 0;
            endStretch(false, 0);
            switch (mode) {
                case ONE_PER_REFRESH: perRefresh = new OneFramePerRefresh(fps); break;
                case INTERMEDIATE: sync = new VsyncPresentPolicy(true); break;
                case PATIENT: sync = VsyncPresentPolicy.patient(); break;
                case ALWAYS: sync = new VsyncPresentPolicy(false); break;
                default: break;
            }
        }

        long pick(long arrivalNs, long nowNs, long presentNs, long deadlineNs, long periodNs, long earliest) {
            if (sync != null) {
                return sync.pick(arrivalNs / 1000, nowNs, presentNs, deadlineNs, periodNs);
            }
            if (perRefresh != null) {
                perRefresh.decoded(nowNs - arrivalNs, periodNs);
                long target = perRefresh.pick(nowNs, presentNs, deadlineNs, periodNs);
                return target == OneFramePerRefresh.NOW ? earliest : target;
            }
            return earliest;
        }

        void count(long target, long arrivalNs, long sinceLast, long periodNs) {
            delayNowNs += target - arrivalNs;
            // Frames that the PC sent 22 ms apart may be one or two refreshes apart; not none, nor three
            long steps = Math.round((double) (target - lastTargetNs) / periodNs);
            if (Math.abs(steps * periodNs - sinceLast) >= UNEVEN_STEP * periodNs) {
                unevenNow++;
            }
        }

        void endStretch(boolean valid, int frames) {
            if (valid) {
                delayNs += delayNowNs;
                uneven += unevenNow;
                rough += 100f * unevenNow > ROUGH_STRETCH * frames ? 1 : 0;
            }
            delayNowNs = 0;
            unevenNow = 0;
        }
    }

    /** Arrival to screen in ms, uneven frames of 100 and rough stretches of 100, for each mode. */
    public static final class Result {
        private final Map<Mode, float[]> values = new EnumMap<>(Mode.class);

        void put(Mode mode, float delayMs, float unevenPercent, float roughPercent) {
            values.put(mode, new float[]{delayMs, unevenPercent, roughPercent});
        }

        public boolean has(Mode mode) {
            return mode != null && values.containsKey(mode);
        }

        public float delayMs(Mode mode) {
            return values.get(mode)[0];
        }

        public float unevenPercent(Mode mode) {
            return values.get(mode)[1];
        }

        public float roughPercent(Mode mode) {
            return values.get(mode)[2];
        }

        public boolean isSmooth(Mode mode) {
            return roughPercent(mode) <= SMOOTH_PERCENT;
        }

        /**
         * The least delay of those that look smooth here; if none does, the smoothest.
         * @param realtek whether {@link Mode#PATIENT} can be chosen on this device
         */
        public Mode best(boolean realtek) {
            Mode best = null;
            for (Mode m : values.keySet()) {
                if (m == Mode.PATIENT && !realtek || !isSmooth(m)) {
                    continue;
                }
                float less = best == null ? 0 : delayMs(best) - delayMs(m);
                if (best == null || less > SAME_DELAY_MS ||
                        less >= -SAME_DELAY_MS && unevenPercent(m) < unevenPercent(best) - SAME_UNEVEN) {
                    best = m;
                }
            }
            return best != null ? best : smoothest(realtek);
        }

        /** The fewest uneven frames; of two alike, the one with less delay. */
        public Mode smoothest(boolean realtek) {
            float fewest = Float.MAX_VALUE;
            for (Mode m : values.keySet()) {
                if (m != Mode.PATIENT || realtek) {
                    fewest = Math.min(fewest, unevenPercent(m));
                }
            }
            Mode best = null;
            for (Mode m : values.keySet()) {
                if ((m != Mode.PATIENT || realtek) && unevenPercent(m) <= fewest + SAME_UNEVEN &&
                        (best == null || delayMs(m) < delayMs(best))) {
                    best = m;
                }
            }
            return best;
        }

        /** "LATENCY 40.2 4.8 35;ONE_PER_REFRESH 44.8 0.9 0": for the history kept on the device. */
        public String text() {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<Mode, float[]> e : values.entrySet()) {
                sb.append(sb.length() > 0 ? ";" : "").append(String.format(Locale.US, "%s %.1f %.1f %.0f",
                        e.getKey().name(), e.getValue()[0], e.getValue()[1], e.getValue()[2]));
            }
            return sb.toString();
        }

        /** Null if there is nothing in it, or it comes from another version. */
        public static Result parse(String text) {
            if (text == null || text.isEmpty()) {
                return null;
            }
            try {
                Result r = new Result();
                for (String part : text.split(";")) {
                    String[] p = part.split(" ");
                    r.put(Mode.valueOf(p[0]), Float.parseFloat(p[1]), Float.parseFloat(p[2]), Float.parseFloat(p[3]));
                }
                return r;
            } catch (RuntimeException e) {
                return null;
            }
        }
    }
}
