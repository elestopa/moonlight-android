package com.limelight.lunimbo.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.limelight.R;
import com.limelight.lunimbo.stats.SessionDiagnosis.Cause;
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

import java.util.Map;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class GoodSettingsTest {
    private Activity activity;
    private SharedPreferences prefs;

    @Before
    public void setUp() {
        com.limelight.binding.video.MediaCodecHelper.initialize(org.robolectric.RuntimeEnvironment.getApplication(), "Mali-G57");
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        use("1920x1080", "60", 20000, "latency");
    }

    /** bitrate 0: automatic, not stored. */
    private void use(String resolution, String fps, int bitrate, String pacing) {
        SharedPreferences.Editor ed = prefs.edit()
                .putString(PreferenceConfiguration.RESOLUTION_PREF_STRING, resolution)
                .putString(PreferenceConfiguration.FPS_PREF_STRING, fps)
                .putString(PreferenceConfiguration.FRAME_PACING_PREF_STRING, pacing);
        if (bitrate > 0) {
            ed.putInt(PreferenceConfiguration.BITRATE_PREF_STRING, bitrate);
        } else {
            ed.remove(PreferenceConfiguration.BITRATE_PREF_STRING);
        }
        ed.commit();
    }

    /** A stream that went well with the settings of now. */
    private SessionStats.Session played(long when) {
        SessionStats.Session s = new SessionStats.Session();
        s.when = when;
        s.network = "wifi";
        s.resolution = prefs.getString(PreferenceConfiguration.RESOLUTION_PREF_STRING, "");
        s.fps = Integer.parseInt(prefs.getString(PreferenceConfiguration.FPS_PREF_STRING, ""));
        s.pacing = prefs.getString(PreferenceConfiguration.FRAME_PACING_PREF_STRING, "");
        s.bitrateKbps = prefs.getInt(PreferenceConfiguration.BITRATE_PREF_STRING,
                PreferenceConfiguration.getDefaultBitrate(activity));
        s.latencyMs = 30;
        s.decodeMs = 8;
        s.toScreen = 1;
        s.rttVarMs = 0;
        s.displayHz = s.fps;
        s.durationSec = s.flow.totalSec = s.flow.movingSec = 200;
        s.flow.sentFps = s.flow.sentHighFps = s.flow.receivedFps = s.flow.receivedLowFps = s.flow.shownFps = s.fps;
        assertEquals(Cause.GOOD, SessionDiagnosis.of(s));
        return s;
    }

    private SessionStats.Session lossy(long when) {
        SessionStats.Session s = played(when);
        s.lostPercent = 9;
        assertEquals(Cause.NETWORK, SessionDiagnosis.of(s));
        return s;
    }

    @Test
    public void bringsBackWhatChanged() {
        use("1920x1080", "60", 0, "latency");
        GoodSettings.remember(activity, played(1));
        use("2560x1440", "120", 80000, "balanced");
        SessionStats.Session bad = lossy(2);
        Map<String, Object> changes = GoodSettings.changes(activity, bad, Cause.NETWORK);
        assertNotNull(changes);
        String text = GoodSettings.describe(activity, bad, changes);
        assertTrue(text, text.contains("80 Mbps") && text.contains("120") && text.contains("60"));

        GoodSettings.show(activity, bad, changes);
        assertEquals("120", prefs.getString(PreferenceConfiguration.FPS_PREF_STRING, ""));
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertEquals("1920x1080", prefs.getString(PreferenceConfiguration.RESOLUTION_PREF_STRING, ""));
        assertEquals("60", prefs.getString(PreferenceConfiguration.FPS_PREF_STRING, ""));
        assertEquals("latency", prefs.getString(PreferenceConfiguration.FRAME_PACING_PREF_STRING, ""));
        // Automatic again
        assertFalse(prefs.contains(PreferenceConfiguration.BITRATE_PREF_STRING));
    }

    @Test
    public void onlyWhenGoingBackCouldHelp() {
        GoodSettings.remember(activity, played(1));
        // Nothing changed
        assertNull(GoodSettings.changes(activity, lossy(2), Cause.NETWORK));
        // The network doesn't lose more for another pacing, nor for a lower bitrate
        use("1920x1080", "60", 15000, "balanced");
        assertNull(GoodSettings.changes(activity, lossy(2), Cause.NETWORK));
        assertNotNull(GoodSettings.changes(activity, lossy(2), Cause.OVERLOADED));
        assertNull(GoodSettings.changes(activity, lossy(2), Cause.PC));
        // Another network says nothing about this one
        SessionStats.Session away = lossy(2);
        away.network = "mobile";
        assertNull(GoodSettings.changes(activity, away, Cause.OVERLOADED));
        // Changed again since that stream
        SessionStats.Session bad = lossy(2);
        use("1280x720", "60", 15000, "balanced");
        assertNull(GoodSettings.changes(activity, bad, Cause.OVERLOADED));
    }

    @Test
    public void worksWithTheSettingsOfAProfile() {
        com.limelight.profiles.ProfilesManager pm = com.limelight.profiles.ProfilesManager.getInstance();
        java.util.UUID id = java.util.UUID.randomUUID();
        // Numbers of a profile read from its file are Double
        Map<String, Object> options = new java.util.LinkedHashMap<>();
        options.put(PreferenceConfiguration.BITRATE_PREF_STRING, 20000.0);
        pm.load(activity);
        pm.add(new com.limelight.profiles.SettingsProfile(id, "x", 1, 1, options));
        pm.setActive(id);
        try {
            GoodSettings.remember(activity, played(1));
            assertTrue(prefs.contains(GoodSettings.PREF));
            assertNull(GoodSettings.changes(activity, lossy(2), Cause.OVERLOADED));
            options.put(PreferenceConfiguration.BITRATE_PREF_STRING, 60000.0);
            SessionStats.Session bad = lossy(2);
            bad.bitrateKbps = 60000;
            Map<String, Object> changes = GoodSettings.changes(activity, bad, Cause.NETWORK);
            assertEquals(java.util.Collections.singletonMap(PreferenceConfiguration.BITRATE_PREF_STRING, 20000), changes);
            com.limelight.preferences.CodecTestActivity.apply(activity, changes);
            assertEquals(20000, pm.getOverlayingSharedPreferences(activity)
                    .getInt(PreferenceConfiguration.BITRATE_PREF_STRING, 0));
        } finally {
            pm.delete(id);
        }
    }

    @Test
    public void offeredAlsoIfThatCauseWasToldRecently() {
        GoodSettings.remember(activity, played(1));
        use("1920x1080", "60", 50000, "latency");
        SessionStats.Session bad = lossy(3);
        prefs.edit().putLong(SessionStats.SNOOZE_PREF_PREFIX + "cause:NETWORK", 2).commit();
        assertTrue(SessionDiagnosisDialog.maybeShowFault(activity, bad));
        ShadowAlertDialog shadow = Shadow.extract(ShadowAlertDialog.getLatestAlertDialog());
        assertEquals(activity.getString(R.string.good_settings_title), shadow.getTitle().toString());
        // Once a day at most
        assertFalse(SessionDiagnosisDialog.maybeShowFault(activity, lossy(4)));
    }

    private SessionStats.Session stuttering(long when, float rough) {
        SessionStats.Session s = played(when);
        s.syncMode = com.limelight.lunimbo.video.SyncTrials.Mode.LATENCY;
        s.trials = com.limelight.lunimbo.video.SyncTrials.Result.parse("LATENCY 40 1 " + rough);
        return s;
    }

    @Test
    public void saysWhenNothingFailedButItWentWorse() {
        GoodSettings.remember(activity, stuttering(1, 5));
        String good = prefs.getString(GoodSettings.PREF, "");
        // Nothing changed: it was the game
        assertNull(GoodSettings.worse(activity, stuttering(2, 60)));
        use("2560x1440", "60", 20000, "latency");
        assertNull(GoodSettings.worse(activity, stuttering(2, 15)));
        // Not the fault of the settings
        SessionStats.Session network = stuttering(2, 60);
        network.lostPercent = 9;
        assertNull(GoodSettings.worse(activity, network));
        SessionStats.Session pc = stuttering(2, 60);
        pc.flow.sentFps = pc.flow.receivedFps = pc.flow.shownFps = 40;
        assertNull(GoodSettings.worse(activity, pc));

        SessionStats.Session bad = stuttering(2, 60);
        GoodSettings.remember(activity, bad);
        assertEquals(good, prefs.getString(GoodSettings.PREF, ""));
        assertTrue(GoodSettings.maybeShowWorse(activity, bad));
        ShadowAlertDialog shadow = Shadow.extract(ShadowAlertDialog.getLatestAlertDialog());
        assertTrue(shadow.getMessage().toString().contains("60%"));
        assertFalse(GoodSettings.maybeShowWorse(activity, bad));
        // Kept anyway: the new ones are the reference now
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertNull(GoodSettings.worse(activity, stuttering(3, 60)));
    }

    @Test
    public void framesNeverSeenCountToo() {
        GoodSettings.remember(activity, played(1));
        use("1920x1080", "60", 20000, "balanced");
        SessionStats.Session bad = played(2);
        bad.flow.shownFps = 55;
        assertNotNull(GoodSettings.worse(activity, bad));
    }

    @Test
    public void keepsOnlyWhatWentWellWithTheseSettings() {
        GoodSettings.remember(activity, lossy(1));
        assertFalse(prefs.contains(GoodSettings.PREF));
        SessionStats.Session ownSettings = played(1);
        ownSettings.bitrateKbps = 5000;
        GoodSettings.remember(activity, ownSettings);
        assertFalse(prefs.contains(GoodSettings.PREF));
        GoodSettings.remember(activity, played(1));
        assertTrue(prefs.contains(GoodSettings.PREF));
        SessionStats.clear(activity);
        assertFalse(prefs.contains(GoodSettings.PREF));
    }

    @Test
    public void askedForByHandItKeepsTheExplanation() throws Exception {
        GoodSettings.remember(activity, played(1));
        use("1920x1080", "60", 50000, "latency");
        prefs.edit().putString("lunimbo_last_session", lossy(2).toJson().toString()).commit();
        SessionDiagnosisDialog.showLast(activity);
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        ShadowAlertDialog shadow = Shadow.extract(dialog);
        assertEquals(activity.getString(R.string.diagnosis_network_title), shadow.getTitle().toString());
        assertEquals(activity.getString(R.string.good_settings_button),
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).getText().toString());
        assertTrue(shadow.getMessage().toString().contains("20 Mbps"));
    }
}
