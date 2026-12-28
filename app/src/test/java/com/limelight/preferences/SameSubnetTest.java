package com.limelight.preferences;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class SameSubnetTest {
    private static boolean same(int a, int b, int prefix) {
        return AddComputerManually.sameSubnet(new byte[] {(byte) 192, (byte) 168, (byte) a, 10},
                new byte[] {(byte) 192, (byte) 168, (byte) b, 20}, prefix);
    }

    @Test
    public void comparesFromTheMostSignificantBit() {
        assertEquals(true, same(0, 0, 24));
        assertEquals(false, same(0, 1, 24));
        // 192.168.4.0/22 goes from .4 to .7
        assertEquals(true, same(4, 7, 22));
        assertEquals(false, same(4, 8, 22));
        // A broken interface can report more bits than the address has
        assertEquals(false, same(0, 0, 64));
    }
}
