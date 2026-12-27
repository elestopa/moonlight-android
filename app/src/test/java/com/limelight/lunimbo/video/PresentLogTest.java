package com.limelight.lunimbo.video;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PresentLogTest {
    @Test
    public void writesEachFrame() {
        PresentLog log = new PresentLog();
        log.add(1_000, 13_000_000, 33_000_000, 62_500);
        log.add(17_000, 30_000_000, 49_700_000, 1_020);
        assertArrayEquals(new String[]{
                "FramePresents: n=2 start=13000000 gaps=0,170 age=120,130 aim=200,197 size=625,10"}, log.takeLines());
        assertEquals(0, log.takeLines().length);
    }

    @Test
    public void linesFitInTheAndroidLog() {
        PresentLog log = new PresentLog();
        for (int i = 0; i < 2000; i++) {
            log.add(i * 16_667L, i * 16_666_667L + 134_000_000, i * 16_666_667L + 170_000_000, 250_000);
        }
        String[] lines = log.takeLines();
        assertEquals(5, lines.length);
        for (String line : lines) {
            assertTrue(line.length() < 4000);
        }
    }
}
