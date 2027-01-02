package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Random;

public class EvenStepsTest {
    private static final double SCREEN_MS = 1000 / 59.939;

    private static final class Result {
        double unevenPercent, delayMs;
        int maxHeld;
        EvenSteps steps;
    }

    /** Ready times of the frames: a bit of jitter, and now and then a late one. */
    private static double[] arrivals(double fps, double jitterMs, double lateShare, int seconds, long seed) {
        Random r = new Random(seed);
        double[] a = new double[(int) (fps * seconds)];
        double last = 0;
        for (int n = 0; n < a.length; n++) {
            double t = 1000 + n * 1000 / fps + Math.abs(r.nextGaussian()) * jitterMs;
            if (r.nextDouble() < lateShare) {
                t += 3 + r.nextDouble() * 15;
            }
            last = Math.max(last + 0.05, t);
            a[n] = last;
        }
        return a;
    }

    /** A screen that takes the newest frame handed over, as Android does, and tells it 150 ms later. */
    private static Result play(boolean on, double[] ready, double fps, double phaseMs, boolean realTimes) {
        EvenSteps steps = new EvenSteps(on, 60.000004f);
        Random r = new Random(5);
        ArrayDeque<long[]> reports = new ArrayDeque<>();
        int next = 0, newest = -1, shown = -1, uneven = 0, counted = 0, inside = 0, maxHeld = 0;
        long handed = 0;
        double delay = 0;
        double pick = phaseMs;
        double loop = 0;
        while (next < ready.length) {
            loop += 0.25 + r.nextDouble() * 0.5;
            // The refreshes since the last turn of the renderer loop
            while (pick <= loop) {
                if (newest > shown) {
                    if (shown >= 0 && pick > 6000) {
                        counted++;
                        uneven += newest - shown == 2 ? 0 : 1;
                    }
                    delay += pick > 6000 ? pick - (1000 + newest * 1000 / fps) : 0;
                    long at = (long) ((pick - 0.6 + r.nextGaussian() * 0.1) * 1e6);
                    reports.add(new long[]{(long) ((pick + 150) * 1e6), newest, realTimes ? at : handed});
                    shown = newest;
                }
                pick += SCREEN_MS;
            }
            long now = (long) (loop * 1e6);
            while (!reports.isEmpty() && reports.peek()[0] <= now) {
                long[] s = reports.poll();
                steps.onShown(s[1] * 1000 + 7, s[2]);
            }
            while (next < ready.length && ready[next] <= loop) {
                steps.offer(next, next * 1000L + 7, now);
                next++;
                inside++;
            }
            int index;
            while ((index = steps.poll(now)) >= 0) {
                assertTrue("in order", index > newest);
                assertEquals(index * 1000L + 7, steps.polledPtsUs());
                newest = index;
                handed = now;
                inside--;
            }
            maxHeld = Math.max(maxHeld, inside);
        }
        Result res = new Result();
        res.unevenPercent = 100.0 * uneven / counted;
        res.delayMs = delay / counted;
        res.maxHeld = maxHeld;
        res.steps = steps;
        return res;
    }

    @Test
    public void evensTheStepsForLittleDelay() {
        double worst = 0, added = 0;
        int played = 0;
        for (double fps : new double[]{119.88, 120, 120.5}) {
            for (double phase = 0; phase < 16; phase += 5) {
                double[] a = arrivals(fps, 2.2, 0.02, 60, 11 + (long) phase);
                Result off = play(false, a, fps, phase, true);
                Result on = play(true, a, fps, phase, true);
                String text = String.format("fps=%.2f phase=%.0f off=%.1f%% on=%.1f%% delay=+%.2f", fps, phase,
                        off.unevenPercent, on.unevenPercent, on.delayMs - off.delayMs);
                assertTrue(text, on.unevenPercent < 6);
                // With luck the frames come far from the refresh, and there is nothing to even out
                worst = Math.max(worst, off.unevenPercent);
                assertTrue(text, on.unevenPercent < Math.max(6, off.unevenPercent * 0.5));
                // One frame and a bit at worst, if the PC and the screen keep in step at the wrong moment
                assertTrue(text, on.delayMs - off.delayMs < 1000 / fps + 2);
                added += on.delayMs - off.delayMs;
                played++;
                assertTrue(text, on.maxHeld <= EvenSteps.MAX_HELD);
            }
        }
        assertTrue(worst > 20);
        assertTrue("added " + added / played, added / played < 6);
    }

    @Test
    public void measuresTheScreenAndTheStepsAlsoWhenOff() {
        double[] a = arrivals(120, 2.2, 0.02, 60, 3);
        Result off = play(false, a, 120, 4, true);
        assertEquals(59.939, off.steps.measuredHz(), 0.01);
        assertEquals(off.unevenPercent, off.steps.total().unevenPercent(), 2);
        assertEquals(0, off.steps.total().held);
        assertEquals(0, off.maxHeld);
        assertTrue(Math.abs(off.steps.shortestWaitNs() + 600_000) < 1_000_000);
    }

    @Test
    public void holdsNothingWithoutRealTimes() {
        Result on = play(true, arrivals(120, 2.2, 0.02, 30, 3), 120, 4, false);
        assertEquals(0, on.steps.total().held);
        assertEquals(0, on.steps.measuredHz(), 0);
    }

    @Test
    public void addsNothingWhenThePcSendsFewerFrames() {
        double[] a = arrivals(60, 2.2, 0.02, 40, 3);
        Result off = play(false, a, 60, 4, true);
        Result on = play(true, a, 60, 4, true);
        assertEquals(off.delayMs, on.delayMs, 0.3);
    }

    @Test
    public void lettingGoWhenTheScreenGoesQuiet() {
        EvenSteps steps = play(true, arrivals(120, 1, 0, 10, 3), 120, 4, true).steps;
        long later = 60_000_000_000L;
        assertFalse(steps.active(later));
        for (int n = 5000; n < 5005; n++) {
            steps.offer(n, n * 1000L, later);
        }
        int count = 0;
        while (steps.poll(later) >= 0) {
            count++;
        }
        assertTrue(count >= 5);
    }

    @Test
    public void flushForgetsTheBuffers() {
        EvenSteps steps = new EvenSteps(true, 60);
        steps.offer(1, 1000, 1_000_000);
        steps.reset();
        assertEquals(-1, steps.poll(2_000_000));
        steps.offer(2, 2000, 3_000_000);
        assertEquals(2, steps.poll(3_000_000));
    }

    @Test
    public void onlyTwoFramesPerRefresh() {
        for (float hz : Arrays.asList(60f, 59.94f, 60.000004f)) {
            assertTrue(EvenSteps.fits(120, hz));
        }
        assertFalse(EvenSteps.fits(120, 120));
        assertFalse(EvenSteps.fits(60, 60));
        assertFalse(EvenSteps.fits(90, 60));
        assertFalse(EvenSteps.fits(120, 50));
        assertFalse(EvenSteps.fits(120, 0));
    }
}
