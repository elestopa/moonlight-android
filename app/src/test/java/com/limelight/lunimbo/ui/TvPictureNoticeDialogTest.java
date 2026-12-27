package com.limelight.lunimbo.ui;

import android.app.Activity;
import android.app.AlertDialog;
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
public class TvPictureNoticeDialogTest {
    /** It is shown only once, so closing it unread loses it for good. */
    @Test
    public void aStrayTouchDoesNotCloseItButBackDoes() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        TvPictureNotice.show(activity);
        AlertDialog dialog = ShadowAlertDialog.getLatestAlertDialog();
        long now = SystemClock.uptimeMillis();
        MotionEvent event = MotionEvent.obtain(now, now, MotionEvent.ACTION_OUTSIDE, -500, -500, 0);
        dialog.onTouchEvent(event);
        event.recycle();
        assertTrue(dialog.isShowing());
        dialog.onBackPressed();
        assertFalse(dialog.isShowing());
    }
}
