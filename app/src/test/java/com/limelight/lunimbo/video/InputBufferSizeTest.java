package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class InputBufferSizeTest {
    private static final int MB = 1 << 20;
    private final InputBufferSize size = new InputBufferSize();

    @Test
    public void theDecoderDecidesUntilAFrameDoesNotFit() {
        assertEquals(0, size.requested());
        assertTrue(size.grow(5 * MB, 4 * MB));
        assertEquals(8 * MB, size.requested());
    }

    @Test
    public void leavesRoomForABiggerFrame() {
        assertTrue(size.grow(10 * MB, 4 * MB));
        assertEquals(15 * MB, size.requested());
        assertTrue(size.grow(30 * MB, 15 * MB));
        assertEquals(InputBufferSize.MAX_BYTES, size.requested());
    }

    @Test
    public void aFrameBeyondTheLimitIsNotTried() {
        assertFalse(size.grow(InputBufferSize.MAX_BYTES + 1L, 4 * MB));
        assertEquals(0, size.requested());
    }

    @Test
    public void aDecoderThatIgnoresItDoesNotRestartForever() {
        for (int i = 0; i < InputBufferSize.MAX_ATTEMPTS; i++) {
            assertTrue(size.grow(5 * MB, 4 * MB));
        }
        assertFalse(size.grow(5 * MB, 4 * MB));
    }

    @Test
    public void aRejectedSizeIsNotAskedForAgain() {
        assertTrue(size.grow(5 * MB, 4 * MB));
        size.rejected();
        assertEquals(0, size.requested());
        assertFalse(size.grow(5 * MB, 4 * MB));
    }
}
