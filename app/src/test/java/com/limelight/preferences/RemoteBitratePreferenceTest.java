package com.limelight.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import android.app.Activity;
import android.view.ContextThemeWrapper;

import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;

import com.limelight.R;
import com.limelight.TestLogSuppressor;

import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class RemoteBitratePreferenceTest {
    @BeforeClass
    public static void suppressLogs() {
        TestLogSuppressor.install();
    }

    private static PreferenceScreen inflate() {
        Activity activity = Robolectric.buildActivity(Activity.class).get();
        ContextThemeWrapper context = new ContextThemeWrapper(activity, androidx.appcompat.R.style.Theme_AppCompat);
        return new PreferenceManager(context).inflateFromResource(context, R.xml.preferences, null);
    }

    @Test
    public void awayFromHomeBitrateIsGoneAndLocalShowsItsDefault() {
        PreferenceScreen screen = inflate();
        // The PC is the same whatever address reached it: one bitrate at home and away
        assertNull(screen.findPreference("seekbar_remote_bitrate_kbps"));

        SeekBarPreference local = screen.findPreference("seekbar_bitrate_kbps");
        local.getDialog();
        assertEquals(PreferenceConfiguration.getDefaultBitrate(screen.getContext()) / 1000f + " Mbps",
                local.valueText.getText().toString());
    }

    @Test
    public void meteredBitrateSettingIsBack() {
        assertNotNull(inflate().findPreference("seekbar_metered_bitrate_kbps"));
    }
}
