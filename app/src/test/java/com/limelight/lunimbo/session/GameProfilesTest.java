package com.limelight.lunimbo.session;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.limelight.preferences.PreferenceConfiguration;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class GameProfilesTest {
    private static PreferenceConfiguration base() {
        PreferenceConfiguration c = new PreferenceConfiguration();
        c.width = 1920;
        c.height = 1080;
        c.fps = 60;
        c.bitrate = 20000;
        c.videoFormat = PreferenceConfiguration.FormatOption.AUTO;
        c.framePacing = PreferenceConfiguration.FRAME_PACING_BALANCED;
        return c;
    }

    @Test
    public void onlyStoredValuesChange() throws Exception {
        PreferenceConfiguration c = base();
        GameProfiles.applyTo(c, new JSONObject().put(GameProfiles.K_FPS, 120).toString());
        assertEquals(120f, c.fps, 0f);
        assertEquals(1920, c.width);
        assertEquals(1080, c.height);
        assertEquals(20000, c.bitrate);
        assertEquals(PreferenceConfiguration.FormatOption.AUTO, c.videoFormat);
        assertEquals(PreferenceConfiguration.FRAME_PACING_BALANCED, c.framePacing);
    }

    @Test
    public void everyValueApplies() throws Exception {
        PreferenceConfiguration c = base();
        GameProfiles.applyTo(c, new JSONObject()
                .put(GameProfiles.K_RES, "2560x1440")
                .put(GameProfiles.K_FPS, 90)
                .put(GameProfiles.K_BITRATE, 50000)
                .put(GameProfiles.K_CODEC, "forceh265")
                .put(GameProfiles.K_PACING, "warp").toString());
        assertEquals(2560, c.width);
        assertEquals(1440, c.height);
        assertEquals(90f, c.fps, 0f);
        assertEquals(50000, c.bitrate);
        assertEquals(PreferenceConfiguration.FormatOption.FORCE_HEVC, c.videoFormat);
        assertEquals(PreferenceConfiguration.FRAME_PACING_MIN_LATENCY, c.framePacing);
        assertEquals(2, c.framePacingWarpFactor);
    }

    @Test
    public void brokenDataIsIgnored() {
        PreferenceConfiguration c = base();
        GameProfiles.applyTo(c, "not json");
        GameProfiles.applyTo(c, (String) null);
        assertEquals(1920, c.width);
        assertEquals(60f, c.fps, 0f);
    }

    @Test
    public void storedPerPcAndGame() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        GameProfiles.save(context, "pc-a", 7, new JSONObject().put(GameProfiles.K_FPS, 120));
        assertTrue(GameProfiles.has(context, "pc-a", 7));
        assertFalse(GameProfiles.has(context, "pc-a", 8));
        assertFalse(GameProfiles.has(context, "pc-b", 7));
        GameProfiles.save(context, "pc-a", 7, new JSONObject());
        assertNull(GameProfiles.get(context, "pc-a", 7));
    }

    @Test
    public void meteredBitrateNeverRaisesTheOneOfTheGame() throws Exception {
        String game = new JSONObject().put(GameProfiles.K_BITRATE, 10000).toString();
        assertEquals(10000, GameProfiles.meteredBitrate(10000, 20000, game));
        assertEquals(5000, GameProfiles.meteredBitrate(10000, 5000, game));
        assertEquals(20000, GameProfiles.meteredBitrate(10000, 20000, null));
        assertEquals(2500, GameProfiles.meteredBitrate(10000, 0, game));
        assertEquals(500, GameProfiles.meteredBitrate(1000, 0, null));
    }
}
