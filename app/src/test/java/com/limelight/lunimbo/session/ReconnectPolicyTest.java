package com.limelight.lunimbo.session;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReconnectPolicyTest {
    private static final int TIMEOUT = -408;

    @Test
    public void keepsTryingUntilTheWindowEnds() {
        assertTrue(ReconnectPolicy.afterFailedAttempt(1000, 1000 + 5_000, TIMEOUT));
        assertTrue(ReconnectPolicy.afterFailedAttempt(1000, 1000 + 59_000, TIMEOUT));
        assertFalse(ReconnectPolicy.afterFailedAttempt(1000, 1000 + 60_000, TIMEOUT));
    }

    @Test
    public void aFirstConnectionThatFailsShowsTheError() {
        assertFalse(ReconnectPolicy.afterFailedAttempt(-1, 5_000, TIMEOUT));
    }

    @Test
    public void aRefusalFromTheHostIsFinal() {
        assertFalse(ReconnectPolicy.afterFailedAttempt(1000, 2000, 0));
        assertFalse(ReconnectPolicy.afterFailedAttempt(1000, 2000, 403));
    }

    @Test
    public void aShortStreamOnlyReconnectsInsideTheWindow() {
        assertFalse(ReconnectPolicy.afterDrop(-1, 5_000, 3_000));
        assertTrue(ReconnectPolicy.afterDrop(1000, 20_000, 3_000));
        assertFalse(ReconnectPolicy.afterDrop(1000, 90_000, 3_000));
        assertTrue(ReconnectPolicy.afterDrop(1000, 90_000, 30_000));
    }

    @Test
    public void waitsForTheNetworkUpTo90Seconds() {
        assertTrue(ReconnectPolicy.keepWaitingForNetwork(1000, 1000 + 70_000));
        assertTrue(ReconnectPolicy.keepWaitingForNetwork(1000, 1000 + 89_000));
        assertFalse(ReconnectPolicy.keepWaitingForNetwork(1000, 1000 + 90_000));
        assertFalse(ReconnectPolicy.keepWaitingForNetwork(-1, 5_000));
    }
}
