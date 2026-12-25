package com.limelight.lunimbo.session;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ScreenFitTest {
    /** Poco X6 Pro: 6.67 inches. */
    private static final ScreenFit.Screen PHONE = new ScreenFit.Screen(1220, 2712, 446);
    /** Honor Pad X9a: 11.5 inches. */
    private static final ScreenFit.Screen TABLET = new ScreenFit.Screen(2508, 1504, 254);

    @Test
    public void phoneAsksForWhatTheEyeCanUse() {
        assertArrayEquals(new int[] {1872, 880}, ScreenFit.fit(2592, 1220, PHONE, false));
        assertArrayEquals(new int[] {880, 1872}, ScreenFit.fit(1220, 2592, PHONE, false));
    }

    @Test
    public void tabletKeepsItsResolution() {
        assertNull(ScreenFit.fit(1920, 1080, TABLET, false));
        assertNull(ScreenFit.fit(2508, 1504, TABLET, false));
    }

    @Test
    public void neverRaisesNorGoesBelowTheFloor() {
        assertNull(ScreenFit.fit(1280, 720, PHONE, false));
        // A tiny, very dense screen
        int[] size = ScreenFit.fit(1920, 1080, new ScreenFit.Screen(1080, 1920, 550), false);
        assertNotNull(size);
        assertTrue(size[1] >= ScreenFit.LOWEST_LINES);
    }

    @Test
    public void keepsTheShapeAndSizesDecodersTake() {
        int[][] streams = {{1920, 1080}, {2560, 1440}, {3840, 2160}, {2592, 1220}, {2712, 1220}, {2400, 1080}, {3088, 1440}};
        for (int[] s : streams) {
            int[] size = ScreenFit.fit(s[0], s[1], PHONE, false);
            assertNotNull(s[0] + "x" + s[1], size);
            assertEquals(0, size[0] % 16);
            assertEquals(0, size[1] % 8);
            assertTrue(ScreenFit.isSmallerCopy(size[0], size[1], s[0], s[1]));
        }
        assertFalse(ScreenFit.isSmallerCopy(1920, 1080, 2592, 1220));
        assertFalse(ScreenFit.isSmallerCopy(2592, 1220, 2592, 1220));
    }

    @Test
    public void leavesTheStreamAloneIfTheScreenSizeIsNotCredible() {
        assertEquals(0, ScreenFit.trustedPpi(0, 0, 480), 0);
        assertEquals(0, ScreenFit.trustedPpi(446, 300, 480), 0);
        assertEquals(0, ScreenFit.trustedPpi(160, 160, 480), 0);
        assertEquals(446, ScreenFit.trustedPpi(445, 447, 480), 0.01);
        assertNull(ScreenFit.fit(2592, 1220, new ScreenFit.Screen(1220, 2712, 0), false));
        // 27 inches: a monitor or a TV, seen from who knows where
        assertNull(ScreenFit.fit(3840, 2160, new ScreenFit.Screen(3840, 2160, 163), false));
    }

    @Test
    public void bitrateSavesDataButGivesEachPixelMore() {
        int kbps = ScreenFit.bitrate(11750, 1872, 880, 2592, 1220);
        assertEquals(8480, kbps, 20);
        assertTrue((double) kbps / (1872 * 880) > 11750.0 / (2592 * 1220));
        assertEquals(11750, ScreenFit.bitrate(11750, 2592, 1220, 2592, 1220));
        assertEquals(3.8, ScreenFit.gigabytesPerHour(kbps), 0.05);
    }
}
