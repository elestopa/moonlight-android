package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Random;

public class OneFramePerRefreshTest {
    private static final long MS = 1_000_000L;
    private static final long PERIOD = 8_333_333L;
    /** From the deadline of a refresh to its presentation. */
    private static final long TO_SCREEN = 2 * PERIOD;

    private final OneFramePerRefresh policy = new OneFramePerRefresh(120);

    /** Refresh n has its deadline at n * PERIOD. The caller knows about the first one after now. */
    private long pick(long nowNs) {
        long deadline = (nowNs / PERIOD + 1) * PERIOD;
        return policy.pick(nowNs, deadline + TO_SCREEN, deadline, PERIOD);
    }

    private static long screen(long refresh) {
        return refresh * PERIOD + TO_SCREEN;
    }

    @Test
    public void aLoneFrameIsShownAsSoonAsPossible() {
        assertEquals(OneFramePerRefresh.NOW, pick(100 * PERIOD + 2 * MS));
        assertEquals(OneFramePerRefresh.NOW, pick(110 * PERIOD + 2 * MS));
        assertEquals(0, policy.total().moved);
    }

    @Test
    public void framesInConsecutiveRefreshesAreNotDelayed() {
        pick(100 * PERIOD + 2 * MS);
        for (int i = 101; i < 200; i++) {
            assertEquals(screen(i + 1), pick(i * PERIOD + 2 * MS));
        }
        assertEquals(0f, policy.total().addedMs(), 0f);
    }

    @Test
    public void theSecondFrameOfARefreshWaitsForTheNext() {
        pick(100 * PERIOD + MS);
        assertEquals(screen(102), pick(100 * PERIOD + 6 * MS));
        OneFramePerRefresh.Counters c = policy.total();
        assertEquals(1, c.moved);
        assertEquals(PERIOD / 1e6f / 2, c.addedMs(), 0.01f);
    }

    @Test
    public void aThirdOneReplacesTheWaitingFrameInsteadOfWaitingMore() {
        pick(100 * PERIOD + MS);
        pick(100 * PERIOD + 3 * MS);
        assertEquals(screen(102), pick(100 * PERIOD + 5 * MS));
        assertEquals(1, policy.total().replaced);
    }

    @Test
    public void aFrameTooCloseToTheDeadlineBelongsToTheNextRefresh() {
        pick(100 * PERIOD + 2 * MS);
        // Half a millisecond left: aimed at the one after, so it cannot push out the first one
        assertEquals(screen(102), pick(101 * PERIOD - MS / 2));
        assertEquals(0, policy.total().moved);
    }

    @Test
    public void theWaitIsGivenUpWhenItIsNotNeeded() {
        pick(100 * PERIOD + MS);
        pick(100 * PERIOD + 3 * MS);
        int refresh = 101;
        while (policy.total().catchups == 0) {
            assertTrue("never gave the wait up", refresh < 200);
            pick(refresh++ * PERIOD + 3 * MS);
        }
        assertEquals(OneFramePerRefresh.CATCHUP_FRAMES, policy.total().moved);
        int moved = policy.total().moved;
        for (int i = 0; i < 100; i++) {
            assertEquals(screen(refresh + 1), pick(refresh++ * PERIOD + 3 * MS));
        }
        assertEquals(moved, policy.total().moved);
    }

    @Test
    public void theWaitStaysWhileFramesOnlyJustMakeIt() {
        pick(100 * PERIOD + MS);
        pick(100 * PERIOD + 3 * MS);
        for (int i = 101; i < 1000; i++) {
            pick(i * PERIOD + 7 * MS);
        }
        assertEquals(0, policy.total().catchups);
    }

    @Test
    public void addedDelayIsUnknownWithFewFrames() {
        for (int i = 1; i < SharedRefreshes.Count.MIN_FRAMES; i++) pick(i * PERIOD + 2 * MS);
        assertEquals(-1, policy.total().knownAddedMs(), 0);
        pick(SharedRefreshes.Count.MIN_FRAMES * PERIOD + 2 * MS);
        assertEquals(0, policy.total().knownAddedMs(), 0.001f);
    }

    @Test
    public void nothingIsMovedWhenThePcSendsMoreThanTheScreenShows() {
        long period60 = 2 * PERIOD;
        for (int i = 0; i < 2000; i++) {
            long now = 100 * period60 + i * PERIOD + MS;
            long deadline = (now / period60 + 1) * period60;
            assertEquals(OneFramePerRefresh.NOW, policy.pick(now, deadline + period60, deadline, period60));
        }
        assertEquals(0, policy.total().moved);
        assertEquals(-1, policy.total().knownAddedMs(), 0);
    }

    @Test
    public void unevenArrivalsLoseFarFewerFrames() {
        Random random = new Random(1);
        int frames = 12000, lost = 0, lostBefore = 0;
        long previous = 0, lastTarget = 0, lastRefresh = 0;
        for (int i = 0; i < frames; i++) {
            // One millisecond of variation, and a screen a little slower than the PC's
            long now = Math.max(previous + MS / 5,
                    100 * PERIOD + (long) (i * PERIOD * 0.9996 + random.nextGaussian() * MS));
            previous = now;
            long earliest = screen((now + OneFramePerRefresh.MARGIN_NS + PERIOD - 1) / PERIOD);
            long target = pick(now);
            if (target == OneFramePerRefresh.NOW) {
                target = earliest;
            }
            if (target == lastTarget) {
                lost++;
            }
            if (earliest == lastRefresh) {
                lostBefore++;
            }
            lastTarget = target;
            lastRefresh = earliest;
        }
        assertTrue("before: " + lostBefore, lostBefore > frames * 0.05);
        assertTrue("now: " + lost, lost < frames * 0.01);
        assertTrue("added: " + policy.total().addedMs(), policy.total().addedMs() < 5f);
    }

    @Test
    public void theLogWindowStartsAgainAndTheTotalDoesNot() {
        pick(100 * PERIOD + MS);
        pick(100 * PERIOD + 3 * MS);
        assertEquals(2, policy.takeWindow().frames);
        assertEquals(0, policy.takeWindow().frames);
        assertEquals(2, policy.total().frames);
    }

    @Test
    public void aFlushForgetsTheQueuedFrames() {
        pick(100 * PERIOD + MS);
        policy.reset();
        assertEquals(OneFramePerRefresh.NOW, pick(100 * PERIOD + 3 * MS));
    }

    /**
     * A decoder with few output buffers, each one busy until the refresh after its own, and a PC a
     * little faster than the screen. Returns the average delay of the last tenth, in ms.
     */
    private double delayWithFewBuffers(boolean tellDecodeTime) {
        final int frames = 12000, buffers = 5;
        java.util.PriorityQueue<Long> busy = new java.util.PriorityQueue<>();
        double sum = 0;
        long ready = 0;
        for (int i = 0; i < frames; i++) {
            long arrival = 100 * PERIOD + (long) (i * PERIOD / 1.02);
            long start = arrival;
            while (!busy.isEmpty() && (busy.peek() <= start || busy.size() >= buffers)) {
                start = Math.max(start, busy.poll());
            }
            ready = Math.max(ready + 3 * MS, start + 5 * MS);
            if (tellDecodeTime) {
                policy.decoded(ready - arrival, PERIOD);
            }
            long target = pick(ready);
            long asap = (ready + MS) / PERIOD + 2;
            busy.add((target == OneFramePerRefresh.NOW ? asap : Math.max(asap, target / PERIOD)) * PERIOD + PERIOD);
            if (i >= frames * 9 / 10) {
                sum += (ready - arrival) / 1e6;
            }
        }
        return sum / (frames / 10);
    }

    @Test
    public void theDelayDoesNotPileUpWhenTheDecoderRunsOutOfBuffers() {
        double without = delayWithFewBuffers(false);
        assertTrue("without the guard: " + without, without > 200);
    }

    @Test
    public void itStepsAsideWhenTheDecoderIsHeldUp() {
        double with = delayWithFewBuffers(true);
        assertTrue("with the guard: " + with, with < 10);
        assertTrue(policy.total().pauses > 0);
    }

    @Test
    public void aSlowerDecoderThatIsNotHeldUpOnlyPausesItOnce() {
        for (int i = 0; i < 5000; i++) {
            policy.decoded(i < 1000 ? 5 * MS : 12 * MS, PERIOD);
        }
        assertEquals(1, policy.total().pauses);
        // Working again, at the decoder's new pace
        pick(100 * PERIOD + MS);
        assertEquals(screen(102), pick(100 * PERIOD + 3 * MS));
    }
}
