package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class OutputStallTest {
    private static final long MS = 1_000_000L;

    @Test
    public void aFrameAfterALongPauseIsNotAStall() {
        OutputStall s = new OutputStall();
        s.onStarted(MS);
        s.onInput(100 * MS);
        s.onOutput(110 * MS);
        // The PC sends nothing for a minute, and the first frame back finds no free buffer
        s.onInput(60_000 * MS);
        assertEquals(OutputStall.Action.WAIT, s.check(60_010 * MS));
        assertEquals(OutputStall.Action.RESTART, s.check(61_600 * MS));
    }

    @Test
    public void aDecoderThatKeepsOneFrameInsideIsNotStalledAfterAPauseEither() {
        OutputStall s = new OutputStall();
        s.onStarted(MS);
        s.onInput(100 * MS);
        s.onInput(116 * MS);
        s.onOutput(120 * MS);
        s.onInput(60_000 * MS);
        assertEquals(OutputStall.Action.WAIT, s.check(60_010 * MS));
    }

    @Test
    public void moreInputDoesNotHideAStall() {
        OutputStall s = new OutputStall();
        s.onStarted(MS);
        for (int t = 100; t <= 1500; t += 100) {
            s.onInput(t * MS);
        }
        assertEquals(OutputStall.Action.WAIT, s.check(1510 * MS));
        assertEquals(OutputStall.Action.RESTART, s.check(1610 * MS));
    }

    @Test
    public void aDeadDecoderIsResetAndThePersonIsToldOnce() {
        OutputStall s = new OutputStall();
        long now = MS;
        s.onStarted(now);
        OutputStall.Action[] expected = {OutputStall.Action.RESTART, OutputStall.Action.RESTART,
                OutputStall.Action.RESET, OutputStall.Action.RESET, OutputStall.Action.RESET_AND_TELL,
                OutputStall.Action.RESET, OutputStall.Action.RESET};
        for (OutputStall.Action a : expected) {
            s.onInput(now);
            now += 1600 * MS;
            assertEquals(a, s.check(now));
            s.onStarted(now);
        }
    }

    @Test
    public void oneFrameStartsTheCountAgain() {
        OutputStall s = new OutputStall();
        s.onStarted(MS);
        for (int i = 0; i < 10; i++) {
            long base = (1 + i * 5000L) * MS;
            s.onInput(base);
            assertEquals(OutputStall.Action.RESTART, s.check(base + 1600 * MS));
            s.onStarted(base + 1700 * MS);
            s.onInput(base + 1710 * MS);
            s.onOutput(base + 1720 * MS);
        }
    }

    /** 60 fps in for some seconds, one frame out of every {@code outOf} (0: none). True if it was called starved. */
    private static boolean play(OutputStall s, long fromMs, int seconds, int outOf) {
        boolean starved = false;
        for (int i = 0; i < seconds * 60; i++) {
            long now = (fromMs + i * 1000L / 60) * MS;
            starved |= s.onInput(now);
            if (outOf > 0 && i % outOf == 0) {
                s.onOutput(now + 3 * MS);
            }
        }
        return starved;
    }

    @Test
    public void aDecoderThatSwallowsVideoIsNoticed() {
        OutputStall s = new OutputStall();
        s.onStarted(1000 * MS);
        // Report RMQ6Y7: 4 fps out of 55, never without a free input buffer for long
        assertTrue(play(s, 1000, 4, 15));
        assertEquals(1, s.hangs());
        assertFalse(s.keepsHanging());
        s.onStarted(5000 * MS);
        assertTrue(play(s, 5000, 4, 15));
        assertEquals(2, s.hangs());
        assertTrue(s.keepsHanging());
    }

    @Test
    public void slowIdleOrHealthyDecodersAreNotStarved() {
        for (int outOf = 1; outOf <= 3; outOf++) {
            OutputStall s = new OutputStall();
            s.onStarted(1000 * MS);
            assertFalse(play(s, 1000, 30, outOf));
            assertEquals(0, s.hangs());
        }
        // A still desktop: too few frames to judge
        OutputStall s = new OutputStall();
        s.onStarted(MS);
        for (int i = 0; i < 100; i++) {
            assertFalse(s.onInput((1 + i * 200L) * MS));
        }
        assertEquals(0, s.hangs());
    }

    @Test
    public void oneLongHangCountsOnce() {
        OutputStall s = new OutputStall();
        s.onStarted(1000 * MS);
        play(s, 1000, 10, 0);
        assertEquals(OutputStall.Action.RESTART, s.check(13_000 * MS));
        assertEquals(1, s.hangs());
        assertFalse(s.keepsHanging());
    }

    /** The four times of report RMQ6Y7, with some frames after each restart. */
    @Test
    public void hangsAddUpEvenWithFramesInBetween() {
        OutputStall s = new OutputStall();
        long[] restarts = {8_984, 16_835, 20_987, 24_724};
        s.onStarted(MS);
        for (int i = 0; i < restarts.length; i++) {
            s.onInput((restarts[i] - 1_600) * MS);
            assertEquals(OutputStall.Action.RESTART, s.check(restarts[i] * MS));
            assertEquals(i >= 1, s.keepsHanging());
            s.onStarted((restarts[i] + 60) * MS);
            s.onInput((restarts[i] + 100) * MS);
            s.onOutput((restarts[i] + 110) * MS);
        }
        assertEquals(4, s.hangs());
    }

    @Test
    public void twoHangsFarApartAreNotAPattern() {
        OutputStall s = new OutputStall();
        s.onStarted(MS);
        s.onInput(2 * MS);
        s.check(2_000 * MS);
        s.onStarted(2_100 * MS);
        s.onInput(600_000 * MS);
        assertEquals(OutputStall.Action.RESTART, s.check(602_000 * MS));
        assertEquals(2, s.hangs());
        assertFalse(s.keepsHanging());
    }

    @Test
    public void afterDroppingTheOptionsOneMoreHangIsEnough() {
        OutputStall s = new OutputStall();
        s.onStarted(MS);
        s.onInput(2 * MS);
        s.check(2_000 * MS);
        s.onStarted(2_100 * MS);
        s.onInput(2_200 * MS);
        s.check(4_000 * MS);
        assertTrue(s.keepsHanging());
        s.onOptionsDropped();
        assertFalse(s.keepsHanging());
        s.onStarted(4_100 * MS);
        play(s, 4_200, 300, 1);
        assertFalse(s.keepsHanging());
        s.onInput(400_000 * MS);
        s.check(402_000 * MS);
        assertTrue(s.keepsHanging());
    }
}
