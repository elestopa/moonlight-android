package com.limelight.preferences;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.preference.PreferenceManager;

import com.limelight.TestLogSuppressor;
import com.limelight.lunimbo.stats.AnonymousStats;

import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Whoever turned it on in the testing channel can no longer see it, so it must not stay on. */
@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class OneFramePerRefreshHiddenTest {
    @BeforeClass
    public static void suppressLogs() {
        TestLogSuppressor.install();
    }

    @Test
    public void onlyWorksWhereItIsShown() {
        Context context = Robolectric.buildActivity(Activity.class).get();
        PreferenceManager.getDefaultSharedPreferences(context).edit().clear()
                .putBoolean("checkbox_one_frame_per_refresh", true).commit();
        assertFalse(PreferenceConfiguration.readPreferences(context).oneFramePerRefresh);

        AnonymousStats.unlockTesterOption(context);
        assertTrue(PreferenceConfiguration.readPreferences(context).oneFramePerRefresh);
    }
}
