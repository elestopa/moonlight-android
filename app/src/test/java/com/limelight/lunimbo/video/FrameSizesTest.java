package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FrameSizesTest {
    @Test
    public void smallFramesAreStill() {
        FrameSizes sizes = new FrameSizes();
        for (int i = 0; i < 300; i++) {
            sizes.add(i, 60_000);
        }
        sizes.add(300, 10_000);
        sizes.add(301, 50_000);
        assertTrue(sizes.isStill(300));
        assertFalse(sizes.isStill(301));
        assertEquals(10_000, sizes.get(300));
        assertFalse(sizes.isStill(12_345));
        assertEquals(0, sizes.get(1)); // Overwritten
    }

    @Test
    public void nothingIsStillUntilTheUsualSizeIsKnown() {
        FrameSizes sizes = new FrameSizes();
        sizes.add(1, 200_000);
        sizes.add(2, 1_000);
        assertFalse(sizes.isStill(2));
    }
}
