package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.os.SystemClock;
import android.view.MotionEvent;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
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
}
