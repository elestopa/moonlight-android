package com.limelight.lunimbo.session;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.concurrent.TimeUnit;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class IdleDisconnectTest {
    private static final KeyEvent DOWN = new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BUTTON_A);
    private static final KeyEvent UP = new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BUTTON_A);

    private int timeouts;
    private IdleDisconnect idle;

    @Before
    public void startWithFiveMinutes() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        idle = new IdleDisconnect(activity, new IdleDisconnect.Host() {
            @Override
            public long getLastStreamInputAtMs() {
                return 0;
            }

            @Override
            public boolean isInPip() {
                return false;
            }

            @Override
            public void onIdleTimeout() {
                timeouts++;
            }
        }, 5);
        idle.start();
    }

    private static void pass(long seconds) {
        ShadowLooper.idleMainLooper(seconds, TimeUnit.SECONDS);
    }

    private static MotionEvent motion(int action, int source) {
        MotionEvent event = MotionEvent.obtain(0, SystemClock.uptimeMillis(), action, 0, 0, 0);
        event.setSource(source);
        return event;
    }

    @Test
    public void disconnectsOnceWhenNobodyPlays() {
        pass(295);
        assertEquals(0, timeouts);
        pass(60);
        assertEquals(1, timeouts);
    }

    @Test
    public void theKeyThatCancelsTheCountdownDoesNotReachTheGame() {
        assertFalse(idle.onKey(DOWN));
        pass(270);
        assertTrue(idle.onKey(DOWN));
        // Only that press: its release and the next one are normal
        assertFalse(idle.onKey(UP));
        assertFalse(idle.onKey(DOWN));
        pass(270);
        assertEquals(0, timeouts);
    }

    @Test
    public void aDriftingStickOrAHoveringMouseDoesNotCount() {
        pass(200);
        idle.onGenericMotion(motion(MotionEvent.ACTION_MOVE, InputDevice.SOURCE_JOYSTICK));
        idle.onGenericMotion(motion(MotionEvent.ACTION_HOVER_MOVE, InputDevice.SOURCE_MOUSE));
        pass(110);
        assertEquals(1, timeouts);
    }

    @Test
    public void theMouseWheelCounts() {
        pass(200);
        idle.onGenericMotion(motion(MotionEvent.ACTION_SCROLL, InputDevice.SOURCE_MOUSE));
        pass(110);
        assertEquals(0, timeouts);
    }
}
