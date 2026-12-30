package com.limelight.lunimbo.video;

import static org.junit.Assert.*;

import com.limelight.lunimbo.video.SyncTrials.Mode;

import org.junit.Test;

import java.util.Random;

public class SyncTrialsTest {
    private static final long P = 16_666_667, TO_SCREEN = 15_666_667, MS = 1_000_000;

    /** Frames at 60 fps, ready so long after arriving, on a 60 Hz screen a bit off the PC's clock. */
    private static SyncTrials play(int seconds, double decodeMs, double spreadMs, double drift) {
        Random random = new Random(1);
        SyncTrials t = new SyncTrials(60);
        for (int i = 0; i < seconds * 60; i++) {
            long arrival = (long) (1e9 + i * P * drift);
            long now = arrival + (long) ((decodeMs + Math.max(-3, Math.min(3, random.nextGaussian())) * spreadMs) * MS);
            long deadline = (now / P + 1) * P;
            t.add(arrival, now, deadline + TO_SCREEN, deadline, P);
        }
        return t;
    }

    @Test
    public void sayingThatAllIsWellTakesThreeMinutes() {
        assertNull(play(150, 8, 0, 1).result());
        assertNotNull(play(190, 8, 0, 1).result());
    }

    @Test
    public void whatStuttersIsKnownBefore() {
        int seconds = 0;
        SyncTrials t = null;
        while (seconds < 180 && (t == null || !t.enough())) {
            seconds += 5;
            t = play(seconds, 12, 2, 1.0003);
        }
        assertTrue("" + seconds, seconds >= 45 && seconds <= 120);
        SyncTrials.Result r = t.result();
        assertFalse(r.text(), r.isSmooth(Mode.LATENCY));
        assertEquals(play(400, 12, 2, 1.0003).result().best(true), r.best(true));
    }

    @Test
    public void shortGamesAddUp() {
        SyncTrials first = play(100, 8, 0, 1);
        assertNull(first.result());
        SyncTrials second = new SyncTrials(60);
        second.restore(first.state());
        assertEquals(first.state(), second.state());
        for (int i = 0; i < 60 * 95; i++) {
            long arrival = (long) 9e12 + i * P;
            long now = arrival + 8 * MS, deadline = (now / P + 1) * P;
            second.add(arrival, now, deadline + TO_SCREEN, deadline, P);
        }
        assertNotNull(second.result());
        assertTrue(second.seconds() > first.seconds());
    }

    @Test
    public void whatIsNotAStateIsIgnored() {
        for (String bad : new String[]{null, "", "x", "40", "40;LATENCY 1 2 3", "40;OTHER 1 2 3"}) {
            SyncTrials t = new SyncTrials(60);
            t.restore(bad);
            assertEquals("" + bad, "", t.state());
        }
    }

    @Test
    public void steadyFramesNeedNoWait() {
        SyncTrials.Result r = play(200, 8, 0, 1).result();
        assertEquals(0, r.roughPercent(Mode.LATENCY), 0);
        assertEquals(Mode.LATENCY, r.best(true));
    }

    @Test
    public void whenThePhaseDriftsLowestLatencyIsRoughAtTimes() {
        SyncTrials.Result r = play(400, 12, 2, 1.0003).result();
        assertFalse(r.text(), r.isSmooth(Mode.LATENCY));
        assertTrue(r.text(), r.isSmooth(Mode.ONE_PER_REFRESH));
        assertTrue(r.text(), r.delayMs(Mode.LATENCY) < r.delayMs(Mode.ALWAYS));
        assertNotEquals(Mode.LATENCY, r.best(true));
    }

    @Test
    public void onlyWithAsManyFpsAsHz() {
        SyncTrials t = new SyncTrials(60);
        long p = P / 2;
        for (int i = 0; i < 60 * 200; i++) {
            long now = 1_000_000_000L + i * P;
            t.add(now - 8 * MS, now, now + 20 * MS, now + 4 * MS, p);
        }
        assertNull(t.result());
        assertTrue(t.atOtherRate());
        // The screen gets to the stream's rate after all
        t.add(500 * 1_000_000_000L, 500 * 1_000_000_000L + 8 * MS, 500 * 1_000_000_000L + 28 * MS, 500 * 1_000_000_000L + 12 * MS, P);
        assertFalse(t.atOtherRate());
    }

    /** With the refreshes looked at for 40 s of every 80, and that many gaps for each frame of the rest. */
    private static String playInTurns(int gapsPerFrame) {
        Random random = new Random(1);
        SyncTrials t = new SyncTrials(60);
        for (int i = 0; i < 60 * 400; i++) {
            long arrival = (long) (1e9 + i * P * 1.0003);
            long now = arrival + (long) ((12 + 2 * random.nextGaussian()) * MS);
            long deadline = (now / P + 1) * P;
            if (i / 2400 % 2 == 0) {
                t.add(arrival, now, deadline + TO_SCREEN, deadline, P);
            } else if (i % 2400 == 0) {
                t.gap();
            }
            for (int g = 1; g < gapsPerFrame && i / 2400 % 2 != 0; g++) {
                t.gap();
            }
        }
        return t.result().text();
    }

    @Test
    public void startingOverAgainAndAgainChangesNothing() {
        assertEquals(playInTurns(1), playInTurns(3));
    }

    @Test
    public void aSlowGameDoesNotCount() {
        SyncTrials t = new SyncTrials(60);
        for (int i = 0; i < 60 * 200; i++) {
            long now = 1_000_000_000L + i * P * 2;
            t.add(now - 8 * MS, now, now + 20 * MS, now + 4 * MS, P);
        }
        assertNull(t.result());
    }

    private static SyncTrials.Result tcl() {
        return SyncTrials.Result.parse("LATENCY 40.3 5.0 38;ONE_PER_REFRESH 45.0 0.9 0;INTERMEDIATE 42.1 2.1 25;" +
                "PATIENT 49.8 0.5 0;ALWAYS 55.7 0.2 0");
    }

    @Test
    public void takesTheLeastDelayThatLooksSmooth() {
        assertEquals(Mode.ONE_PER_REFRESH, tcl().best(true));
        assertEquals(Mode.ALWAYS, tcl().smoothest(false));
        assertEquals(tcl().text(), SyncTrials.Result.parse(tcl().text()).text());
    }

    @Test
    public void automaticOnlyCountsOnRealtek() {
        SyncTrials.Result r = SyncTrials.Result.parse("LATENCY 40 5 38;PATIENT 45 0.5 0;ALWAYS 55 0.4 0");
        assertEquals(Mode.PATIENT, r.best(true));
        assertEquals(Mode.ALWAYS, r.best(false));
    }

    @Test
    public void ifNoneIsSmoothTheSmoothest() {
        assertEquals(Mode.ALWAYS, SyncTrials.Result.parse("LATENCY 40 15 90;ALWAYS 55 6 60").best(true));
    }

    @Test
    public void anythingElseIsNothing() {
        assertNull(SyncTrials.Result.parse(""));
        assertNull(SyncTrials.Result.parse(null));
        assertNull(SyncTrials.Result.parse("OTHER 1 2 3"));
    }
}
