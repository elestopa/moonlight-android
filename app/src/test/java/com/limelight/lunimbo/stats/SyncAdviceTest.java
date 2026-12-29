package com.limelight.lunimbo.stats;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import com.limelight.lunimbo.setup.PrepareDialog;
import com.limelight.lunimbo.video.SyncTrials;
import com.limelight.lunimbo.video.SyncTrials.Mode;
import com.limelight.preferences.CodecTestActivity;
import com.limelight.preferences.PreferenceConfiguration;

import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class SyncAdviceTest {
    private static final SyncTrials.Result TCL = SyncTrials.Result.parse("LATENCY 40.3 5.0 38;" +
            "ONE_PER_REFRESH 45.0 0.9 0;INTERMEDIATE 42.1 2.1 25;PATIENT 49.8 0.5 0;ALWAYS 55.7 0.2 0");
    private Activity activity;
    private SharedPreferences prefs;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        prefs.edit().putString(PreferenceConfiguration.RESOLUTION_PREF_STRING, "2560x1440")
                .putString(PreferenceConfiguration.FPS_PREF_STRING, "60").commit();
        CodecTestActivity.apply(activity, SyncAdvice.values(Mode.INTERMEDIATE));
    }

    private static SessionStats.Session played() {
        SessionStats.Session s = new SessionStats.Session();
        s.resolution = "2560x1440";
        s.fps = 60;
        s.pacing = "balanced";
        s.decoder = "OMX.realtek.video.dec";
        s.syncMode = Mode.INTERMEDIATE;
        s.trials = TCL;
        s.decodeMs = 13;
        s.rttVarMs = 0;
        s.when = 1;
        s.durationSec = s.flow.totalSec = s.flow.movingSec = 300;
        s.flow.sentFps = s.flow.receivedFps = 60;
        return s;
    }

    @Test
    public void onlyWhatIsWorthAsking() {
        assertEquals(Mode.ONE_PER_REFRESH, SyncAdvice.better(TCL, Mode.INTERMEDIATE, true, false));
        assertNull(SyncAdvice.better(TCL, Mode.ONE_PER_REFRESH, true, false));
        assertEquals(Mode.ONE_PER_REFRESH, SyncAdvice.better(TCL, Mode.ALWAYS, true, false));
        // They chose it for being the smoothest
        assertNull(SyncAdvice.better(TCL, Mode.ALWAYS, true, true));
        assertNull(SyncAdvice.better(TCL, null, true, false));
        assertNull(SyncAdvice.better(null, Mode.LATENCY, true, false));
    }

    @Test
    public void valuesGiveTheModeBack() {
        for (Mode m : Mode.values()) {
            CodecTestActivity.apply(activity, SyncAdvice.values(m));
            for (Mode other : Mode.values()) {
                assertEquals(m + " " + other, m == other, SyncAdvice.inUse(activity, other, true));
            }
        }
    }

    @Test
    public void notIfTheSettingsChangedOrTheNetworkWasBad() {
        SessionStats.Session s = played();
        assertEquals(Mode.ONE_PER_REFRESH, SyncAdvice.offer(activity, prefs, s));
        s.lostPercent = 9;
        assertNull(SyncAdvice.offer(activity, prefs, s));
        s.lostPercent = 0;
        CodecTestActivity.apply(activity, SyncAdvice.values(Mode.ALWAYS));
        assertNull(SyncAdvice.offer(activity, prefs, s));
    }

    @Test
    public void keptWithTheSession() throws Exception {
        SessionStats.Session s = SessionStats.Session.fromJson(new JSONObject(played().toJson().toString()));
        assertEquals(TCL.text(), s.trials.text());
        assertEquals(Mode.INTERMEDIATE, s.syncMode);
        assertNull(SessionStats.Session.fromJson(new JSONObject()).trials);
    }

    @Test
    public void thePreparationEndsWithTheGame() throws Exception {
        activity.getSharedPreferences("codec_test", 0).edit().putString("last", "- done").commit();
        SessionStats.Session s = played();
        assertFalse(PrepareDialog.maybeFinish(activity, s)); // Nobody asked for it
        PrepareDialog.show(activity, null, null);
        prefs.edit().putString("lunimbo_last_session", s.toJson().toString()).commit();
        assertTrue(PrepareDialog.maybeFinish(activity, s));
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        String text = ((ShadowAlertDialog) Shadow.extract(dialog)).getMessage().toString();
        assertTrue(text, text.contains("45 ms") && text.contains("25%"));
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(SyncAdvice.inUse(activity, Mode.ONE_PER_REFRESH, true));
        assertFalse(PrepareDialog.maybeFinish(activity, s)); // Only once
    }
}
