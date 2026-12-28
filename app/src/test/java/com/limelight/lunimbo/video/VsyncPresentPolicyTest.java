package com.limelight.lunimbo.video;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.Random;

/**
 * Plays a 60 fps stream with uneven frame times on a simulated 60 Hz screen that, like
 * SurfaceFlinger, shows the newest frame that is due and silently drops the older ones.
 */
public class VsyncPresentPolicyTest {
    private static final long P = 16_666_667L;
    private static final long LEAD = 15_666_667L; // deadline -> on screen, as on the TCL

    private static final class Result {
        double delayMs, shownFps, worstShownFps = 1000;
        long marginNs;
    }

    /** mode: 0 release at once ("Prefer lowest latency"), 1 smooth, 2 intermediate. */
    private static Result play(int mode, double jitterMs, double burstChance, long hiddenSlackNs, int offsetRefreshes) {
        Result total = new Result();
        final int phases = 20, frames = 3600;
        for (int ph = 0; ph < phases; ph++) {
            Random rnd = new Random(ph + 1);
            VsyncPresentPolicy policy = new VsyncPresentPolicy(mode == 2);
            ArrayDeque<long[]> queue = new ArrayDeque<>(); // pts us, due, reaches the system at, ideal
            long prevReady = 0, slot = 10;
            double delay = 0;
            int shown = 0;
            for (int n = 0; n < frames; n++) {
                long ideal = 1_000_000_000L + (long) (n * P * 1.00003) + ph * P / phases;
                long ready = ideal + (long) (rnd.nextGaussian() * jitterMs * 1e6);
                if (rnd.nextDouble() < burstChance) {
                    ready += (long) (-Math.log(rnd.nextDouble() + 1e-12) * 8e6);
                }
                ready = Math.max(ready, prevReady + 1_500_000L);
                prevReady = ready;
                // Refreshes whose latch passed before this frame was ready
                while (slot * P - LEAD + hiddenSlackNs < ready + 800_000L) {
                    long[] best = null;
                    for (Iterator<long[]> it = queue.iterator(); it.hasNext(); ) {
                        long[] f = it.next();
                        if (f[1] <= slot * P) {
                            best = f;
                            it.remove();
                        }
                    }
                    if (best != null) {
                        delay += slot * P - best[3];
                        shown++;
                        policy.onShown(best[0], (slot + offsetRefreshes) * P);
                    }
                    slot++;
                }
                long next = ready / P * P; // some refresh around now, as Choreographer would give
                long due = mode == 0 ? ready :
                        policy.pick(n * 1000L, ready, next, next - LEAD, P) - P / 4;
                queue.add(new long[]{n * 1000L, due, ready, ideal});
            }
            double fps = shown / (frames / 60.0);
            total.delayMs += delay / shown / 1e6 / phases;
            total.shownFps += fps / phases;
            total.worstShownFps = Math.min(total.worstShownFps, fps);
            total.marginNs += policy.getMarginNs() / phases;
        }
        return total;
    }

    private static String line(String name, Result r) {
        return String.format(java.util.Locale.US, "%s: %.1f ms, %.1f fps (worst %.1f), margin %.2f ms",
                name, r.delayMs, r.shownFps, r.worstShownFps, r.marginNs / 1e6);
    }

    @Test
    public void intermediateSitsBetweenTheOtherTwo() {
        for (double[] j : new double[][]{{1, .02}, {1.5, .04}, {2, .05}, {3, .1}}) {
            for (long hidden : new long[]{0, 2_000_000L}) {
                Result now = play(0, j[0], j[1], hidden, 0);
                Result smooth = play(1, j[0], j[1], hidden, 0);
                Result mid = play(2, j[0], j[1], hidden, 0);
                String all = "jitter " + j[0] + " hidden " + hidden / 1e6 + "\n  " + line("now", now) + "\n  "
                        + line("smooth", smooth) + "\n  " + line("mid", mid);
                System.out.println(all);
                assertTrue(all, mid.delayMs < smooth.delayMs - 1);
                assertTrue(all, mid.shownFps > smooth.shownFps - 2.5);
                assertTrue(all, mid.worstShownFps > now.worstShownFps + 5);
            }
        }
    }

    /** The wait stays for two seconds, then one frame is skipped. */
    @Test
    public void patientSkipsAfterTwoSeconds() {
        VsyncPresentPolicy p = VsyncPresentPolicy.patient();
        long base = 1000 * P, deadline = base - LEAD;
        p.pick(1, deadline - 10_000_000L, base, deadline, P);
        for (int i = 1; i <= 121; i++) {
            long d = deadline + (i - 1) * P;
            p.pick(1 + i, d - 8_000_000L, base + (i - 1) * P, d, P);
            assertEquals(i == 121 ? 1 : 0, p.takeCounters()[1]);
        }
    }

    @Test
    public void patientDoesNotSkipWithoutTimeToSpare() {
        VsyncPresentPolicy p = VsyncPresentPolicy.patient();
        long base = 1000 * P, deadline = base - LEAD;
        p.pick(1, deadline - 10_000_000L, base, deadline, P);
        for (int i = 0; i < 200; i++) {
            long d = deadline + i * P;
            p.pick(2 + i, d - VsyncPresentPolicy.SMOOTH_MARGIN_NS - 500_000L, base + i * P, d, P);
        }
        assertEquals(0, p.takeCounters()[1]);
    }

    @Test
    public void totalsCountWaitsAndSharedRefreshes() {
        VsyncPresentPolicy p = new VsyncPresentPolicy(true);
        long base = 1000 * P, now = base - LEAD - 8_000_000L;
        p.pick(1, now, base, base - LEAD, P);          // on time
        p.pick(2, now, base, base - LEAD, P);          // same refresh: waits for the next
        p.pick(3, now, base, base - LEAD, P);          // came together too: shares it with the one before
        p.pick(4, now + 5 * P, base + 5 * P, base + 5 * P - LEAD, P);
        assertArrayEquals(new int[]{4, 2, 1}, p.totals());
    }

    /** A TV that shows everything one refresh later than announced must not push the margin up. */
    @Test
    public void constantScreenDelayDoesNotSpoilTheMargin() {
        Result r = play(2, 2, .05, 2_000_000L, 1);
        assertTrue(line("offset", r), r.marginNs < VsyncPresentPolicy.SMOOTH_MARGIN_NS);
    }

    @Test
    public void twoFramesForTheSameRefreshTakeOneEach() {
        for (boolean fast : new boolean[]{false, true}) {
            VsyncPresentPolicy p = new VsyncPresentPolicy(fast);
            long present = 100 * P, deadline = present - LEAD;
            assertEquals(present, p.pick(1, deadline - 8_000_000L, present, deadline, P));
            assertEquals(present + P, p.pick(2, deadline - 5_000_000L, present, deadline, P));
        }
    }

    /** Three frames at once used to aim the third at the refresh of the second, and one was lost. */
    @Test
    public void aBurstNeverPutsTwoFramesOnTheSameRefresh() {
        VsyncPresentPolicy p = new VsyncPresentPolicy(false);
        long present = 10 * P, deadline = present - 15_000_000L;
        for (int i = 0; i < 3; i++) {
            assertEquals(present + i * P, p.pick(i + 1, deadline - 8_000_000L + i * 1_000_000L, present, deadline, P));
        }
    }
    @Test
    public void aFrameThatMissesTheDeadlineGoesToTheNextRefresh() {
        VsyncPresentPolicy p = new VsyncPresentPolicy(true);
        long present = 100 * P, deadline = present - LEAD;
        assertEquals(present + P, p.pick(1, deadline - 1_000_000L, present, deadline, P));
    }

    /** Frames that would only just make the earlier refresh keep their extra refresh. */
    @Test
    public void noCatchUpWhenThereIsNoTimeToSpare() {
        assertEquals(0, catchupsWithSpare(500_000L));
        assertEquals(1, catchupsWithSpare(4_000_000L));
    }

    private static int catchupsWithSpare(long spareNs) {
        VsyncPresentPolicy p = new VsyncPresentPolicy(true);
        long base = 1000 * P, deadline = base - LEAD;
        p.pick(1, deadline - 10_000_000L, base, deadline, P);
        for (int i = 0; i < 20; i++) {
            long d = deadline + i * P;
            p.pick(2 + i, d - VsyncPresentPolicy.SMOOTH_MARGIN_NS - spareNs, base + i * P, d, P);
        }
        return p.takeCounters()[1];
    }
}
