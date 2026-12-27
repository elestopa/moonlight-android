package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class StreamMeterTest {
    private static final long MS = 1_000_000L;
    private static final long START = 1_000_000 * MS;

    private final FrameFlow flow = new FrameFlow(20000, 100);
    private final StreamMeter meter = new StreamMeter(flow);
    private long nowNs = START;

    /** 100 fps: each frame is released 5 ms after arriving and shown 20 ms after that. */
    private StreamMeter.LogWindow second(int frames, int shown, boolean realTimes) {
        StreamMeter.LogWindow log = null;
        for (int i = 0; i < 100; i++) {
            if (i < frames) {
                long pts = nowNs / 1000, released = nowNs + 5 * MS;
                meter.onReceived(nowNs);
                if (i < shown) {
                    meter.onRelease(pts, released, released);
                    meter.onShown(pts, realTimes ? released + 20 * MS : released, null);
                } else {
                    meter.onDropped();
                }
            }
            nowNs += 10 * MS;
        }
        return meter.onWindow(nowNs);
    }

    @Test
    public void nothingIsKnownBeforeTheVideo() {
        assertEquals(-1f, meter.displayedFps(), 0);
        assertEquals(-1f, meter.arrivalToDisplayMs(), 0);
        assertEquals(-1f, meter.sessionReceivedFps(), 0);
        assertEquals(-1f, meter.sessionDisplayedFps(), 0);
        assertEquals(-1f, meter.sessionArrivalToDisplayMs(), 0);
        assertEquals(-1f, meter.sessionPeakReceivedFps(), 0);
        assertEquals(-1, meter.sessionRttMs());
        assertEquals(-1, meter.sessionMaxRttMs());
        assertEquals(-1f, meter.sessionRttVarMs(), 0);
        assertFalse(meter.isSessionTimeToScreen());
        assertEquals("", meter.deliveryText());
    }

    @Test
    public void addsUpTheWholeStream() {
        for (int i = 0; i < 40; i++) {
            second(100, 100, true);
        }
        assertEquals(100f, meter.displayedFps(), 1f);
        assertEquals(25f, meter.arrivalToDisplayMs(), 0.1f);
        assertEquals(100f, meter.sessionReceivedFps(), 0.1f);
        assertEquals(100f, meter.sessionDisplayedFps(), 0.1f);
        assertEquals(100f, meter.sessionPeakReceivedFps(), 0);
        assertEquals(100f, meter.sessionPeakDisplayedFps(), 0);
        assertEquals(25f, meter.sessionArrivalToDisplayMs(), 0.1f);
        assertTrue(meter.isSessionTimeToScreen());
    }

    @Test
    public void aRepeatedTimeOnlyCountsUntilTheFrameIsHandedOver() {
        for (int i = 0; i < 3; i++) {
            second(100, 100, false);
        }
        assertTrue(meter.isScreenTimeUnknown());
        assertFalse(meter.isSessionTimeToScreen());
        assertEquals(5f, meter.sessionArrivalToDisplayMs(), 0.1f);
    }

    @Test
    public void logsEveryFiveSecondsWithoutTheFirstWindow() {
        meter.onVsyncFallback();
        for (int i = 0; i < 5; i++) {
            assertNull(second(100, 100, true));
        }
        meter.onVsyncFallback();
        meter.onVsyncFallback();
        StreamMeter.LogWindow w = second(100, 60, true);
        assertNotNull(w);
        assertEquals(5f, w.secs, 0.01f);
        assertEquals(500, w.received);
        assertEquals(460, w.released);
        assertEquals(460, w.shown);
        assertEquals(40, w.dropped);
        assertEquals(2, w.vsyncFallbacks);
        assertEquals(25f, w.arrivalToScreenMs, 0.1f);
        assertEquals(20f, w.releaseToScreenMs, 0.1f);
        assertTrue(meter.deliveryText(), meter.deliveryText().startsWith("92.0 fps of 100.0 received, 40 dropped"));
        assertNull("starts again", second(100, 100, true));
    }

    @Test
    public void stillScenesDontLowerThePeak() {
        for (int i = 0; i < 31; i++) {
            second(100, 100, true);
        }
        for (int i = 0; i < 60; i++) {
            second(5, 5, true);
        }
        assertEquals(100f, meter.sessionPeakReceivedFps(), 0);
        assertTrue(meter.sessionReceivedFps() < 50);
    }

    @Test
    public void withoutNewsFromTheSystemTheShownFpsAreUnknown() {
        for (int i = 0; i < 31; i++) {
            second(100, 100, true);
        }
        for (int i = 0; i < 60; i++) {
            for (int j = 0; j < 100; j++) {
                flow.onFrame(0, nowNs / MS);
                meter.onReceived(nowNs);
                nowNs += 10 * MS;
            }
            meter.onWindow(nowNs);
        }
        assertEquals(-1f, meter.sessionDisplayedFps(), 0);
        assertEquals(-1f, meter.sessionPeakDisplayedFps(), 0);
        assertEquals(100f, meter.sessionReceivedFps(), 0.1f);
    }

    @Test
    public void roundTrip() {
        for (int i = 0; i < 19; i++) {
            meter.onRtt(4, 1);
        }
        meter.onRtt(104, 90);
        assertEquals(9, meter.sessionRttMs());
        assertEquals(104, meter.sessionMaxRttMs());
        assertEquals(1f, meter.sessionRttVarMs(), 0);
    }
}
