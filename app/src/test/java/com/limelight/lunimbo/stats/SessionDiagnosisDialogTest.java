package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.os.SystemClock;
import android.view.MotionEvent;

import com.limelight.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowAlertDialog;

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
}
