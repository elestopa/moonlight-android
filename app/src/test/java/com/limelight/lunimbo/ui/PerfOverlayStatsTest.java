package com.limelight.lunimbo.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import com.limelight.R;
import com.limelight.preferences.PreferenceConfiguration;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

@Config(sdk = {33}, qualifiers = "en", shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class PerfOverlayStatsTest {
    private final LinkedBlockingQueue<String> shown = new LinkedBlockingQueue<>();
    private final PerfOverlayStats.Numbers n = new PerfOverlayStats.Numbers();
    private Context context;
    private PreferenceConfiguration prefs;
    private PerfOverlayStats stats;

    @Before
    public void aGoodSecond() {
        context = RuntimeEnvironment.getApplication();
        prefs = PreferenceConfiguration.readPreferences(context);
        prefs.fps = 120;
        prefs.enablePerfOverlay = true;
        prefs.enablePerfOverlayLite = false;
        stats = new PerfOverlayStats(context, prefs, shown::add);

        n.decoder = "c2.test.hevc";
        n.width = 1920;
        n.height = 1080;
        n.totalFps = 120.2f;
        n.receivedFps = 119f;
        n.renderedFps = 118f;
        n.lostPercent = 0.5f;
        n.decodeMs = 7.25f;
        n.rttMs = 3;
        n.rttVariationMs = 1;
    }

    @Test
    public void fullTextSaysWhatIsKnown() {
        String text = stats.full(n, -1f);
        assertEquals(context.getString(R.string.perf_overlay_streamdetails, "1920x1080", 120.2f) + "\n"
                + context.getString(R.string.perf_overlay_decoder, "c2.test.hevc") + "\n"
                + context.getString(R.string.perf_overlay_incomingfps, 119f) + "\n"
                + context.getString(R.string.perf_overlay_renderingfps, 118f) + "\n"
                + context.getString(R.string.perf_overlay_netdrops, 0.5f) + "\n"
                + context.getString(R.string.perf_overlay_netlatency, 3, 1) + "\n"
                + context.getString(R.string.perf_overlay_dectime, 7.25f), text);
    }

    @Test
    public void bandwidthChangesUnit() {
        assertTrue(stats.full(n, 500 * 1024f).contains(": 500.00K/s\n"));
        assertTrue(stats.full(n, 3 * 1024 * 1024f).contains(": 3.00M/s\n"));
        assertTrue(stats.lite(n, 3_162_500f).endsWith(context.getString(R.string.perf_overlay_lite_mbps, 25.3f)));
    }

    @Test
    public void hostTimeComesInTenths() {
        n.hostMin = 21;
        n.hostMax = 60;
        n.hostTotal = 300;
        n.hostSamples = 10;
        assertTrue(stats.full(n, -1f).contains(
                context.getString(R.string.perf_overlay_hostprocessinglatency, 2.1f, 6f, 3f)));
    }

    @Test
    public void theScreenLineDependsOnWhatAndroidTells() {
        n.displayedFps = 60f;
        n.arrivalToDisplayMs = 34.3f;
        assertTrue(stats.full(n, -1f).endsWith(context.getString(R.string.perf_overlay_displayed, 60f, 34.3f)));
        n.screenHz = 60f;
        assertTrue(stats.full(n, -1f).endsWith(context.getString(R.string.perf_overlay_displayed_hz, 60f, 60f, 34.3f)));
        n.screenTimeUnknown = true;
        assertTrue(stats.full(n, -1f).endsWith(context.getString(R.string.perf_overlay_delivered, 60f, 34.3f)));
    }

    @Test
    public void lossesAreOfTheDeviceWhenItFallsBehind() {
        n.fallingBehind = true;
        String text = stats.full(n, -1f);
        assertTrue(text.contains(context.getString(R.string.perf_overlay_devicedrops, 0.5f)));
        assertFalse(text.contains(context.getString(R.string.perf_overlay_netdrops, 0.5f)));
    }

    @Test
    public void keepsTheBestSecondAtFullFps() throws InterruptedException {
        stats.post(n);
        String best = shown.poll(5, TimeUnit.SECONDS);

        PerfOverlayStats.Numbers menu = new PerfOverlayStats.Numbers();
        menu.totalFps = 30f;
        menu.decodeMs = 2f;
        stats.post(menu);
        shown.poll(5, TimeUnit.SECONDS);
        PerfOverlayStats.Numbers slower = new PerfOverlayStats.Numbers();
        slower.totalFps = 120f;
        slower.decodeMs = 9f;
        stats.post(slower);
        shown.poll(5, TimeUnit.SECONDS);

        assertEquals(best, stats.bestText());
        assertEquals(7.25f, stats.bestDecodeMs(), 0);
        stats.stop();
    }

    @Test
    public void saysNothingOnceStopped() throws InterruptedException {
        stats.stop();
        stats.post(n);
        assertEquals(null, shown.poll(300, TimeUnit.MILLISECONDS));
        assertEquals(Float.MAX_VALUE, stats.bestDecodeMs(), 0);
    }
}
