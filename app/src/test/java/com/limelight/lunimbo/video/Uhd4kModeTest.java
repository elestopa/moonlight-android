package com.limelight.lunimbo.video;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class Uhd4kModeTest {
    @Test
    public void cinema4kIsSkippedForA4kStream() {
        assertTrue(Uhd4kMode.isNeedlesslyWide(4096, 60, 3840, 2160, 60));
        assertTrue(Uhd4kMode.isNeedlesslyWide(4096, 59.94f, 3840, 2160, 60));
        assertTrue(Uhd4kMode.isNeedlesslyWide(4096, 120, 1920, 1080, 120));
    }

    @Test
    public void cinema4kIsKeptWhenTheStreamNeedsIt() {
        assertFalse(Uhd4kMode.isNeedlesslyWide(4096, 60, 4096, 2160, 60));
    }

    @Test
    public void cinema4kIsKeptWhenOnlyItReachesThatRefreshRate() {
        assertFalse(Uhd4kMode.isNeedlesslyWide(4096, 60, 3840, 2160, 30));
        assertFalse(Uhd4kMode.isNeedlesslyWide(4096, 60, 3840, 2160, 0));
    }

    @Test
    public void otherModesAreNotTouched() {
        assertFalse(Uhd4kMode.isNeedlesslyWide(3840, 60, 3840, 2160, 60));
        assertFalse(Uhd4kMode.isNeedlesslyWide(1920, 120, 1920, 1080, 60));
    }
}
