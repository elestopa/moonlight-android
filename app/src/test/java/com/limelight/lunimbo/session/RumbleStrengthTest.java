package com.limelight.lunimbo.session;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class RumbleStrengthTest {
    @Test
    public void scalesTheUnsignedValue() {
        assertEquals(0xffff, RumbleStrength.scale((short) 0xffff, 100) & 0xffff);
        assertEquals(32767, RumbleStrength.scale((short) 0xffff, 50) & 0xffff);
        assertEquals(0x9000 / 10, RumbleStrength.scale((short) 0x9000, 10) & 0xffff);
    }

    @Test
    public void stoppingAlwaysStops() {
        for (int percent = 0; percent <= 100; percent += 10) {
            assertEquals(0, RumbleStrength.scale((short) 0, percent));
        }
    }
}
