package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;

import androidx.preference.PreferenceManager;

import com.limelight.R;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.preferences.PreferenceConfiguration;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.util.ReflectionHelpers;

import java.util.Collections;

import static org.junit.Assert.*;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class SessionDiagnosisDialogTest {
    private static void touchOutside(Dialog dialog) {
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, MotionEvent.ACTION_OUTSIDE, -500, -500, 0);
        dialog.onTouchEvent(event);
        event.recycle();
    }

    @Test
    public void aStrayTouchDoesNotCloseItButBackDoes() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();

        // What Android does with any other dialog, so that the check below means something
        AlertDialog plain = new AlertDialog.Builder(activity).setMessage("x").show();
        touchOutside(plain);
        assertFalse(plain.isShowing());

        SessionStats.Session s = new SessionStats.Session();
        s.when = System.currentTimeMillis();
        s.resolution = "1920x1080";
        s.fps = 120;
        s.pacing = "latency";
        s.durationSec = s.flow.totalSec = s.flow.movingSec = 200;
        s.flow.sentFps = s.flow.receivedFps = s.flow.shownFps = 60;
        s.flow.sentHighFps = 86;
        SessionDiagnosisDialog.showFirstTry(activity, s, SessionDiagnosis.of(s), null);
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        assertNotSame(plain, dialog);
        touchOutside(dialog);
        assertTrue(dialog.isShowing());
        dialog.onBackPressed();
        assertFalse(dialog.isShowing());
    }

    /** TCL that plays 1440p60 well and got stuck once, when a test jumped from 25 to 60 fps. */
    private static SessionStats.Session at1440p60(long when, float latency) {
        SessionStats.Session s = new SessionStats.Session();
        s.when = when;
        s.resolution = "2560x1440";
        s.fps = 60;
        s.codec = "HEVC";
        s.pacing = "balanced";
        s.latencyMs = latency;
        s.lostPercent = latency > 100 ? 8 : 0; // What piles up is dropped in the end
        s.rttVarMs = 0;
        s.displayHz = 60;
        s.durationSec = s.flow.totalSec = s.flow.movingSec = 200;
        s.flow.sentFps = s.flow.receivedFps = s.flow.shownFps = 60;
        return s;
    }

    private static String titleOf(Activity activity, SessionStats.Session s) {
        SessionDiagnosisDialog.showFirstTry(activity, s, SessionDiagnosis.of(s), null);
        // Not Shadows.shadowOf(): its overloads need classes that the current SDK no longer has
        ShadowAlertDialog shadow = Shadow.extract(ShadowAlertDialog.getLatestAlertDialog());
        return shadow.getTitle().toString();
    }

    @Test
    public void doesNotSayThatItCannotIfItWentWellBefore() throws Exception {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SessionStats.Session stuck = at1440p60(2, 284);
        String cannot = titleOf(activity, stuck);
        SessionStats.save(PreferenceManager.getDefaultSharedPreferences(activity),
                Collections.singletonList(at1440p60(1, 67)));
        String fellBehind = titleOf(activity, stuck);
        String size = com.limelight.lunimbo.setup.DeviceSetup.resolutionLabel(stuck.resolution);
        assertEquals(activity.getString(R.string.diagnosis_overloaded_title, size, 60), cannot);
        assertEquals(activity.getString(R.string.diagnosis_fell_behind_title, size, 60), fellBehind);
    }

    private static String messageOfAGoodStream(Activity activity, int shownFps) {
        SessionStats.Session s = new SessionStats.Session();
        s.when = System.currentTimeMillis();
        s.resolution = "2560x1440";
        s.fps = 60;
        s.pacing = "balanced";
        s.latencyMs = 48;
        s.toScreen = 1;
        s.durationSec = s.flow.totalSec = s.flow.movingSec = 200;
        s.flow.sentFps = s.flow.sentHighFps = s.flow.receivedFps = s.flow.receivedLowFps = 60;
        s.flow.shownFps = shownFps;
        s.flow.pauses = 0;
        assertEquals(SessionDiagnosis.Cause.GOOD, SessionDiagnosis.of(s));
        SessionDiagnosisDialog.showFirstTry(activity, s, SessionDiagnosis.Cause.GOOD, null);
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        return Shadow.<ShadowAlertDialog>extract(dialog).getMessage().toString();
    }

    @Test
    public void doesNotSayWhatWasShownWhenAndroidDidNotTell() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        assertEquals(activity.getString(R.string.diagnosis_good, 60, 60, 48), messageOfAGoodStream(activity, 60));
        assertEquals(activity.getString(R.string.diagnosis_good_untold, 60, 60), messageOfAGoodStream(activity, 0));
    }

    @Test
    public void offersBalancedOnlyWhereItIsTheRecommendedOne() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        PreferenceManager.getDefaultSharedPreferences(activity).edit()
                .putString(PreferenceConfiguration.FRAME_PACING_PREF_STRING, "latency").apply();
        SessionStats.Session s = at1440p60(1, 39);
        s.pacing = "latency";
        s.toScreen = 1;
        s.flow.sentHighFps = s.flow.receivedLowFps = 60;
        s.flow.shownFps = 56;
        s.flow.pauses = 0;
        assertEquals(activity.getString(R.string.diagnosis_good_title), titleOf(activity, s));

        String hardware = Build.HARDWARE;
        Object tv = ReflectionHelpers.getStaticField(DeviceClass.class, "cachedIsTv");
        try {
            ReflectionHelpers.setStaticField(Build.class, "HARDWARE", "rtd2875p");
            ReflectionHelpers.setStaticField(DeviceClass.class, "cachedIsTv", true);
            assertEquals(activity.getString(R.string.session_missed_title), titleOf(activity, s));
            AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
            assertEquals(activity.getString(R.string.session_advice_switch),
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
            // Nothing changes until it is pressed
            assertEquals("latency", PreferenceConfiguration.getSelectedFramePacingName(activity));

            // The setting was already changed
            PreferenceManager.getDefaultSharedPreferences(activity).edit()
                    .putString(PreferenceConfiguration.FRAME_PACING_PREF_STRING, "balanced").apply();
            assertEquals(activity.getString(R.string.diagnosis_good_title), titleOf(activity, s));
        } finally {
            ReflectionHelpers.setStaticField(Build.class, "HARDWARE", hardware);
            ReflectionHelpers.setStaticField(DeviceClass.class, "cachedIsTv", tv);
        }
    }

    private static String messageOf(Activity activity, SessionStats.Session s) {
        SessionDiagnosisDialog.showFirstTry(activity, s, SessionDiagnosis.of(s), null);
        return Shadow.<ShadowAlertDialog>extract(ShadowAlertDialog.getLatestAlertDialog()).getMessage().toString();
    }

    /** At home over Wi-Fi, with nothing lost and the picture stopping on the way every few seconds. */
    private static SessionStats.Session stopping() {
        SessionStats.Session s = at1440p60(System.currentTimeMillis(), 20);
        s.network = "wifi";
        s.pacing = "latency";
        s.flow.pauses = 40;
        s.flow.pausesWithLoss = 0;
        s.flow.pausesFromPc = 2;
        s.flow.longestPauseMs = 9000;
        return s;
    }

    @Test
    public void anUnevenNetworkThatAlsoStopsGetsTheWifiAdvice() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SessionStats.Session s = stopping();
        s.rttVarMs = 12;
        assertEquals(SessionDiagnosis.Cause.UNEVEN_NETWORK, SessionDiagnosis.of(s));
        String wifi = activity.getString(R.string.diagnosis_network_wifi);
        assertTrue(messageOf(activity, s).contains(wifi));
        s.flow.pauses = 0;
        assertFalse(messageOf(activity, s).contains(wifi));
    }

    @Test
    public void fewFpsFromThePcDoNotHideThePauses() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SessionStats.Session s = stopping();
        s.flow.sentFps = s.flow.receivedFps = s.flow.shownFps = 30;
        s.flow.sentHighFps = 30;
        assertEquals(SessionDiagnosis.Cause.PC, SessionDiagnosis.of(s));
        assertTrue(messageOf(activity, s).contains(activity.getString(R.string.diagnosis_pc_late_too, 40, 9f)));
        s.flow.pausesFromPc = 38;
        assertTrue(messageOf(activity, s).contains(activity.getString(R.string.diagnosis_pc_paused_too, 40, 9f)));
        s.flow.pauses = 0;
        assertFalse(messageOf(activity, s).contains(activity.getString(R.string.diagnosis_network_wifi)));
    }

    private static String positiveButton() {
        return ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).getText().toString();
    }

    @Test
    public void offersTheWifiGuideOnlyAtHomeOverWifi() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        String guide = activity.getString(R.string.diagnosis_wifi_button);
        SessionStats.Session s = stopping();
        s.flow.pausesWithLoss = 40;
        assertEquals(SessionDiagnosis.Cause.NETWORK, SessionDiagnosis.of(s));
        messageOf(activity, s);
        assertEquals(guide, positiveButton());
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        org.robolectric.shadows.ShadowLooper.idleMainLooper();
        assertEquals(activity.getString(R.string.diagnosis_wifi_title),
                Shadow.<ShadowAlertDialog>extract(ShadowAlertDialog.getLatestAlertDialog()).getTitle().toString());

        s.network = "ethernet";
        messageOf(activity, s);
        assertNotEquals(guide, positiveButton());
        s.network = "wifi";
        s.remote = true;
        messageOf(activity, s);
        assertNotEquals(guide, positiveButton());
    }

    @Test
    public void theAdviceDoesNotWaitForTheNextReport() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SessionStats.Session s = stopping();
        s.pacing = "balanced";
        assertEquals(SessionDiagnosis.Cause.LATE_NETWORK, SessionDiagnosis.of(s));
        assertTrue(DeviceReport.takeTurnAfterBadSession(activity)); // Asked a moment ago
        assertTrue(SessionDiagnosisDialog.maybeShowFault(activity, s));
        assertEquals(activity.getString(R.string.diagnosis_wifi_button), positiveButton());
        // Still once a day at most
        assertFalse(SessionDiagnosisDialog.maybeShowFault(activity, s));
    }

    @Test
    public void asksForTheReportWhenItIsItsTurn() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        SessionStats.Session s = stopping();
        s.pacing = "balanced";
        assertTrue(SessionDiagnosisDialog.maybeShowFault(activity, s));
        assertEquals(activity.getString(R.string.title_device_report), positiveButton());
    }

    @Test
    public void aDecoderThatKeepsHangingOffersH264() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        android.content.SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        SessionStats.Session s = new SessionStats.Session();
        s.when = System.currentTimeMillis();
        s.resolution = "1920x1080";
        s.fps = 60;
        s.pacing = "latency";
        s.codec = "HEVC";
        s.hangs = 4;
        SessionDiagnosisDialog.showFirstTry(activity, s, SessionDiagnosis.of(s), null);
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        assertEquals(activity.getString(R.string.diagnosis_hangs_button),
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        assertEquals("neverh265", prefs.getString(PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING, null));

        // Already with H.264 there is nothing to switch to
        s.codec = "H.264";
        SessionDiagnosisDialog.showFirstTry(activity, s, SessionDiagnosis.of(s), null);
        assertNotEquals(activity.getString(R.string.diagnosis_hangs_button),
                ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
    }
}
