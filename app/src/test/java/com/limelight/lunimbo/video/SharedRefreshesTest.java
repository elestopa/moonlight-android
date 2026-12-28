package com.limelight.lunimbo.video;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.Random;

public class SharedRefreshesTest {
    private static final long P = 8_333_333, TO_SCREEN = 20_000_000;

    /** What the clock would say at that moment: the next deadline still to come, or an older one. */
    private static void add(SharedRefreshes.Count c, long now, int oldRefreshes) {
        long deadline = (now / P + 1 - oldRefreshes) * P;
        c.add(now, deadline + TO_SCREEN, deadline, P);
    }

    @Test
    public void countsWhatAScreenThatShowsTheNewestWouldLose() {
        // 1 ms of spread and a stream slightly slower than the screen
        Random random = new Random(1);
        SharedRefreshes.Count c = new SharedRefreshes.Count(120);
        long previousRefresh = -1;
        int lost = 0, n = 6000;
        for (int i = 0; i < n; i++) {
            long now = (long) (1e9 + i * P * 1.0007 + Math.max(-3, Math.min(3, random.nextGaussian())) * 1e6);
            long refresh = (now + 1_000_000 + P - 1) / P;
            if (refresh == previousRefresh) lost++;
            previousRefresh = refresh;
            add(c, now, i % 3);
        }
        assertEquals(n - 1, c.frames());
        assertEquals(100f * lost / (n - 1), c.percent(), 0.01f);
        assertTrue(c.percent() > 4 && c.percent() < 10);
    }

    @Test
    public void evenFramesLoseNothing() {
        SharedRefreshes.Count c = new SharedRefreshes.Count(120);
        for (int i = 1; i < 2000; i++) add(c, i * P + P / 2, 0);
        assertEquals(0, c.percent(), 0);
    }

    @Test
    public void unknownWithFewFrames() {
        SharedRefreshes.Count c = new SharedRefreshes.Count(120);
        for (int i = 1; i < SharedRefreshes.Count.MIN_FRAMES; i++) add(c, i * P, 0);
        assertEquals(-1, c.percent(), 0);
    }

    @Test
    public void moreFpsThanHzDoesNotCount() {
        SharedRefreshes.Count c = new SharedRefreshes.Count(240);
        for (int i = 1; i < 3000; i++) add(c, i * P / 2, 0);
        assertEquals(0, c.frames());
        assertEquals(-1, c.percent(), 0);
    }

    @Test
    public void framesAroundAPauseAreNotCompared() {
        SharedRefreshes.Count c = new SharedRefreshes.Count(120);
        add(c, 10 * P, 0);
        c.gap();
        add(c, 10 * P + 1000, 0);
        assertEquals(0, c.frames());
    }
}
