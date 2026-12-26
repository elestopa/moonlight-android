package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VsyncClockTest {
    private static final int REFRESHES = 7;

    private static boolean wrong(VsyncClock.Estimate e, double hz) {
        return e.wrong(REFRESHES, 1_000_000_000L, 1_000_000_000L + Math.round((REFRESHES - 1) * 1e9 / hz));
    }

    private static boolean dueWithin(VsyncClock.Estimate e, int refreshes) {
        for (int i = 0; i < refreshes; i++) {
            if (e.due()) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void aGoodEstimateIsKept() {
        VsyncClock.Estimate e = new VsyncClock.Estimate(true, 60);
        assertFalse("too soon", dueWithin(e, VsyncClock.Estimate.SETTLE - 1));
        assertTrue(e.due());
        assertFalse(wrong(e, 60.005));
        assertFalse("not looked at again", dueWithin(e, 1000));
    }

    @Test
    public void aBadEstimateIsMeasuredAgain() {
        VsyncClock.Estimate e = new VsyncClock.Estimate(true, 60);
        assertTrue(wrong(e, 59.93));
        assertTrue(dueWithin(e, VsyncClock.Estimate.SETTLE));
        assertFalse(wrong(e, 60.001));
    }

    @Test
    public void asksForLessAfterAWhileAndThenGivesUp() {
        VsyncClock.Estimate e = new VsyncClock.Estimate(true, 60);
        for (int i = 0; i < VsyncClock.Estimate.ATTEMPTS / 2; i++) {
            assertTrue(wrong(e, 60.015));
        }
        assertFalse(wrong(e, 60.015));

        VsyncClock.Estimate never = new VsyncClock.Estimate(true, 60);
        for (int i = 0; i < VsyncClock.Estimate.ATTEMPTS; i++) {
            assertTrue(wrong(never, 60.08));
        }
        assertFalse(wrong(never, 60.08));
    }

    @Test
    public void phonesAndUnknownModesAreLeftAlone() {
        assertFalse(dueWithin(new VsyncClock.Estimate(false, 60), 1000));
        VsyncClock.Estimate unknown = new VsyncClock.Estimate(true, 0);
        assertFalse(wrong(unknown, 59.93));
        assertFalse(dueWithin(unknown, 1000));
        VsyncClock.Estimate noTimelines = new VsyncClock.Estimate(true, 60);
        assertFalse(noTimelines.wrong(0, 0, 0));
        assertFalse(dueWithin(noTimelines, 1000));
    }

    @Test
    public void impossiblePeriodsAreReplaced() {
        assertEquals(16_666_667L, VsyncClock.periodNs(1_000, 16_667_667L, 8_333_333L));
        assertEquals(8_333_333L, VsyncClock.periodNs(1_000, 1_000, 8_333_333L));
        assertEquals(8_333_333L, VsyncClock.periodNs(0, 60_000_000L, 8_333_333L));
    }

    @Test
    public void nothingIsKnownBeforeTheFirstRefresh() {
        VsyncClock clock = new VsyncClock(null);
        assertNull(clock.latest());
        assertNull(clock.fresh(System.nanoTime()));
    }
}
