package com.limelight.lunimbo.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.app.AlertDialog;

import com.limelight.R;
import com.limelight.utils.Dialog;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowAlertDialog;
import org.robolectric.shadows.ShadowLooper;

import java.net.ConnectException;
import java.net.ServerSocket;
import java.net.SocketTimeoutException;
import java.util.HashSet;
import java.util.Set;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class ConnectHelpDialogTest {
    private Activity activity;

    @Before
    public void setUp() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        ShadowAlertDialog.reset();
    }

    /** Waits for the answer, which comes from another thread. */
    private AlertDialog result(AlertDialog progress) throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            ShadowLooper.idleMainLooper();
            AlertDialog latest = ShadowAlertDialog.getLatestAlertDialog();
            if (latest != progress) {
                return latest;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("no answer");
    }

    @Test
    public void everyAnswerHasItsOwnText() {
        Set<String> titles = new HashSet<>(), texts = new HashSet<>();
        for (ConnectCheck.Verdict v : ConnectCheck.Verdict.values()) {
            assertTrue(titles.add(activity.getString(ConnectHelpDialog.title(v))));
            assertTrue(texts.add(activity.getString(ConnectHelpDialog.text(v))));
        }
    }

    @Test
    public void asksThePcAndEndsWhenClosed() throws Exception {
        boolean[] ended = {false};
        try (ServerSocket pc = new ServerSocket(0)) {
            ConnectHelpDialog.start(activity, "127.0.0.1", pc.getLocalPort(), () -> ended[0] = true);
            AlertDialog result = result(ShadowAlertDialog.getLatestAlertDialog());
            // Not Shadows.shadowOf(): its overloads need Android classes that aren't in the test classpath
            ShadowAlertDialog shadow = Shadow.extract(result);
            assertEquals(activity.getString(R.string.connect_help_answers_title), shadow.getTitle().toString());
            assertFalse(ended[0]);
            result.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
            ShadowLooper.idleMainLooper();
            assertTrue(ended[0]);
        }
    }

    @Test
    public void leavingTheScreenClosesItWithoutAnAnswer() throws Exception {
        boolean[] ended = {false};
        ConnectHelpDialog.start(activity, "127.0.0.1", 9, () -> ended[0] = true);
        AlertDialog progress = ShadowAlertDialog.getLatestAlertDialog();
        Dialog.closeDialogs();
        assertFalse(progress.isShowing());
        Thread.sleep(300);
        ShadowLooper.idleMainLooper();
        assertEquals(progress, ShadowAlertDialog.getLatestAlertDialog());
        assertFalse(ended[0]);
    }

    @Test
    public void helpInAConnectionErrorKeepsTheScreenOpen() {
        Dialog.displayConnectionDialog(activity, "t", "m", "127.0.0.1", 9, true);
        ShadowLooper.idleMainLooper();
        AlertDialog error = ShadowAlertDialog.getLatestAlertDialog();
        assertNotNull(error);
        error.getButton(AlertDialog.BUTTON_NEUTRAL).performClick();
        ShadowLooper.idleMainLooper();
        assertFalse(error.isShowing());
        assertFalse(activity.isFinishing());
        Dialog.closeDialogs();
    }

    @Test
    public void onlyARealRefusalCounts() {
        assertTrue(ConnectHelpDialog.refused(new ConnectException("isConnected failed: ECONNREFUSED (Connection refused)")));
        assertFalse(ConnectHelpDialog.refused(new ConnectException("isConnected failed: EHOSTUNREACH (No route to host)")));
        assertFalse(ConnectHelpDialog.refused(new SocketTimeoutException("refused")));
    }
}
