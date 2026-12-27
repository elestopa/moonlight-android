package com.limelight.fluidity;

import java.util.Arrays;
import java.util.Locale;

/**
 * What happened to each frame. A frame counts as thrown away only when the system still remembers it,
 * says that it was not shown, and a later one already was. Those it forgot first are "unknown".
 */
final class FrameLog {
    private static final byte SKIPPED = 1, SENT = 2, SHOWN = 3, DROPPED = 4, UNKNOWN = 5;

    interface Source {
        /** Time on screen, or one of the negative values of {@link FrameTimestamps}. */
        long presentTime(long frameId);
    }

    private final int from;
    private final long periodNs;
    private final double fps;
    private final byte[] state;
    private final long[] id, ready, asked, shown;
    private int oldest, sentEnd, lastShown = -1;
    private int late;

    /** from: the frames before this one are only for settling down. */
    FrameLog(int count, int from, double fps, long periodNs) {
        this.fps = fps;
        this.from = from;
        this.periodNs = periodNs;
        state = new byte[count];
        id = new long[count];
        ready = new long[count];
        asked = new long[count];
        shown = new long[count];
    }

    /** The app itself discarded it (queue full). */
    void skipped(int n) {
        state[n] = SKIPPED;
        sentEnd = n + 1;
    }

    void sent(int n, long frameId, long readyNs, long askedNs) {
        state[n] = frameId == 0 ? UNKNOWN : SENT;
        id[n] = frameId;
        ready[n] = readyNs;
        asked[n] = askedNs;
        sentEnd = n + 1;
    }

    /** The test itself was late with the frame: with many, the run says nothing about the mode. */
    void late(int n) {
        if (n >= from) {
            late++;
        }
    }

    /** Often: the system only remembers the last few frames. */
    void poll(Source source) {
        // Only what was known before this round: a later frame may be reported between two questions
        final int shownBefore = lastShown;
        for (int n = oldest; n < sentEnd; n++) {
            if (state[n] != SENT) {
                continue;
            }
            long t = source.presentTime(id[n]);
            if (t > 0) {
                state[n] = SHOWN;
                shown[n] = t;
                lastShown = Math.max(lastShown, n);
            } else if (t == FrameTimestamps.FORGOTTEN) {
                state[n] = UNKNOWN;
            } else if (n < shownBefore) {
                state[n] = DROPPED;
            }
        }
        while (oldest < sentEnd && state[oldest] != SENT) {
            oldest++;
        }
    }

    Result result(String mode) {
        Result r = new Result();
        r.mode = mode;
        r.late = late;
        long[] delays = new long[state.length];
        long previous = 0, first = 0, sum = 0;
        int onGrid = 0, steps = 0, previousFrame = 0;
        for (int n = from; n < sentEnd; n++) {
            r.frames++;
            switch (state[n]) {
                case SKIPPED:
                    r.skipped++;
                    break;
                case DROPPED:
                    r.dropped++;
                    break;
                case SHOWN:
                    delays[r.shown++] = shown[n] - ready[n];
                    sum += shown[n] - ready[n];
                    if (Math.abs(shown[n] - asked[n]) <= 1_000) {
                        r.echoed++;
                    }
                    if (previous != 0) {
                        // The picture moved on by more or less time than went by on the screen
                        double off = (n - previousFrame) * 1e9 / fps - (shown[n] - previous);
                        if (Math.abs(off) > 0.4 * Math.min(1e9 / fps, periodNs)) {
                            r.jumps++;
                        }
                        double refreshes = (double) (shown[n] - previous) / periodNs;
                        steps++;
                        if (refreshes > 0.5 && Math.abs(refreshes - Math.round(refreshes)) < 0.15) {
                            onGrid++;
                        }
                        r.repeats += Math.max(0, (int) Math.round(refreshes) - 1);
                    } else {
                        first = shown[n];
                    }
                    previous = shown[n];
                    previousFrame = n;
                    break;
                default:
                    r.unknown++;
                    break;
            }
        }
        r.seconds = (previous - first) / 1e9;
        r.gridPercent = steps > 0 ? 100.0 * onGrid / steps : 0;
        if (r.shown > 0) {
            Arrays.sort(delays, 0, r.shown);
            r.delayMs = sum / 1e6 / r.shown;
            r.delay95Ms = delays[Math.min(r.shown - 1, r.shown * 95 / 100)] / 1e6;
        }
        return r;
    }

    static final class Result {
        String mode, timings = "";
        int frames, shown, dropped, skipped, unknown, echoed, repeats, jumps, late;
        double seconds, gridPercent, delayMs, delay95Ms;

        private double percent(int n) {
            return frames > 0 ? 100.0 * n / frames : 0;
        }

        /** The times look like those of a real screen, for nearly every frame. */
        boolean timesAreReal() {
            return shown > 1 && percent(unknown) <= 5 && echoed * 20 <= shown && gridPercent >= 95;
        }

        /** The test kept its own pace. */
        boolean onTime() {
            return percent(late) <= 5;
        }

        String toLine() {
            return String.format(Locale.US, "%s: perdidos %.1f%% (Android %.1f, app %.1f), repetidos %.1f/s, saltos %.1f/s, "
                            + "retardo %.1f ms (p95 %.1f)\n   sin dato %.1f%%, eco %d, en rejilla %.0f%%, tarde %d%s%s%s",
                    mode, percent(dropped + skipped), percent(dropped), percent(skipped),
                    seconds > 0 ? repeats / seconds : 0, seconds > 0 ? jumps / seconds : 0, delayMs, delay95Ms, percent(unknown), echoed,
                    gridPercent, late, timesAreReal() ? "" : " · HORA NO FIABLE", onTime() ? "" : " · PRUEBA LENTA", timings);
        }
    }
}
