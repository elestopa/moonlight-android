package com.limelight.lunimbo.session;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TclOverlayFreezeTest {
    @Test
    public void oldAndroid14FirmwareIsAffected() {
        assertTrue(TclOverlayFreeze.affects("V8-T653T01-LF1V643", 34));
        assertTrue(TclOverlayFreeze.affects("V8-0012T01-LF1V654", 34));
        assertTrue(TclOverlayFreeze.affects("V8-0012T02-LF1V333", 34));
        assertTrue(TclOverlayFreeze.affects("V8-T653T01", 34));
    }

    @Test
    public void fixedFirmwareIsNot() {
        assertFalse(TclOverlayFreeze.affects("V8-T653T01-LF1V655", 34));
        assertFalse(TclOverlayFreeze.affects("V8-T653T01-LF1V667", 34));
        assertFalse(TclOverlayFreeze.affects("V8-0012T02-LF1V339", 34));
    }

    @Test
    public void olderAndroidAndOtherDevicesAreNot() {
        assertFalse(TclOverlayFreeze.affects("V8-T653T01-LF1V560", 31));
        assertFalse(TclOverlayFreeze.affects("V8-0016T01-LF1V048.000461", 34));
        assertFalse(TclOverlayFreeze.affects("", 34));
        assertFalse(TclOverlayFreeze.affects(null, 34));
    }
}
