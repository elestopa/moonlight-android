package com.limelight.lunimbo.session;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

@Config(sdk = {33})
@RunWith(RobolectricTestRunner.class)
public class PhoneScreenRateTest {
    @Test
    public void onlyOnTheScreenOfPhonesAndTablets() {
        assertTrue(PhoneScreenRate.applies(35, false, false, false, 120, 120));
        assertFalse("tv", PhoneScreenRate.applies(35, true, false, false, 120, 120));
        assertFalse("external", PhoneScreenRate.applies(35, false, true, false, 120, 120));
        assertFalse("reduce", PhoneScreenRate.applies(35, false, false, true, 60, 120));
        assertFalse("60 Hz screen", PhoneScreenRate.applies(35, false, false, false, 120, 60));
        assertFalse("Android 11", PhoneScreenRate.applies(30, false, false, false, 120, 120));
    }

    @Test
    public void asksForTheModeAndAgainIfItFalls() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        assertNull(PhoneScreenRate.start(activity, true, false, false, 120, 7, 120));
        assertEquals(0, activity.getWindow().getAttributes().preferredDisplayModeId);

        PhoneScreenRate rate = PhoneScreenRate.start(activity, false, false, false, 120, 7, 120);
        assertNotNull(rate);
        assertEquals(7, activity.getWindow().getAttributes().preferredDisplayModeId);

        rate.onScreenHz(60);
        assertEquals(0, activity.getWindow().getAttributes().preferredDisplayModeId);
        ShadowLooper.runUiThreadTasksIncludingDelayedTasks();
        assertEquals(7, activity.getWindow().getAttributes().preferredDisplayModeId);
    }
}
