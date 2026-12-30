package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

// Robolectric only for org.json, which the plain unit tests don't have
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33}, application = android.app.Application.class)
public class CaptureTimingTest {
    private final CaptureTiming timing = new CaptureTiming();
    private int captured = 5_000;
    private long arrived = 900_000;

    /** One second at 60 fps in which one frame is captured late, and another is delayed on the way. */
    private void second(int pcDelay, int wayDelay) {
        for (int i = 0; i < 60; i++) {
            captured += i == 20 ? 16 + pcDelay : 16;
            // The clocks have nothing to do with each other
            timing.onFrame(0, captured, arrived + captured + (i == 40 ? wayDelay : 0));
        }
        timing.endWindow(true);
    }

    @Test
    public void lateOnThePc() {
        for (int i = 0; i < 20; i++) second(16, i == 0 ? 1 : 0);
        CaptureTiming.Summary s = timing.summary();
        assertEquals(20, s.late);
        assertEquals(20, s.lateFromPc);
    }

    @Test
    public void delayedAfterwards() {
        for (int i = 0; i < 20; i++) second(0, 14);
        CaptureTiming.Summary s = timing.summary();
        assertEquals(20, s.late);
        assertEquals(0, s.lateFromPc);
        assertEquals(0, s.pcMs);
    }

    @Test
    public void howMuchEachSideVaries() {
        for (int i = 0; i < 1200; i++) {
            captured += i % 2 == 0 ? 14 : 18;
            timing.onFrame(0, captured, arrived + captured + (i % 2 == 0 ? 0 : 6));
            if (i % 60 == 59) timing.endWindow(true);
        }
        CaptureTiming.Summary s = timing.summary();
        assertEquals(4, s.pcMs);
        assertEquals(6, s.wayMs);
    }

    @Test
    public void aGameAtHalfTheFpsIsNotLate() {
        for (int i = 0; i < 1200; i++) {
            captured += 33;
            timing.onFrame(0, captured, arrived + captured + i % 2);
            if (i % 30 == 29) timing.endWindow(true);
        }
        assertEquals(0, timing.summary().late);
    }

    @Test
    public void pausesAlreadyOnThePcAreToldApart() {
        FrameFlow flow = new FrameFlow(20_000, 60);
        int pc = 7_000;
        long here = 500_000;
        for (int sec = 0; sec < 26; sec++) {
            for (int i = 0; i < 60; i++) {
                int extraPc = 0, extraWay = 0, lost = 0;
                if (i == 10 && sec >= 6 && sec < 9) extraPc = 200;          // nothing new on the PC: 3
                if (i == 10 && sec == 11) extraWay = 200;        // held on the way: 1
                if (i == 10 && sec == 13) { extraPc = 200; lost = 4; } // lost frames: not the PC's
                pc += 16 + extraPc;
                here += 16 + extraPc + extraWay + i % 2 * 2 - (i + 1) % 2 * 2;
                flow.onFrame(lost, here, pc, 4);
                flow.onData(40_000);
            }
            flow.onWindow(1f, 60);
        }
        FrameFlow.Summary s = flow.summary();
        assertEquals(5, s.pauses);
        assertEquals(1, s.pausesWithLoss);
        assertEquals(3, s.pausesFromPc);
        assertTrue(s.text().contains("1 with lost frames, 3 already on the PC)"));
    }

    @Test
    public void aSlowEncoderIsThePcToo() {
        FrameFlow flow = new FrameFlow(20_000, 60);
        int pc = 7_000;
        long here = 500_000;
        for (int sec = 0; sec < 26; sec++) {
            for (int i = 0; i < 60; i++) {
                // Captured on time and sent 300 ms late; the ones behind it wait less and less
                boolean slow = sec == 11 && i == 10;
                pc += 16;
                here += slow ? 316 : 16 + i % 2 * 2 - (i + 1) % 2 * 2;
                flow.onFrame(0, here, pc, slow ? 304 : 4);
                flow.onData(40_000);
            }
            flow.onWindow(1f, 60);
        }
        FrameFlow.Summary s = flow.summary();
        assertEquals(1, s.pauses);
        assertEquals(1, s.pausesFromPc);
        assertTrue(s.pauseTimes(), s.pauseTimes().endsWith(" 316 ms (PC: 16 captured, 316 sent)"));
    }

    @Test
    public void pausesOfHostsWithoutTimesAreUnknown() {
        FrameFlow flow = new FrameFlow(20_000, 60);
        long here = 500_000;
        for (int sec = 0; sec < 26; sec++) {
            for (int i = 0; i < 60; i++) {
                here += i == 10 && sec >= 6 ? 216 : 16;
                flow.onFrame(0, here, (int) here, 0);
                flow.onData(40_000);
            }
            flow.onWindow(1f, 60);
        }
        FrameFlow.Summary s = flow.summary();
        assertEquals(20, s.pauses);
        assertEquals(-1, s.pausesFromPc);
    }

    @Test
    public void hostsWithoutTimesSayNothing() {
        // The library fills in the time of arrival
        for (int i = 0; i < 20; i++) second(16, 0);
        assertEquals(0, timing.summary().frames);
        assertEquals("", timing.summary().text());
    }

    @Test
    public void lostFramesPausesAndStillPicturesDoNotCount() {
        for (int i = 0; i < 20; i++) second(0, 1);
        int frames = timing.summary().frames;
        captured += 48;
        timing.onFrame(2, captured, arrived + captured);
        captured += 400;
        timing.onFrame(0, captured, arrived + captured);
        timing.endWindow(true);
        assertEquals(frames, timing.summary().frames);
        for (int i = 0; i < 60; i++) {
            captured += 16;
            timing.onFrame(0, captured, arrived + captured);
        }
        timing.endWindow(false);
        assertEquals(frames, timing.summary().frames);
    }

    @Test
    public void theClockOfThePcCanStartOver() {
        captured = Integer.MAX_VALUE - 3_000; // goes negative as a signed int
        for (int i = 0; i < 20; i++) second(0, 14);
        assertEquals(20, timing.summary().late);
        // 2^32 ticks of 90 kHz are 47,721,858 ms: back to 0
        captured = 0;
        for (int i = 0; i < 20; i++) second(0, 14);
        assertEquals(40, timing.summary().late);
    }

    @Test
    public void survivesBeingSaved() throws Exception {
        for (int i = 0; i < 20; i++) second(16, 14);
        CaptureTiming.Summary s = timing.summary();
        String text = CaptureTiming.Summary.fromJson(s.toJson()).text();
        assertEquals(s.text(), text);
        assertTrue(text, text.contains("40 late frames (20 already late when captured, 20 delayed afterwards)"));
    }
}
