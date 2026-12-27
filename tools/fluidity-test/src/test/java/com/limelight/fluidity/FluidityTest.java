package com.limelight.fluidity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.limelight.lunimbo.video.OneFramePerRefresh;

import org.junit.Test;

import java.util.Arrays;
import java.util.Random;

/** With a simulated screen that shows the newest frame of each refresh, as Android does. */
public class FluidityTest {
    private static final long PERIOD = 8_333_333, TO_SCREEN = 20_000_000;
    private static final int WARM_UP = 180, MEASURED = 960;

    /** 6 ms, more or less irregular. */
    private static final long[] DECODER = new Random(2).doubles(200, 5_200_000, 6_800_000).mapToLong(d -> (long) d).toArray();

    private final long[] ready = Arrivals.offsets(WARM_UP + MEASURED, MEASURED, 1e9 / PERIOD, PERIOD, DECODER, 1);
    private long[] shown;

    /** remembered: how many frames the system keeps. */
    private FrameLog.Result run(boolean onePerRefresh, int remembered, boolean echo) {
        int count = ready.length;
        long[] asked = new long[count], latch = new long[count];
        shown = new long[count];
        OneFramePerRefresh policy = onePerRefresh ? new OneFramePerRefresh(120) : null;
        for (int n = 0; n < count; n++) {
            asked[n] = ready[n];
            if (policy != null) {
                long deadline = (ready[n] / PERIOD + 1) * PERIOD;
                policy.decoded(DECODER[n % DECODER.length], PERIOD);
                long target = policy.pick(ready[n], deadline + TO_SCREEN, deadline, PERIOD);
                if (target != OneFramePerRefresh.NOW) {
                    asked[n] = target - PERIOD / 4;
                }
            }
            long byTime = asked[n] - TO_SCREEN;
            long from = asked[n] == ready[n] ? ready[n] : Math.max(ready[n], byTime);
            latch[n] = (from + PERIOD - 1) / PERIOD;
        }
        for (int n = 0; n < count; n++) {
            boolean replaced = n + 1 < count && latch[n + 1] <= latch[n];
            shown[n] = replaced ? -1 : latch[n] * PERIOD + TO_SCREEN;
        }
        FrameLog log = new FrameLog(count, WARM_UP, 1e9 / PERIOD, PERIOD);
        for (int n = 0; n < count; n++) {
            log.sent(n, n + 1, ready[n], echo ? shown[n] : asked[n]);
            final long now = ready[n];
            final int newest = n;
            log.poll(id -> look((int) id - 1, now, newest, remembered));
        }
        log.poll(id -> look((int) id - 1, Long.MAX_VALUE, count - 1, remembered));
        log.poll(id -> look((int) id - 1, Long.MAX_VALUE, count - 1, remembered));
        return log.result("test");
    }

    private long look(int n, long now, int newest, int remembered) {
        if (n <= newest - remembered) {
            return FrameTimestamps.FORGOTTEN;
        }
        return shown[n] < 0 || shown[n] > now ? FrameTimestamps.PENDING : shown[n];
    }

    private int reallyDropped() {
        return (int) Arrays.stream(shown).skip(WARM_UP).filter(t -> t < 0).count();
    }

    @Test
    public void countsExactlyTheFramesTheScreenThrewAway() {
        FrameLog.Result r = run(false, 8, false);
        System.out.println(r.toLine());
        assertEquals(reallyDropped(), r.dropped);
        assertEquals(0, r.unknown);
        assertTrue(r.dropped > 20);
        assertTrue(r.timesAreReal());
    }

    @Test
    public void tellsTheOptionApart() {
        FrameLog.Result without = run(false, 8, false);
        FrameLog.Result with = run(true, 8, false);
        System.out.println(with.toLine());
        assertEquals(reallyDropped(), with.dropped);
        assertTrue(with.dropped * 5 < without.dropped);
        assertTrue(with.delayMs > without.delayMs);
    }

    @Test
    public void forgottenFramesAreNotCalledDropped() {
        FrameLog.Result r = run(false, 2, false);
        assertEquals(0, r.dropped);
        assertTrue(r.unknown > 900);
        assertFalse(r.timesAreReal());
    }

    @Test
    public void repeatedRequestIsNotARealTime() {
        assertFalse(run(false, 8, true).timesAreReal());
    }
}
