package com.limelight.lunimbo.session;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

public class PcSuspendTest {
    @Test
    public void findsTheCommandByItsName() {
        assertEquals(1, PcSuspend.commandIndex(Arrays.asList("Calculator", "Sleep", "Shutdown")));
        assertEquals(0, PcSuspend.commandIndex(Collections.singletonList(" SUSPENDER el PC")));
        assertEquals(2, PcSuspend.commandIndex(Arrays.asList(null, "", "Suspensión")));
    }

    @Test
    public void neverPicksAnotherOne() {
        assertEquals(-1, PcSuspend.commandIndex(null));
        assertEquals(-1, PcSuspend.commandIndex(Collections.emptyList()));
        assertEquals(-1, PcSuspend.commandIndex(Arrays.asList("Shutdown", "Restart", "Lock", "Don't sleep", "No suspender")));
    }
}
