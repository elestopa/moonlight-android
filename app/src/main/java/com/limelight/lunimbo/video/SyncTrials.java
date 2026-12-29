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
    /** Two minutes of video. With one, what was recorded on that TCL gave different answers in the same game. */
    static final int MIN_STRETCHES = 24;
    /** A stretch that took longer than this had fewer fps than asked for: it says little. */
    private static final double FULL_RATE = 1.1;
    /** Seconds not counted after each start, until the rules settle. */
    private static final int SETTLE_SECONDS = 2;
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
            return;
        }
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

    /** Null if there was too little to tell. */
    public synchronized Result result() {
        if (stretches < MIN_STRETCHES) {
            return null;
        }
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
