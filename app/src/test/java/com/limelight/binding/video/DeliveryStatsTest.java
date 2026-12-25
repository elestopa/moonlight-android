package com.limelight.binding.video;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DeliveryStatsTest {
    @Test
    public void nothingMeasured() {
        assertEquals("", new DeliveryStats().text());
    }

    @Test
    public void keepsTheWorstStretch() {
        DeliveryStats s = new DeliveryStats();
        s.onWindow(5f, 600, 600, 0);
        s.onWindow(5f, 600, 565, 35);
        s.onWindow(5f, 600, 600, 0);
        assertEquals("117.7 fps of 120.0 received, 35 dropped by the app; worst 5 s: 113.0 of 120.0", s.text());
    }

    @Test
    public void fewFramesFromThePcAreNotLostHere() {
        DeliveryStats s = new DeliveryStats();
        s.onWindow(5f, 600, 595, 5);
        s.onWindow(5f, 300, 300, 0);
        assertEquals("89.5 fps of 90.0 received, 5 dropped by the app; worst 5 s: 119.0 of 120.0", s.text());
    }

    @Test
    public void ignoresStillPictures() {
        DeliveryStats s = new DeliveryStats();
        s.onWindow(5f, 20, 0, 20);
        assertEquals("", s.text());
    }
}
