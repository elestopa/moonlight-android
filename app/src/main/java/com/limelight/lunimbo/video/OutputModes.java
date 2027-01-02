package com.limelight.lunimbo.video;

import java.util.List;

/**
 * Picks the output mode for a frame rate on a TV, a box or a stick, by what Android declares for that
 * output and not by the kind of device: a box may give 120 Hz at 1080p and only 60 at 4K, and what it
 * gives depends on the monitor it is plugged into. No Android classes, so it can be tested on the PC.
 */
public final class OutputModes {
    private OutputModes() {}

    /** 119.88 Hz counts as 120. */
    private static final float SAME_HZ = 2;

    public static final class Mode {
        public final int id;
        final int width, height;
        final float hz;

        public Mode(int id, int width, int height, float hz) {
            this.id = id;
            // Some devices declare them in portrait
            this.width = Math.max(width, height);
            this.height = Math.min(width, height);
            this.hz = hz;
        }

        boolean fits(int w, int h) {
            return width >= w && height >= h;
        }

        boolean sameSize(Mode o) {
            return width == o.width && height == o.height;
        }
    }

    /**
     * The mode to switch to, or null to stay: the current one is fast enough, or none is at that size.
     * The size in use first, then the largest; and the lowest rate that is enough.
     */
    public static Mode pick(List<Mode> modes, Mode current, int width, int height, float fps) {
        if (current.fits(width, height) && current.hz >= fps - SAME_HZ) {
            return null;
        }
        Mode best = null;
        for (Mode m : modes) {
            if (m.fits(width, height) && m.hz >= fps - SAME_HZ && (best == null || better(m, best, current))) {
                best = m;
            }
        }
        return best;
    }

    private static boolean better(Mode a, Mode b, Mode current) {
        if (a.sameSize(current) != b.sameSize(current)) {
            return a.sameSize(current);
        }
        if (!a.sameSize(b)) {
            return (long) a.width * a.height > (long) b.width * b.height;
        }
        return a.hz < b.hz;
    }

    /** The fastest rate at that size or larger; 0 if no mode is that large. */
    public static float maxHz(List<Mode> modes, int width, int height) {
        float max = 0;
        for (Mode m : modes) {
            if (m.fits(width, height)) {
                max = Math.max(max, m.hz);
            }
        }
        return max;
    }
}
