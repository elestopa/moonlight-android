package com.limelight.lunimbo.video;

import java.util.Locale;

/**
 * What happened to each frame aimed at a refresh of its own, written to the log every few seconds so
 * that a real session can be replayed on a computer. Tenths of a millisecond: "gaps" from one frame
 * ready to the next, "age" from being received to being ready, and "aim" from ready to the refresh it
 * got. "size" is in hundreds of bytes. No Android calls, so it can be unit tested.
 */
public final class PresentLog {
    /** Android cuts log lines at about 4000 characters. */
    private static final int FRAMES_PER_LINE = 150;
    /** 5 s at 120 fps, with room to spare. */
    private static final int MAX = 750;

    private final StringBuilder gaps = new StringBuilder(), ages = new StringBuilder(),
            aims = new StringBuilder(), sizes = new StringBuilder();
    private final java.util.ArrayList<String> lines = new java.util.ArrayList<>();
    private long startNs, lastNs;
    private int inLine, total;

    public synchronized void add(long arrivalUs, long readyNs, long targetNs, int bytes) {
        if (total >= MAX) {
            return;
        }
        total++;
        if (inLine == 0) {
            startNs = lastNs = readyNs;
        }
        append(gaps, tenths(readyNs - lastNs));
        append(ages, tenths(readyNs - arrivalUs * 1000));
        append(aims, tenths(targetNs - readyNs));
        append(sizes, (bytes + 50) / 100);
        lastNs = readyNs;
        if (++inLine == FRAMES_PER_LINE) {
            endLine();
        }
    }

    /** What came since the last call. */
    public synchronized String[] takeLines() {
        if (inLine > 0) {
            endLine();
        }
        String[] result = lines.toArray(new String[0]);
        lines.clear();
        total = 0;
        return result;
    }

    private void endLine() {
        lines.add(String.format(Locale.US, "FramePresents: n=%d start=%d gaps=%s age=%s aim=%s size=%s",
                inLine, startNs, gaps, ages, aims, sizes));
        gaps.setLength(0);
        ages.setLength(0);
        aims.setLength(0);
        sizes.setLength(0);
        inLine = 0;
    }

    private static long tenths(long ns) {
        return Math.round(ns / 100_000.0);
    }

    private static void append(StringBuilder s, long value) {
        if (s.length() > 0) {
            s.append(',');
        }
        s.append(value);
    }
}
