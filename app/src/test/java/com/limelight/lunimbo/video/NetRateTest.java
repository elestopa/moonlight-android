package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class NetRateTest {
    private final NetRate rate = new NetRate();

    @Test
    public void repeatedReadingKeepsTheRate() {
        assertEquals(-1, rate.update(5000, 1000), 0);
        assertEquals(1000, rate.update(6000, 2000), 0.01);
        assertEquals(1000, rate.update(6000, 3000), 0.01);
        // The two seconds since the last change, not a double rate
        assertEquals(1000, rate.update(8000, 4000), 0.01);
    }

    @Test
    public void noTrafficEndsAtZero() {
        rate.update(5000, 1000);
        rate.update(6000, 2000);
        assertEquals(0, rate.update(6000, 5000), 0);
        assertEquals(0, rate.update(6000, 6000), 0);
    }
}
