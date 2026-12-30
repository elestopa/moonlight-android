package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

// Robolectric only for org.json, which the plain unit tests don't have
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33}, application = android.app.Application.class)
public class FrameFlowTest {
    // 48 Mbps at 120 fps: 50,000 bytes per frame, moving from 10,000
    private final FrameFlow flow = new FrameFlow(48000, 120);
    private long now = 1000;

    private void second(int frames, int bytes, int lostPerFrame) {
        second(frames, bytes, lostPerFrame, frames);
    }

    private void second(int frames, int bytes, int lostPerFrame, int shown) {
        for (int i = 0; i < frames; i++) {
            now += 1000 / frames;
            flow.onFrame(lostPerFrame, now);
            flow.onData(bytes);
        }
        flow.onWindow(1f, shown);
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
    public void aStillDesktopWithBigFramesIsNotASlowPc() {
        // Realtek TCL, 51 Mbps at 60 fps: 106,250 bytes per frame
        FrameFlow tcl = new FrameFlow(51000, 60);
        for (int i = 0; i < 161; i++) seconds(tcl, 11, 30000);
        assertEquals(-1, tcl.summary().sentFps);
        // A game that really falls to 10 fps fills its frames
        for (int i = 0; i < 20; i++) seconds(tcl, 10, 90000);
        assertEquals(10, tcl.summary().sentFps);
    }

    @Test
    public void aSimpleAnimationAtFullRateIsMovement() {
        FrameFlow tcl = new FrameFlow(51000, 60);
        for (int i = 0; i < 20; i++) seconds(tcl, 60, 3000);
        assertEquals(20, tcl.summary().movingSec);
        assertEquals(60, tcl.summary().sentFps);
        // At half the rate it may be a still picture
        for (int i = 0; i < 20; i++) seconds(tcl, 30, 3000);
        assertEquals(20, tcl.summary().movingSec);
    }

    private void seconds(FrameFlow f, int frames, int bytes) {
        for (int i = 0; i < frames; i++) {
            now += 1000 / frames;
            f.onFrame(0, now);
            f.onData(bytes);
        }
        f.onWindow(1f, frames);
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
    public void theClosingStretchGrowsWithTheSession() {
        // Four minutes: the last 30 seconds are enough
        for (int i = 0; i < 200; i++) second(58, 30000, 0);
        for (int i = 0; i < 40; i++) second(94, 30000, 0);
        assertEquals(58, flow.summary().sentFps);
        assertEquals(94, flow.summary().endingFps());
        // Half an hour at 58: a fast menu of 40 seconds while leaving isn't the game...
        for (int i = 0; i < 1600; i++) second(58, 30000, 0);
        for (int i = 0; i < 40; i++) second(118, 30000, 0);
        assertEquals(118, flow.summary().recentSentFps);
        assertEquals(58, flow.summary().endingFps());
        // ...three more minutes of it are
        for (int i = 0; i < 180; i++) second(118, 30000, 0);
        assertEquals(118, flow.summary().endingFps());
        assertEquals(58, flow.summary().sentFps);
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
    public void theStopsOfConnectingDoNotCount() {
        flow.onFrame(0, now);
        now += 2500;
        flow.onFrame(0, now);
        now += 8;
        flow.onFrame(0, now);
        now += 2400;
        flow.onFrame(0, now);
        assertEquals(0, flow.summary().pauses);
        for (int i = 0; i < 20; i++) second(118, 30000, 0);
        assertEquals(0, flow.summary().pauses);
        now += 500;
        flow.onFrame(0, now);
        assertEquals(1, flow.summary().pauses);
    }

    @Test
    public void keepsTheTimeOfTheLongestPauses() throws Exception {
        for (int i = 0; i < 6; i++) second(118, 30000, 0);
        for (int i = 0; i < 12; i++) {
            now += 8;
            flow.onFrame(0, now);
            now += 100 + i * 10;
            flow.onFrame(i == 11 ? 2 : 0, now);
        }
        FrameFlow.Summary s = flow.summary();
        assertEquals(12, s.pauses);
        assertEquals(FrameFlow.PAUSES_KEPT, s.longestPauses.size());
        assertEquals(140, s.longestPauses.get(0).ms);
        // The history doesn't keep them; the report of the last stream does
        assertEquals("", FrameFlow.Summary.fromJson(s.toJson()).pauseTimes());
        String times = FrameFlow.Summary.fromJson(s.toJsonWithTimes()).pauseTimes();
        assertTrue(times, times.matches("\\d\\d:\\d\\d:\\d\\d 140 ms, .*, \\d\\d:\\d\\d:\\d\\d 210 ms \\(lost frames\\)"));
    }

    @Test
    public void aStillPictureHasNoPauses() {
        // TCL with Apollo: a still desktop at 11 fps, with gaps of 93 ms and some of 101
        for (int i = 0; i < 100; i++) {
            now += i % 5 == 4 ? 101 : 93;
            flow.onFrame(0, now);
        }
        assertEquals(0, flow.summary().pauses);
        // The PC stops for real, and then a second time right behind it
        now += 400;
        flow.onFrame(0, now);
        for (int i = 0; i < 5; i++) {
            now += 16;
            flow.onFrame(0, now);
        }
        now += 314;
        flow.onFrame(0, now);
        now += 112;
        flow.onFrame(0, now);
        assertEquals(3, flow.summary().pauses);
    }

    @Test
    public void shownFramesToldInBatches() {
        // Poco X6 Pro: 62 fps arrive, "79 shown" one second and "45" the next
        for (int i = 0; i < 20; i++) second(62, 30000, 0, i % 2 == 0 ? 45 : 79);
        FrameFlow.Summary s = flow.summary();
        assertEquals(62, s.shownFps);
        assertEquals(62, s.shownLowFps);
    }

    @Test
    public void framesReallyDroppedStillShow() {
        for (int i = 0; i < 20; i++) second(118, 30000, 0, i % 2 == 0 ? 50 : 70);
        assertEquals(60, flow.summary().shownFps);
        FrameFlow silent = new FrameFlow(48000, 120); // the system doesn't report it
        for (int i = 0; i < 20; i++) {
            silent.onFrame(0, 0);
            silent.onData(30000);
            silent.onWindow(1f, 0);
        }
        assertEquals(0, silent.summary().shownFps);
    }

    @Test
    public void aSystemThatOnlyTellsAtTimesIsNotADeviceThatDropsFrames() {
        // TCL without the stats on screen: it tells while a menu is drawn over the video, and then nothing
        for (int i = 0; i < 30; i++) second(118, 30000, 0);
        for (int i = 0; i < 80; i++) second(118, 30000, 0, 0);
        assertTrue(flow.shownUnknown());
        assertEquals(0, flow.summary().shownFps);
        assertEquals(0, flow.summary().shownLowFps);
        assertEquals(118, flow.summary().receivedFps);
    }

    @Test
    public void aSilentSecondNowAndThenDoesNotHideTheRest() {
        for (int i = 0; i < 60; i++) second(100, 30000, 0, i % 3 == 0 ? 0 : 150);
        assertFalse(flow.shownUnknown());
        assertEquals(100, flow.summary().shownFps);
    }

    @Test
    public void nothingToSayWithoutData() {
        assertEquals("", new FrameFlow.Summary().text());
        assertEquals("", FrameFlow.Summary.fromJson(null).text());
    }
}
