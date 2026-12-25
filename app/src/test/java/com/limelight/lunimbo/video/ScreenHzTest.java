package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;

public class ScreenHzTest {
    @Test
    public void missedVsyncsDoNotLowerTheRate() {
        long[] periods = new long[40];
        Arrays.fill(periods, 8_333_333L);
        for (int i = 0; i < 25; i++) {
            periods[i] = 16_666_666L;
        }
        assertEquals(120, ScreenHz.rate(periods), 0.1f);
    }

    @Test
    public void usualAndLowestRate() {
        ScreenHz s = new ScreenHz();
        assertEquals(-1, s.usual(), 0);
        assertEquals(-1, s.lowest(), 0);
        for (int i = 0; i < 6; i++) s.add(120);
        s.add(60);
        // Once may be a bad sample
        assertEquals(120, s.lowest(), 0);
        s.add(59.4f);
        assertEquals(120, s.usual(), 0);
        assertEquals(59, s.lowest(), 0);
        assertEquals(59.4f, s.current(), 0);
        s.add(-1);
        assertEquals(59.4f, s.current(), 0);
    }

    @Test
    public void nobodySeesMoreFramesThanTheScreenRefreshes() {
        assertEquals(60, ScreenHz.visibleFps(120, 60), 0);
        assertEquals(47, ScreenHz.visibleFps(47, 120), 0);
        assertEquals(120, ScreenHz.visibleFps(120, -1), 0);
    }
}
