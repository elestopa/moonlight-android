package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HzWatchTest {
    @Test
    public void asksOnceAndTellsHowItEnded() {
        HzWatch w = new HzWatch(120);
        assertFalse(w.onSample(120));
        assertFalse(w.onSample(118));
        assertEquals("", w.text());

        assertTrue(w.onSample(60));
        assertEquals("it was at 60 Hz and was asked for more: not measured again", w.text());
        assertFalse(w.onSample(119.9f));
        assertFalse(w.onSample(60));
        assertEquals("it was at 60 Hz and was asked for more: 120 Hz in the next measure", w.text());
    }

    @Test
    public void aScreenThatStillFitsTheStreamIsFine() {
        HzWatch w = new HzWatch(60);
        assertFalse(w.onSample(120));
        assertFalse(w.onSample(59.9f));
        assertFalse(w.onSample(-1));
        assertEquals("", w.text());
    }
}
