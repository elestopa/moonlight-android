package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ScreenTimeTest {
    private static final long MS = 1_000_000L;

    @Test
    public void repeatedTimeCountsUntilTheFrameWasHandedOver() {
        ScreenTime t = new ScreenTime();
        // Lowest latency: asked for "now"
        t.onRelease(1000, 9 * MS, 9 * MS);
        assertEquals(9 * MS, t.reached(1000, 9 * MS));
        assertEquals(0, t.waited(1000, 9 * MS));
        // One frame per refresh: asked for a refresh 32 ms later. Not measured either
        t.onRelease(2000, 18 * MS, 50 * MS);
        assertEquals(18 * MS, t.reached(2000, 50 * MS));
        assertTrue(t.unknown());
    }

    @Test
    public void realTimeIsKept() {
        ScreenTime t = new ScreenTime();
        for (int i = 1; i <= 200; i++) {
            long now = i * 16 * MS;
            t.onRelease(i, now, now);
            // Now and then it falls right on the requested time
            long shown = i % 50 == 0 ? now : now + 20 * MS + i;
            long reached = t.reached(i, shown);
            assertEquals(shown, reached);
            assertEquals(shown - now, t.waited(i, reached));
            assertEquals("only once per frame", 0, t.waited(i, reached));
        }
        assertFalse(t.unknown());
    }

    @Test
    public void nothingToSayAboutUnknownFrames() {
        ScreenTime t = new ScreenTime();
        assertEquals(7 * MS, t.reached(5, 7 * MS));
        assertEquals(0, t.waited(5, 7 * MS));
        assertFalse(t.unknown());
    }
}
