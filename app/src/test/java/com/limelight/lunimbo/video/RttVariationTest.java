package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RttVariationTest {
    private static float usual(int seconds, int ms, int badSeconds, int badMs) {
        RttVariation v = new RttVariation();
        for (int i = 0; i < seconds; i++) {
            v.add(i % (seconds / Math.max(1, badSeconds)) == 1 && i / (seconds / Math.max(1, badSeconds)) < badSeconds ? badMs : ms);
        }
        return v.usualMs();
    }

    @Test
    public void aFewBadSecondsAreNotAnUnevenNetwork() {
        // Good Wi-Fi at 120 fps with 5 bad seconds in a minute: the average said 6-7 ms
        assertEquals(0, usual(60, 0, 5, 80), 0);
        assertFalse(DecoderLoad.networkUneven(usual(60, 0, 5, 80), 120));
    }

    @Test
    public void aNetworkThatAlwaysVariesStillIs() {
        // Poco X6 Pro: mobile data and someone else's Wi-Fi
        assertTrue(DecoderLoad.networkUneven(usual(60, 7, 0, 0), 120));
        assertTrue(DecoderLoad.networkUneven(usual(60, 59, 5, 0), 60));
    }

    @Test
    public void unknownWhenTooShortAndCapped() {
        assertEquals(-1, usual(9, 3, 0, 0), 0);
        assertEquals(500, usual(10, 9000, 0, 0), 0);
        assertEquals(0, usual(10, -4, 0, 0), 0);
    }
}
