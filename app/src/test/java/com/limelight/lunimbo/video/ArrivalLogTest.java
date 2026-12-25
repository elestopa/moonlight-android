package com.limelight.lunimbo.video;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ArrivalLogTest {
    @Test
    public void writesGapsAndAges() {
        ArrivalLog log = new ArrivalLog();
        assertEquals(0, log.takeLines().length);
        log.add(1_000, 21_000_000);
        log.add(9_000, 29_340_000);
        log.add(18_000, 37_500_000);
        assertArrayEquals(new String[]{"FrameArrivals: n=3 start=21000000 gaps=83,82 age=200,203,195"}, log.takeLines());
        assertEquals(0, log.takeLines().length);
    }

    @Test
    public void linesFitInTheAndroidLog() {
        ArrivalLog log = new ArrivalLog();
        for (int i = 0; i < 2000; i++) {
            log.add(i * 8_333L, i * 8_333_333L + 34_000_000);
        }
        String[] lines = log.takeLines();
        assertEquals(2, lines.length);
        for (String line : lines) {
            assertTrue(line.length() < 4000);
        }
    }
}
