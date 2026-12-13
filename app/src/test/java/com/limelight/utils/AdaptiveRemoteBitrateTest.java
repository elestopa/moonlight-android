package com.limelight.utils;

import static org.junit.Assert.assertEquals;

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
    private static final String PC = "pc-1";
    private static final long TEN_MIN = 600000;
    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        AdaptiveRemoteBitrate.reset(context);
    }

    @Test
    public void startsAt20OrAt10WhenMetered() {
        assertEquals(20000, AdaptiveRemoteBitrate.getCap(context, PC, 47000, false));
        assertEquals(10000, AdaptiveRemoteBitrate.getCap(context, PC, 47000, true));
        assertEquals(8000, AdaptiveRemoteBitrate.getCap(context, PC, 8000, true));
    }

    @Test
    public void meteredSessionsDoNotChangeTheWifiValue() {
        AdaptiveRemoteBitrate.recordSession(context, PC, true, 10000, 47000, TEN_MIN, 5, true);
        assertEquals(7500, AdaptiveRemoteBitrate.getCap(context, PC, 47000, true));
        assertEquals(20000, AdaptiveRemoteBitrate.getCap(context, PC, 47000, false));
    }

    @Test
    public void meteredNeverGoesAbove20() {
        assertEquals(20000, AdaptiveRemoteBitrate.nextCap(20000, 47000, TEN_MIN, 0, true));
        assertEquals(25000, AdaptiveRemoteBitrate.nextCap(20000, 47000, TEN_MIN, 0, false));
    }
}
