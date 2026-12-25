package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;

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
}
