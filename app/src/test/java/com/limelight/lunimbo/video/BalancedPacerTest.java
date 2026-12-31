package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.Random;

/** Plays a stream through the queue of "Balanced": 3 frames at most, the oldest dropped. */
public class BalancedPacerTest {
    private static final int SECONDS = 20;
    private static final int QUEUE = 3;

    private static final class Result {
        double shownFps;
        double droppedFps;
        double waitMs;
        /** Of the time between one frame shown and the next, in refreshes. */
        int minStep = Integer.MAX_VALUE, maxStep;
    }

    private static Result play(int fps, double hz, double jitterMs) {
        return play(fps, hz, hz, jitterMs);
    }

    /** The screen goes from one rate to another halfway. The first seconds aren't counted. */
    private static Result play(int fps, double hzBefore, double hzAfter, double jitterMs) {
        Random random = new Random(7);
        BalancedPacer pacer = new BalancedPacer(fps);
        ArrayDeque<Long> queue = new ArrayDeque<>();
        Result r = new Result();
        long start = 5_000_000_000L;
        long end = start + SECONDS * 1_000_000_000L;
        long counted = hzBefore == hzAfter ? start + 4_000_000_000L : start + (end - start) / 2 + 4_000_000_000L;
        long half = start + (end - start) / 2;
        int next = 0, refresh = 0, lastShown = -1, shown = 0, dropped = 0;
        double waited = 0;
        long arrival = start;
        for (double time = start + 1_300_000; time < end; refresh++) {
            long now = (long) time + random.nextInt(40_000); // Refresh times aren't exact either
            while (arrival <= now) {
                if (queue.size() == QUEUE) {
                    queue.poll();
                    if (now >= counted) dropped++;
                }
                queue.add(arrival);
                next++;
                arrival = start + (long) (next * 1e9 / fps + Math.abs(random.nextGaussian()) * jitterMs * 1e6);
            }
            if (pacer.isDue(now) && !queue.isEmpty()) {
                long frame = queue.poll();
                pacer.onShown(now, queue.size());
                if (now >= counted) {
                    shown++;
                    waited += (now - frame) / 1e6;
                    if (lastShown >= 0) {
                        r.minStep = Math.min(r.minStep, refresh - lastShown);
                        r.maxStep = Math.max(r.maxStep, refresh - lastShown);
                    }
                    lastShown = refresh;
                }
            }
            time += 1e9 / (time < half ? hzBefore : hzAfter);
        }
        double seconds = (end - counted) / 1e9;
        r.shownFps = shown / seconds;
        r.droppedFps = dropped / seconds;
        r.waitMs = waited / shown;
        return r;
    }

    private static void assertShown(double expected, Result r) {
        assertEquals(expected, r.shownFps, expected * 0.015);
    }

    @Test
    public void sixtyOn90HzShowsThemAll() {
        Result r = play(60, 90, 0);
        assertShown(60, r); // 45 before
        assertEquals(1, r.minStep);
        assertEquals(2, r.maxStep);
        assertShown(60, play(60, 90, 1));
    }

    @Test
    public void ninetyOn120HzShowsThemAll() {
        Result r = play(90, 120, 0);
        assertShown(90, r); // 60 before
        assertEquals(1, r.minStep);
        assertEquals(2, r.maxStep);
        assertShown(90, play(90, 120, 1));
    }

    @Test
    public void a120StreamUsesEveryRefreshAt120Hz() {
        Result r = play(120, 120, 0);
        assertShown(120, r);
        assertEquals(1, r.maxStep);
        assertShown(120, play(120, 120, 1));
    }

    @Test
    public void sixtyOn120HzStaysEven() {
        for (double hz : new double[] {120, 119.88, 120.1}) {
            Result r = play(60, hz, 0);
            assertShown(60, r);
            assertEquals(2, r.minStep);
            assertTrue("" + r.maxStep, r.maxStep <= 3);
        }
        assertEquals(2, play(60, 120, 0).maxStep);
        // A late one doesn't bring the next right behind it
        assertEquals(2, play(60, 120, 2).minStep);
    }

    @Test
    public void otherScreens() {
        assertShown(90, play(90, 144, 1)); // 72 before
        assertShown(120, play(120, 165, 1)); // 82 before
        assertShown(90, play(90, 90, 1));
        assertShown(60, play(60, 60, 1));
        assertShown(60, play(60, 144, 1));
        assertShown(30, play(30, 90, 1));
        assertShown(100, play(100, 120, 1));
    }

    @Test
    public void neverMoreThanTheScreenCan() {
        assertShown(60, play(120, 60, 1));
        assertShown(90, play(120, 90, 1));
    }

    @Test
    public void framesDontPileUpInTheQueue() {
        // Dropping the oldest of a full queue was where the lost ones went, and a full queue is delay
        for (int[] c : new int[][] {{60, 90}, {90, 120}, {90, 144}}) {
            Result r = play(c[0], c[1], 1);
            assertTrue(c[0] + " on " + c[1] + ": " + r.droppedFps, r.droppedFps < 0.5);
            assertTrue(c[0] + " on " + c[1] + ": " + r.waitMs, r.waitMs < 1000.0 / c[0] * 2);
        }
    }

    @Test
    public void followsAScreenThatChangesHalfway() {
        assertShown(90, play(90, 90, 120, 1));
        assertShown(60, play(60, 120, 90, 1));
        Result r = play(60, 90, 120, 0);
        assertShown(60, r);
        assertEquals(2, r.minStep);
    }
}
