package com.limelight.lunimbo.setup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.pm.PackageManager;

import androidx.preference.PreferenceManager;

import com.limelight.R;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.preferences.PreferenceConfiguration;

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

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class NewPcHelpTest {
    private static final int ALL = 0x07FFFFFF, ONLY_LOOK = 0x03000000;
    private Activity activity;
    private int started;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        PreferenceManager.getDefaultSharedPreferences(activity).edit().clear().commit();
        ShadowPackageManager packages = Shadow.extract(activity.getPackageManager());
        packages.setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, true);
        ShadowAlertDialog.reset();
    }

    private static ComputerDetails pc(int permission) {
        ComputerDetails pc = new ComputerDetails();
        pc.uuid = "pc";
        pc.permission = permission;
        return pc;
    }

    private static CharSequence title() {
        ShadowAlertDialog shadow = Shadow.extract(ShadowAlertDialog.getLatestAlertDialog());
        return shadow.getTitle();
    }

    @Test
    public void onlyApolloWithoutAPermissionCounts() {
        assertTrue(NewPcHelp.lacksPermission(ONLY_LOOK));
        // It can open games but not control them
        assertTrue(NewPcHelp.lacksPermission(0x07000000));
        assertFalse(NewPcHelp.lacksPermission(ALL));
        // Sunshine, and Apollo when it doesn't know who asks
        assertFalse(NewPcHelp.lacksPermission(-1));
        assertFalse(NewPcHelp.lacksPermission(0));
    }

    @Test
    public void theMissingPermissionIsToldOnceAndAgainOnlyIfItChanges() {
        assertTrue(NewPcHelp.maybeShowOnGameList(activity, pc(ONLY_LOOK), true));
        assertEquals(activity.getString(R.string.apollo_permission_title), title());
        assertFalse(NewPcHelp.maybeShowOnGameList(activity, pc(ONLY_LOOK), false));
        assertTrue(NewPcHelp.maybeShowOnGameList(activity, pc(0x07000000), false));
    }

    @Test
    public void theGameListIsExplainedOnlyAfterPairingAndOnce() {
        assertFalse(NewPcHelp.maybeShowOnGameList(activity, pc(ALL), false));
        assertTrue(NewPcHelp.maybeShowOnGameList(activity, pc(ALL), true));
        assertEquals(activity.getString(R.string.game_list_intro_title), title());
        assertFalse(NewPcHelp.maybeShowOnGameList(activity, pc(ALL), true));
    }

    @Test
    public void withNothingToPlayWithItOffersTheOnScreenGamepadOnce() {
        NewPcHelp.askControlsThen(activity, () -> started++);
        assertEquals(0, started);
        assertEquals(activity.getString(R.string.controls_ask_title), title());
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals(1, started);
        assertTrue(PreferenceConfiguration.readPreferences(activity).onscreenController);

        NewPcHelp.askControlsThen(activity, () -> started++);
        assertEquals(2, started);
        assertEquals(1, ShadowAlertDialog.getShownDialogs().size());
    }

    @Test
    public void whoeverHasPlayedBeforeIsNotAsked() {
        PreferenceManager.getDefaultSharedPreferences(activity).edit().putInt("diana_first_try", -1).commit();
        NewPcHelp.askControlsThen(activity, () -> started++);
        assertEquals(1, started);
        assertNull(ShadowAlertDialog.getLatestAlertDialog());
    }

    @Test
    public void thePinStandsOnItsOwnLine() {
        assertTrue(NewPcHelp.pinMessage(activity, "0427").toString().contains("\n\n0427\n\n"));
    }
}
