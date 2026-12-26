package com.limelight.lunimbo.stats;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import android.app.Activity;

import com.limelight.binding.video.MediaCodecDecoderRenderer;
import com.limelight.lunimbo.video.FrameFlow;
import com.limelight.lunimbo.video.StreamMeter;
import com.limelight.preferences.PreferenceConfiguration;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class EndedSessionTest {
    private final MediaCodecDecoderRenderer decoder = mock(MediaCodecDecoderRenderer.class);
    private final StreamMeter meter = mock(StreamMeter.class);
    private final EndedSession ended = new EndedSession();
    private Activity activity;
    private PreferenceConfiguration prefs;

    @Before
    public void anHourOnTheTv() {
        activity = Robolectric.buildActivity(Activity.class).setup().get();
        prefs = PreferenceConfiguration.readPreferences(activity);
        prefs.width = 1920;
        prefs.height = 1080;
        prefs.fps = 119.88f;
        prefs.enablePerfOverlay = false;
        prefs.enablePerfOverlayLite = true;

        ended.codec = "[HEVC HDR]";
        ended.framePacing = "latency";
        ended.bitrateKbps = 28000;
        ended.remote = true;
        ended.durationSec = 3600;
        ended.decoderMs = 12;
        ended.endToEndMs = 20;

        when(decoder.getMeter()).thenReturn(meter);
        when(decoder.getSessionFrameFlow()).thenReturn(new FrameFlow.Summary());
        when(decoder.getSessionLowestScreenHz()).thenReturn(59.9f);
        when(meter.sessionReceivedFps()).thenReturn(118f);
        when(decoder.getFramesLostPercent()).thenReturn(0.5f);
    }

    private SessionStats.Session stats(float measuredHz) {
        return ended.toStats(activity, decoder, prefs, measuredHz);
    }

    @Test
    public void keepsTheSettingsAndTheNumbersOfTheStream() {
        when(decoder.getActiveDecoderName()).thenReturn("c2.mtk.hevc.decoder");
        SessionStats.Session s = stats(60f);
        assertEquals("HEVC HDR", s.codec);
        assertEquals("1920x1080", s.resolution);
        assertEquals(120, s.fps);
        assertEquals("latency", s.pacing);
        assertEquals(28000, s.bitrateKbps);
        assertTrue(s.remote);
        assertTrue(s.overlay);
        assertEquals(3600, s.durationSec);
        assertEquals(12, s.decodeMs);
        assertEquals(118f, s.rxFps, 0.01f);
        assertEquals(0.5f, s.lostPercent, 0.01f);
        assertEquals(60f, s.displayHz, 0.01f);
        assertEquals(59.9f, s.displayHzLow, 0.01f);
        assertEquals("c2.mtk.hevc.decoder", s.decoder);
    }

    @Test
    public void prefersTheTimeToTheScreen() {
        assertEquals(20f, stats(60f).latencyMs, 0.01f);
        assertEquals(0, stats(60f).toScreen);

        when(meter.sessionArrivalToDisplayMs()).thenReturn(34.3f);
        when(meter.isSessionTimeToScreen()).thenReturn(true);
        assertEquals(34.3f, stats(60f).latencyMs, 0.01f);
        assertEquals(1, stats(60f).toScreen);
    }

    @Test
    public void aShortStreamUsesWhatTheSystemSays() {
        SessionStats.Session s = stats(-1);
        assertEquals(activity.getWindowManager().getDefaultDisplay().getRefreshRate(), s.displayHz, 0.01f);
        assertEquals("", s.decoder);
    }

    @Test
    public void withoutVideoThereAreNoStats() {
        assertTrue(ended.hasLatency(decoder));
        ended.endToEndMs = 0;
        assertFalse(ended.hasLatency(decoder));
        when(meter.sessionArrivalToDisplayMs()).thenReturn(9f);
        assertTrue(ended.hasLatency(decoder));
    }
}
