package com.limelight.lunimbo.session;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StreamModeGuardTest {
    @Test
    public void keepsOnlyWhenTheModeChanged() {
        StreamModeGuard.Mode m1080 = new StreamModeGuard.Mode(1920, 1080, 60);
        assertFalse(StreamModeGuard.shouldKeep(null, m1080));
        assertFalse(StreamModeGuard.shouldKeep(new StreamModeGuard.Mode(1920, 1080, 60), m1080));
        assertTrue(StreamModeGuard.shouldKeep(new StreamModeGuard.Mode(1920, 1080, 120), m1080));
        assertTrue(StreamModeGuard.shouldKeep(new StreamModeGuard.Mode(2560, 1440, 60), m1080));
    }
}
