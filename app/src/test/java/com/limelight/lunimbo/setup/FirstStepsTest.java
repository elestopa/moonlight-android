package com.limelight.lunimbo.setup;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

import com.limelight.R;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPackageManager;

import static org.junit.Assert.*;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class FirstStepsTest {
    private Activity activity;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        PreferenceManager.getDefaultSharedPreferences(activity).edit().clear().commit();
        ShadowAlertDialog.reset();
    }

    private void installed(long first, long lastUpdate) {
        ShadowPackageManager packages = Shadow.extract(activity.getPackageManager());
        PackageInfo info = packages.getInternalMutablePackageInfo(activity.getPackageName());
        info.firstInstallTime = first;
        info.lastUpdateTime = lastUpdate;
    }

    // Not Shadows.shadowOf(): its overloads need Android classes the compile SDK no longer has
    private static ShadowAlertDialog shadow(AlertDialog dialog) {
        return Shadow.extract(dialog);
    }

    private static CharSequence title() {
        return shadow(ShadowAlertDialog.getLatestAlertDialog()).getTitle();
    }

    @Test
    public void aNewInstallGetsTheGuideOnceAndNothingElse() {
        installed(1000, 1000);
        assertTrue(DeviceSetup.maybeShowFirstRun(activity));
        assertEquals(activity.getString(R.string.first_steps_welcome), title());
        assertEquals(1, ShadowAlertDialog.getShownDialogs().size());

        assertFalse(DeviceSetup.maybeShowFirstRun(activity));
        assertEquals(1, ShadowAlertDialog.getShownDialogs().size());
    }

    @Test
    public void anUpdateDoesNotGetTheGuide() {
        installed(1000, 2000);
        // From a version that already showed the summary: nothing at all
        PreferenceManager.getDefaultSharedPreferences(activity).edit()
                .putBoolean("device_setup_summary_shown_v1", true).commit();
        assertFalse(DeviceSetup.maybeShowFirstRun(activity));
        assertNull(ShadowAlertDialog.getLatestAlertDialog());

        // From one without it: the summary, as before
        PreferenceManager.getDefaultSharedPreferences(activity).edit().clear().commit();
        assertTrue(DeviceSetup.maybeShowFirstRun(activity));
        assertNotEquals(activity.getString(R.string.first_steps_welcome), title());
    }

    @Test
    public void namesTheDeviceOnlyIfPeopleWouldKnowIt() {
        assertEquals("POCO X6 Pro", FirstSteps.commonName("POCO X6 Pro", "2311DRK48G"));
        assertEquals("Pixel 8", FirstSteps.commonName(null, "Pixel 8"));
        assertEquals("Pixel 8", FirstSteps.commonName("shiba", "Pixel 8"));
        assertNull(FirstSteps.commonName("Xiaomi 2311DRK48G", "2311DRK48G"));
        assertNull(FirstSteps.commonName("AFTKA", "AFTKA"));
        assertNull(FirstSteps.commonName(null, null));
    }

    @Test
    public void comingFromDianaIsNotNew() {
        installed(1000, 1000);
        assertTrue(FirstSteps.isNewInstall(activity));
        activity.getSharedPreferences("diana_package_migration", Context.MODE_PRIVATE).edit()
                .putString("state", "shown").commit();
        assertFalse(FirstSteps.isNewInstall(activity));
    }

    @Test
    public void saysTheVideoSettingsInUseAndBackFromMoreHelpReturns() {
        PreferenceManager.getDefaultSharedPreferences(activity).edit()
                .putString("list_resolution", "2560x1440").putString("list_fps", "90")
                .putString("video_format", "forceav1").commit();
        FirstSteps.show(activity);
        AlertDialog guide = ShadowAlertDialog.getLatestAlertDialog();
        ScrollView scroll = (ScrollView) shadow(guide).getView();
        String text = ((TextView) scroll.getChildAt(0)).getText().toString();
        assertTrue(text, text.contains(": 1440p, 90 fps, AV1."));
        assertFalse(text, text.contains("%"));

        guide.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        ShadowLooper.idleMainLooper();
        AlertDialog more = ShadowAlertDialog.getLatestAlertDialog();
        assertNotSame(guide, more);
        more.onBackPressed();
        ShadowLooper.idleMainLooper();
        assertEquals(activity.getString(R.string.first_steps_title), title());
        assertTrue(ShadowAlertDialog.getLatestAlertDialog().isShowing());
    }
}
