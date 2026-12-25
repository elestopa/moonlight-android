package com.limelight.lunimbo.session;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.res.Resources;

import androidx.test.core.app.ApplicationProvider;

import com.limelight.nvstream.jni.MoonBridge;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class ConnectionErrorTextTest {
    private Resources res() {
        return ApplicationProvider.getApplicationContext().getResources();
    }

    @Test
    public void everyStageFromTheCoreLibraryHasPlainWords() {
        // Same list as stageNames[] in moonlight-common-c/src/Connection.c
        String[] stages = {
                "platform initialization", "name resolution", "audio stream initialization",
                "RTSP handshake", "control stream initialization", "video stream initialization",
                "input stream initialization", "control stream establishment",
                "video stream establishment", "audio stream establishment", "input stream establishment",
        };
        for (String stage : stages) {
            assertNotEquals(stage, 0, ConnectionErrorText.stageDescription(stage));
        }
    }

    @Test
    public void stageKeepsTheOriginalName() {
        assertEquals("the PC's video did not arrive (video stream establishment)",
                ConnectionErrorText.stage(res(), "video stream establishment"));
    }

    @Test
    public void unknownStageIsShownAsIs() {
        assertEquals("something new", ConnectionErrorText.stage(res(), "something new"));
    }

    @Test
    public void portsSayWhatTheyAreFor() {
        assertEquals("TCP 48010 (setting up the session)\nUDP 47998 (video)",
                ConnectionErrorText.ports(res(),
                        MoonBridge.ML_PORT_FLAG_UDP_47998 | MoonBridge.ML_PORT_FLAG_TCP_48010, "\n"));
    }

    @Test
    public void allPortsAreListed() {
        String text = ConnectionErrorText.ports(res(), MoonBridge.ML_PORT_FLAG_ALL, "|");
        assertEquals(7, text.split("\\|").length);
    }

    @Test
    public void blockedOnlyWhenTheTestFoundSomething() {
        assertFalse(ConnectionErrorText.testFoundBlockedPorts(0));
        assertFalse(ConnectionErrorText.testFoundBlockedPorts(MoonBridge.ML_TEST_RESULT_INCONCLUSIVE));
        assertTrue(ConnectionErrorText.testFoundBlockedPorts(MoonBridge.ML_PORT_FLAG_UDP_47998));
    }
}
