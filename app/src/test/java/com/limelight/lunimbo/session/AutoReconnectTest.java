package com.limelight.lunimbo.session;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Intent;
import android.os.SystemClock;

import com.limelight.nvstream.jni.MoonBridge;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowActivity;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.TimeUnit;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class AutoReconnectTest {
    private static final int TIMEOUT = -408;
    private static final int NO_TEST = MoonBridge.ML_TEST_RESULT_INCONCLUSIVE;

    private static Activity streamScreen(Long firstDropAt) {
        Intent intent = new Intent().putExtra("Host", "pc");
        if (firstDropAt != null) {
            intent.putExtra(AutoReconnect.EXTRA_FIRST_DROP_AT, firstDropAt.longValue());
        }
        return Robolectric.buildActivity(Activity.class, intent).get();
    }

    private static Intent waitForNewScreen(Activity old, long timeoutMs) throws InterruptedException {
        for (long waited = 0; waited < timeoutMs; waited += 50) {
            ShadowLooper.idleMainLooper();
            // Shadows.shadowOf() doesn't compile with this SDK: it needs FingerprintManager
            ShadowActivity shadow = Shadow.extract(old);
            Intent next = shadow.getNextStartedActivity();
            if (next != null) {
                return next;
            }
            Thread.sleep(50);
        }
        return null;
    }

    @Test
    public void aNormalConnectionIsNotAReconnection() {
        AutoReconnect r = new AutoReconnect(streamScreen(null));
        assertFalse(r.isReconnection());
        assertFalse(r.isInsideWindow());
        assertFalse(r.gaveUp(TIMEOUT));
        assertFalse(r.shouldRetryAfterFailedAttempt(TIMEOUT, false));
        assertFalse(r.shouldRetryAfterDrop(TIMEOUT, NO_TEST, 3_000, false));
        assertTrue(r.shouldRetryAfterDrop(TIMEOUT, NO_TEST, 30_000, false));
    }

    @Test
    public void retriesForAMinuteAndThenGivesUp() {
        AutoReconnect r = new AutoReconnect(streamScreen(SystemClock.elapsedRealtime()));
        assertTrue(r.isReconnection());
        assertTrue(r.shouldRetryAfterFailedAttempt(TIMEOUT, false));
        ShadowLooper.idleMainLooper(ReconnectPolicy.WINDOW_MS, TimeUnit.MILLISECONDS);
        assertFalse(r.isInsideWindow());
        assertFalse(r.shouldRetryAfterFailedAttempt(TIMEOUT, false));
        assertTrue(r.gaveUp(TIMEOUT));
        // The host said no: its own message is shown instead
        assertFalse(r.gaveUp(403));
    }

    @Test
    public void neverOnAnExternalDisplayOrAfterLeaving() {
        Activity screen = streamScreen(SystemClock.elapsedRealtime());
        AutoReconnect r = new AutoReconnect(screen);
        assertFalse(r.shouldRetryAfterFailedAttempt(TIMEOUT, true));
        assertFalse(r.shouldRetryAfterDrop(TIMEOUT, NO_TEST, 30_000, true));
        screen.finish();
        assertFalse(r.shouldRetryAfterFailedAttempt(TIMEOUT, false));
        assertFalse(r.shouldRetryAfterDrop(TIMEOUT, NO_TEST, 30_000, false));
    }

    @Test
    public void opensANewScreenThatRemembersTheFirstDrop() throws InterruptedException {
        long firstDrop = SystemClock.elapsedRealtime();
        Activity screen = streamScreen(firstDrop);
        new AutoReconnect(screen).start();

        Intent next = waitForNewScreen(screen, 10_000);
        assertNotNull(next);
        assertEquals("pc", next.getStringExtra("Host"));
        assertEquals(firstDrop, next.getLongExtra("AutoReconnectAt", -1));
        assertTrue(screen.isFinishing());
    }

    @Test
    public void backCancelsIt() throws InterruptedException {
        Activity screen = streamScreen(null);
        new AutoReconnect(screen).start();
        screen.finish();
        assertNull(waitForNewScreen(screen, 2_000));
    }
}
