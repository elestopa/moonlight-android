package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ShownFpsTest {
    private static final long MS = 1_000_000L;
    private static final long T0 = 1_000_000 * MS;

    private interface Shown {
        boolean at(long ms);
    }

    /** Frames at a steady fps, told every batchMs, with a window per second. Returns each window's fps. */
    private static float[] run(int seconds, double fps, int batchMs, Shown shown) {
        ShownFps s = new ShownFps();
        float[] out = new float[seconds];
        int next = 0;
        for (int ms = 1; ms <= seconds * 1000; ms++) {
            if (ms % batchMs == 0) {
                for (; next * 1000 / fps < ms; next++) {
                    long t = (long) (next * 1000 / fps);
                    if (shown.at(t)) {
                        s.onShown(T0 + (long) (next * 1e9 / fps));
                    }
                }
            }
            if (ms % 1000 == 0) {
                out[ms / 1000 - 1] = s.onWindow(T0 + ms * MS);
            }
        }
        return out;
    }

    @Test
    public void batchesDontMakeItJump() {
        for (int batch : new int[]{1, 130, 270, 350, 450}) {
            float[] fps = run(20, 62, batch, t -> true);
            assertEquals(-1f, fps[0], 0f);
            for (int i = 1; i < fps.length; i++) {
                assertEquals("batch " + batch + " second " + i, 62, fps[i], 1.5);
            }
        }
    }

    @Test
    public void steadyDropShows() {
        // The device shows one of every two frames from second 10
        float[] fps = run(20, 60, 270, t -> t < 10_000 || (t * 60 / 1000) % 2 == 0);
        assertEquals(60, fps[8], 1.5);
        for (int i = 13; i < fps.length; i++) {
            assertTrue("second " + i + ": " + fps[i], fps[i] < 35);
        }
    }

    @Test
    public void shortStopShows() {
        // Nothing shown for 600 ms, wherever it falls in the second
        for (int start = 10_000; start < 11_000; start += 100) {
            final int from = start;
            float min = 1000;
            for (float f : run(20, 60, 270, t -> t < from || t >= from + 600)) {
                if (f >= 0) min = Math.min(min, f);
            }
            assertTrue("stop at " + start + ": " + min, min < 50);
        }
    }

    @Test
    public void nothingShownIsZero() {
        float[] fps = run(20, 60, 1, t -> t < 10_000);
        assertEquals(0, fps[13], 0f);
        assertEquals(0, fps[19], 0f);
    }

    @Test
    public void uselessTimesFallBackToCounting() {
        for (long bad : new long[]{0, Long.MAX_VALUE}) {
            ShownFps s = new ShownFps();
            float fps = 0;
            for (int sec = 1; sec <= 5; sec++) {
                for (int i = 0; i < 60; i++) s.onShown(bad);
                fps = s.onWindow(T0 + sec * 1000 * MS);
            }
            assertEquals(60, fps, 0.1);
        }
    }
}
