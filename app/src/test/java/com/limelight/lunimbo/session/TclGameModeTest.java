package com.limelight.lunimbo.session;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TclGameModeTest {
    private static final String OLD = "V8-0016T01-LF1V048.000461";

    @Test
    public void oldG15FirmwareCorruptsAbove1080p() {
        assertTrue(TclGameMode.corrupts(OLD, 2560, 1440));
        assertTrue(TclGameMode.corrupts(OLD, 3840, 2160));
        assertTrue(TclGameMode.corrupts("V8-0016T01-LF1V047.000900", 2560, 1440));
    }

    @Test
    public void upTo1080pKeepsGameMode() {
        assertFalse(TclGameMode.corrupts(OLD, 1920, 1080));
        assertFalse(TclGameMode.corrupts(OLD, 1280, 720));
    }

    @Test
    public void fixedFirmwareKeepsGameMode() {
        assertFalse(TclGameMode.corrupts("V8-0016T01-LF1V048.000462", 3840, 2160));
        assertFalse(TclGameMode.corrupts("V8-0016T01-LF1V049.000001", 3840, 2160));
    }

    @Test
    public void unknownVersionsAndOtherTvsKeepGameMode() {
        assertFalse(TclGameMode.corrupts(null, 3840, 2160));
        assertFalse(TclGameMode.corrupts("", 3840, 2160));
        assertFalse(TclGameMode.corrupts("V8-0016T01", 3840, 2160));
        assertFalse(TclGameMode.corrupts("V8-T653T01-LF1V643", 3840, 2160));
    }
}
