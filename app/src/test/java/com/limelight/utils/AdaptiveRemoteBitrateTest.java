package com.limelight.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class AdaptiveRemoteBitrateTest {
    private static final long TEN_MIN = 600000;
    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        AdaptiveRemoteBitrate.reset(context);
    }

    private static AdaptiveRemoteBitrate.Meter poor(long ms, long bytes) {
        AdaptiveRemoteBitrate.Meter meter = new AdaptiveRemoteBitrate.Meter();
        meter.setPoor(true, 0, 0);
        meter.setPoor(false, ms, bytes);
        return meter;
    }

    @Test
    public void firstSessionDependsOnTheDownlink() {
        assertEquals(30000, AdaptiveRemoteBitrate.firstCap(0, false));
        assertEquals(30000, AdaptiveRemoteBitrate.firstCap(900000, false));
        assertEquals(12000, AdaptiveRemoteBitrate.firstCap(20000, false));
        assertEquals(10000, AdaptiveRemoteBitrate.firstCap(900000, true));
    }

    @Test
    public void cleanSessionsReachTheNormalBitrateWithNoOtherLimit() {
        AdaptiveRemoteBitrate.Meter clean = new AdaptiveRemoteBitrate.Meter();
        AdaptiveRemoteBitrate.recordSession(context, "pc:a", 30000, TEN_MIN, clean, false);
        assertEquals(60000, AdaptiveRemoteBitrate.getCap(context, "pc:a", 150000, false));
        AdaptiveRemoteBitrate.recordSession(context, "pc:a", 60000, TEN_MIN, clean, false);
        AdaptiveRemoteBitrate.recordSession(context, "pc:a", 120000, TEN_MIN, clean, false);
        assertEquals(150000, AdaptiveRemoteBitrate.getCap(context, "pc:a", 150000, false));
        assertEquals(20000, AdaptiveRemoteBitrate.getCap(context, "pc:a", 20000, false));
    }

    @Test
    public void badSessionDropsToWhatGotThroughOnlyOnThatNetwork() {
        // 10 s poor with 25 MB received = 20 Mbps
        AdaptiveRemoteBitrate.recordSession(context, "pc:hotel", 47000, 30000, poor(10000, 25000000), false);
        assertEquals(13000, AdaptiveRemoteBitrate.getCap(context, "pc:hotel", 47000, false));
        assertEquals(13000, AdaptiveRemoteBitrate.getLastRecommended(context));
        assertTrue(AdaptiveRemoteBitrate.getCap(context, "pc:fibra", 47000, false) > 13000);
        // Then it goes up in small steps
        AdaptiveRemoteBitrate.recordSession(context, "pc:hotel", 13000, TEN_MIN,
                new AdaptiveRemoteBitrate.Meter(), false);
        assertEquals(16250, AdaptiveRemoteBitrate.getCap(context, "pc:hotel", 47000, false));
    }

    @Test
    public void oneLongPoorSpellIsBadButABriefOneIsNot() {
        assertTrue(AdaptiveRemoteBitrate.isBad(6 * TEN_MIN, 1, 3 * TEN_MIN));
        assertFalse(AdaptiveRemoteBitrate.isBad(6 * TEN_MIN, 1, 5000));
        assertFalse(AdaptiveRemoteBitrate.isBad(5000, 1, 4000));
    }

    @Test
    public void shortCleanSessionsTeachNothing() {
        AdaptiveRemoteBitrate.recordSession(context, "pc:a", 30000, 30000,
                new AdaptiveRemoteBitrate.Meter(), false);
        assertEquals(0, AdaptiveRemoteBitrate.getLastRecommended(context));
    }

    @Test
    public void meteredNeverGoesAbove20() {
        assertEquals(20000, AdaptiveRemoteBitrate.nextCap(20000, 20000, TEN_MIN, false, 0, 0, false, true));
    }
}
