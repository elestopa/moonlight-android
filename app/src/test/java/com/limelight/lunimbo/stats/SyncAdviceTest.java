package com.limelight.lunimbo.stats;

import static org.junit.Assert.*;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import androidx.preference.PreferenceManager;

import com.limelight.R;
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
        com.limelight.binding.video.MediaCodecHelper.initialize(org.robolectric.RuntimeEnvironment.getApplication(), "Mali-G57");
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
    public void whatAShortGameComparedIsKeptForTheNextOne() {
        SessionStats.Session s = played();
        prefs.edit().putBoolean("lunimbo_prepare_waiting", true).commit();
        PrepareDialog.keepPartial(activity, s, "4;A");
        assertEquals("4;A", PrepareDialog.partial(activity, "2560x1440", 60, s.decoder));
        assertNull(PrepareDialog.partial(activity, "1920x1080", 60, s.decoder));
        assertNull(PrepareDialog.partial(activity, "2560x1440", 60, "other"));
        // One with losses adds nothing and takes nothing away
        s.lostPercent = 20;
        PrepareDialog.keepPartial(activity, s, "9;B");
        assertEquals("4;A", PrepareDialog.partial(activity, "2560x1440", 60, s.decoder));
        prefs.edit().putBoolean("lunimbo_prepare_waiting", false).commit();
        assertNull(PrepareDialog.partial(activity, "2560x1440", 60, s.decoder));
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

    /** 60 fps on a 120 Hz phone: it can't be compared, so it isn't left waiting for more games. */
    @Test
    public void notAskedToPlayWhenItCannotBeCompared() throws Exception {
        activity.getSharedPreferences("codec_test", 0).edit().putString("last", "- done").commit();
        SessionStats.Session s = played();
        s.trials = null;
        s.syncMode = null;
        s.displayHz = 120;
        prefs.edit().putString("lunimbo_last_session", s.toJson().toString()).commit();
        PrepareDialog.show(activity, null, null);
        String text = ((ShadowAlertDialog) Shadow.extract(ShadowAlertDialog.getLatestAlertDialog())).getMessage().toString();
        assertTrue(text, text.endsWith(activity.getString(R.string.prepare_game_other_rate, 60, 120)));
        assertFalse(prefs.getBoolean("lunimbo_prepare_waiting", true));
        // The same with the screen at 60: another game is needed
        s.displayHz = 59.94f;
        prefs.edit().putString("lunimbo_last_session", s.toJson().toString()).commit();
        PrepareDialog.show(activity, null, null);
        text = ((ShadowAlertDialog) Shadow.extract(ShadowAlertDialog.getLatestAlertDialog())).getMessage().toString();
        assertTrue(text, text.endsWith(activity.getString(R.string.prepare_game_pending)));
        assertTrue(prefs.getBoolean("lunimbo_prepare_waiting", false));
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
        assertTrue(text, text.startsWith(activity.getString(R.string.prepare_best)));
        RadioGroup options = options(dialog);
        assertEquals(2, options.getChildCount());
        String first = ((RadioButton) options.getChildAt(0)).getText().toString();
        assertTrue(first, first.contains("45 ms"));
        assertEquals(0, options.getCheckedRadioButtonId());
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(SyncAdvice.inUse(activity, Mode.ONE_PER_REFRESH, true));
        assertFalse(PrepareDialog.maybeFinish(activity, s)); // Only once

        // The way back is one more option
        PrepareDialog.show(activity, null, null);
        dialog = ShadowAlertDialog.getLatestAlertDialog();
        options = options(dialog);
        assertEquals(3, options.getChildCount());
        options.check(2);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        ShadowLooper.idleMainLooper();
        assertTrue(SyncAdvice.inUse(activity, Mode.INTERMEDIATE, true));
    }

    /** A Poco X6 Pro at 120 fps, with "one frame per refresh" already on. */
    @Test
    public void withNothingToChooseItOnlySaysSo() throws Exception {
        activity.getSharedPreferences("codec_test", 0).edit().putString("last", "- done").commit();
        CodecTestActivity.apply(activity, SyncAdvice.values(Mode.ONE_PER_REFRESH));
        SessionStats.Session s = played();
        s.decoder = "c2.mtk.av1.decoder";
        s.syncMode = Mode.ONE_PER_REFRESH;
        s.trials = SyncTrials.Result.parse("LATENCY 39 14.2 100;ONE_PER_REFRESH 42 0.2 0;INTERMEDIATE 43 0.2 0;ALWAYS 43 0.1 0");
        PrepareDialog.show(activity, null, null);
        prefs.edit().putString("lunimbo_last_session", s.toJson().toString()).commit();
        assertTrue(PrepareDialog.maybeFinish(activity, s));
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        String text = ((ShadowAlertDialog) Shadow.extract(dialog)).getMessage().toString();
        assertEquals(activity.getString(R.string.prepare_all_set, SyncAdvice.numbers(activity, s, Mode.ONE_PER_REFRESH)), text);
        assertNull(options(dialog));
        assertTrue(SyncAdvice.numbers(activity, s, Mode.LATENCY).contains("14"));
    }

    private static RadioGroup options(AlertDialog dialog) {
        return dialog.getWindow().getDecorView().findViewWithTag("prepare_options");
    }

    @Test
    public void onlyTheOptionsThatChangeSomething() {
        SessionStats.Session s = played();
        assertEquals(java.util.Arrays.asList(Mode.ONE_PER_REFRESH, Mode.PATIENT),
                new java.util.ArrayList<>(SyncAdvice.options(activity, s).keySet())); // "Always" is no smoother here
        s.trials = SyncTrials.Result.parse("ONE_PER_REFRESH 45 2.8 9;PATIENT 50 1.5 3;ALWAYS 56 0.2 0");
        assertEquals(java.util.Arrays.asList(Mode.ONE_PER_REFRESH, Mode.PATIENT, Mode.ALWAYS),
                new java.util.ArrayList<>(SyncAdvice.options(activity, s).keySet()));
        CodecTestActivity.apply(activity, SyncAdvice.values(Mode.LATENCY));
        s.trials = SyncTrials.Result.parse("LATENCY 20 0 0;INTERMEDIATE 24 0 0;ALWAYS 30 0 0");
        assertEquals(java.util.Collections.singleton(Mode.LATENCY), SyncAdvice.options(activity, s).keySet());
    }

    @Test
    public void aBadStreamDecidesNothing() throws Exception {
        activity.getSharedPreferences("codec_test", 0).edit().putString("last", "- done").commit();
        PrepareDialog.show(activity, null, null);
        SessionStats.Session s = played();
        s.hangs = 4;
        prefs.edit().putString("lunimbo_last_session", s.toJson().toString()).commit();
        assertFalse(PrepareDialog.maybeFinish(activity, s));
    }

    @Test
    public void whatIsInUseStaysUnlessAnotherIsClearlyBetter() {
        SessionStats.Session s = played();
        s.trials = SyncTrials.Result.parse("LATENCY 40 0.5 0;INTERMEDIATE 41.5 0.4 0;ALWAYS 55 0.2 0");
        assertEquals(Mode.INTERMEDIATE, SyncAdvice.recommended(activity, s));
        s.trials = TCL;
        assertEquals(Mode.ONE_PER_REFRESH, SyncAdvice.recommended(activity, s));
    }

    @Test
    public void canBeUndone() {
        String before = SyncAdvice.snapshot(activity);
        CodecTestActivity.apply(activity, SyncAdvice.values(Mode.ONE_PER_REFRESH));
        assertFalse(SyncAdvice.inUse(activity, Mode.INTERMEDIATE, true));
        CodecTestActivity.apply(activity, SyncAdvice.fromSnapshot(before));
        assertTrue(SyncAdvice.inUse(activity, Mode.INTERMEDIATE, true));
        assertNull(SyncAdvice.fromSnapshot(""));
    }

    @Test
    public void whatIsSharedHasNothingElse() throws Exception {
        JSONObject item = PrepareShare.build(activity, played(), Mode.ONE_PER_REFRESH, PrepareShare.BEST);
        assertEquals("one_per_refresh", item.getString("proposed"));
        assertEquals("intermediate", item.getString("used"));
        assertEquals(25, item.getInt("intermediate_rough"));
        assertEquals("none", item.getString("net_verdict"));
        // The 17 of a stream, 3 of the network, 2 for each mode and 3 more. The server knows no others
        assertEquals(17 + 3 + 10 + 3, item.length());
        assertTrue(PrepareShare.readable(item).contains("applied: best"));
    }

    @Test
    public void looksOnlyWhilePreparingAndNotForEver() {
        assertFalse(PrepareDialog.takesPart(activity));
        PrepareDialog.show(activity, null, null);
        for (int i = 0; i < 6; i++) {
            assertTrue(PrepareDialog.takesPart(activity));
        }
        assertFalse(PrepareDialog.takesPart(activity));
        assertFalse(PrepareDialog.takesPart(activity));
    }
}
