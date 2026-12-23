package com.limelight.binding.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FrameFlowTest {
    // 48 Mbps at 120 fps: 50,000 bytes per frame, moving from 10,000
    private final FrameFlow flow = new FrameFlow(48000, 120);
    private long now = 1000;

    private void second(int frames, int bytes, int lostPerFrame) {
        for (int i = 0; i < frames; i++) {
            now += 1000 / frames;
            flow.onFrame(lostPerFrame, now);
            flow.onData(bytes);
        }
        flow.onWindow(1f, frames);
    }

    @Test
    public void stillPictureDoesNotCount() {
        for (int i = 0; i < 100; i++) second(60, 800, 0);
        FrameFlow.Summary s = flow.summary();
        assertEquals(0, s.movingSec);
        assertEquals(-1, s.sentFps);
        assertEquals(0, s.pauses);
        for (int i = 0; i < 100; i++) second(118, 30000, 0);
        assertEquals(118, flow.summary().sentFps);
        assertEquals(100, flow.summary().movingSec);
    }

    @Test
    public void lastSecondsAreKeptApart() {
        for (int i = 0; i < 12; i++) second(118, 30000, 0);
        assertEquals(118, flow.summary().recentSentFps);
        for (int i = 0; i < 40; i++) second(55, 30000, 0);
        assertEquals(55, flow.summary().recentSentFps);
        assertEquals(118, flow.summary().sentHighFps);
    }

    @Test
    public void lostFramesCountAsSent() {
        for (int i = 0; i < 40; i++) second(60, 30000, 1);
        FrameFlow.Summary s = flow.summary();
        assertEquals(120, s.sentFps);
        assertEquals(60, s.receivedLowFps);
    }

    @Test
    public void worstSecondsAndPauses() {
        for (int i = 0; i < 80; i++) second(100, 30000, 0);
        for (int i = 0; i < 19; i++) second(50, 30000, 0);
        second(20, 30000, 0);
        now += 330;
        flow.onFrame(3, now);
        now += FrameFlow.PAUSE_MAX_MS + 1; // left the app
        flow.onFrame(0, now);
        FrameFlow.Summary s = flow.summary();
        assertEquals(100, s.sentFps);
        assertEquals(50, s.receivedLowFps);
        assertEquals(20, s.receivedMinFps);
        assertEquals(50, s.shownLowFps);
        assertEquals(1, s.pauses);
        assertEquals(1, s.pausesWithLoss);
        assertEquals(330, s.longestPauseMs);
        assertTrue(s.text(), s.text().contains("PC sent 100 fps (median; 100 in the best 10%, 50 in the last 30 s), received 50 in the worst 10% and 20 in the worst second"));
    }

    @Test
    public void nothingToSayWithoutData() {
        assertEquals("", new FrameFlow.Summary().text());
        assertEquals("", FrameFlow.Summary.fromJson(null).text());
    }
}
