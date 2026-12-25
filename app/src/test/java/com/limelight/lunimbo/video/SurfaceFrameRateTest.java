package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SurfaceFrameRateTest {
    private static void check(float expected, float fps, float desired, float current, boolean reduce, boolean tv) {
        assertEquals(expected, SurfaceFrameRate.choose(fps, desired, current, reduce, tv), 0.01f);
    }

    @Test
    public void phoneAsksForTheRefreshRateThatWasPicked() {
        check(120, 60, 120, 60, false, false);
        check(120, 120, 120, 60, false, false);
        check(90, 90, 90, 120, false, false);
    }

    @Test
    public void lowestRefreshRateWhenTheUserPrefersIt() {
        check(60, 60, 120, 120, true, false);
        check(60, 60, 120, 120, true, true);
    }

    @Test
    public void trueFrameRateWhenNoRefreshRateSuitsIt() {
        check(120, 120, 60, 60, false, false);
        check(120, 120, 60, 60, false, true);
    }

    @Test
    public void tvStaysWhereItIsIfThatSuitsTheStream() {
        check(60, 60, 120, 60, false, true);
        check(120, 60, 120, 120, false, true);
    }

    @Test
    public void tvLeavesARefreshRateThatDoesNotSuitTheStream() {
        check(60, 60, 60, 50, false, true);
        check(120, 120, 120, 60, false, true);
    }
}
