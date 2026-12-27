package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RegularMarksTest {
    /** 25 fps and then 60, with the millisecond rounding of the real arrivals. */
    private static long arrivalUs(int frame) {
        double ms = frame < 100 ? frame * 40.0 : 4000 + (frame - 100) * 1000 / 60.0;
        return 5_000_000L + (long) ms * 1000;
    }

    @Test
    public void oneFrameApartWhateverArrives() {
        RegularMarks marks = new RegularMarks(60);
        long before = marks.next(arrivalUs(0));
        assertEquals(arrivalUs(0), before);
        for (int i = 1; i < 2000; i++) {
            long mark = marks.next(arrivalUs(i));
            assertTrue(mark - before == 16_666 || mark - before == 16_667);
            before = mark;
        }
        // No drift
        assertEquals(arrivalUs(0) + Math.round(1999 * 1_000_000 / 60.0), before);
    }

    @Test
    public void givesBackTheArrivalOfFramesOnTheWay() {
        for (float fps : new float[]{60, 59.94f, 120}) {
            RegularMarks marks = new RegularMarks(fps);
            long[] given = new long[2000];
            for (int i = 0; i < given.length; i++) {
                given[i] = marks.next(arrivalUs(i));
                // The newest and one that took 30 frames to come out
                assertEquals(arrivalUs(i), marks.arrival(given[i]));
                int late = Math.max(0, i - 30);
                assertEquals(arrivalUs(late), marks.arrival(given[late]));
            }
        }
    }

    @Test
    public void unknownTimesStayAsTheyAre() {
        RegularMarks marks = new RegularMarks(60);
        assertEquals(0, marks.arrival(0));
        long first = marks.next(5_000_000);
        assertEquals(0, marks.arrival(0)); // Codec configuration
        assertEquals(first + 5, marks.arrival(first + 5));
        for (int i = 0; i < RegularMarks.SIZE; i++) {
            marks.next(6_000_000 + i);
        }
        assertEquals(first, marks.arrival(first)); // Too old
    }
}
