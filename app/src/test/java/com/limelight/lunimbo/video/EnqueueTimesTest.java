package com.limelight.lunimbo.video;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class EnqueueTimesTest {
    private final EnqueueTimes times = new EnqueueTimes();

    @Test
    public void takesEachFrameOnce() {
        times.add(1000, 5);
        times.add(2000, 9);
        assertEquals(5, times.get(1000));
        assertEquals(5, times.take(1000));
        assertEquals(0, times.take(1000));
        assertEquals(0, times.get(1000));
        assertEquals(9, times.take(2000));
        assertEquals(0, times.take(3000));
    }

    @Test
    public void aRepeatedFrameGivesTheNewestTime() {
        times.add(1000, 5);
        times.add(1000, 7);
        assertEquals(7, times.take(1000));
        assertEquals(5, times.take(1000));
    }

    @Test
    public void framesThatNeverComeOutAreForgotten() {
        times.add(1, 100);
        for (int i = 2; i <= EnqueueTimes.SIZE; i++) {
            times.add(i, 100 + i);
        }
        assertEquals(100, times.get(1));
        times.add(EnqueueTimes.SIZE + 1, 999);
        assertEquals(0, times.get(1));
        assertEquals(102, times.get(2));
        assertEquals(999, times.get(EnqueueTimes.SIZE + 1));
    }
}
