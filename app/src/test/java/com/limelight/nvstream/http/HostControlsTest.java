package com.limelight.nvstream.http;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class HostControlsTest {
    private static final String RESUME = "9a1c5a25-58fe-40e0-b9aa-7d3f00000001";
    private static final String DISCONNECT_MONITOR = "9a1c5a25-58fe-40e0-b9aa-7d3f00000002";
    private static final String DISCONNECT_INPUT = "9A1C5A25-58FE-40E0-B9AA-7D3F00000003";
    private static final String TERMINATE = "9a1c5a25-58fe-40e0-b9aa-7d3f00000004";

    @Test
    public void disconnectMonitorAlreadyGoneIsNotAnError() {
        assertEquals(HostControls.Outcome.ALREADY_DISCONNECTED, HostControls.classify(DISCONNECT_MONITOR, 409));
        assertEquals(HostControls.Outcome.ALREADY_DISCONNECTED, HostControls.classify(DISCONNECT_INPUT, 409));
        assertEquals(HostControls.Outcome.DONE, HostControls.classify(DISCONNECT_MONITOR, 410));
    }

    @Test
    public void retainedReleaseStillWarns() {
        assertEquals(HostControls.Outcome.ERROR, HostControls.classify(DISCONNECT_MONITOR, 503));
        assertEquals(HostControls.Outcome.ERROR, HostControls.classify(DISCONNECT_MONITOR, 500));
    }

    @Test
    public void staleResumeAndTerminate() {
        assertEquals(HostControls.Outcome.SESSION_ENDED, HostControls.classify(RESUME, 404));
        assertEquals(HostControls.Outcome.ERROR, HostControls.classify(RESUME, 409));
        assertEquals(HostControls.Outcome.DONE, HostControls.classify(TERMINATE, 410));
    }

    @Test
    public void apolloAndSunshineAppsAreUntouched() {
        assertEquals(HostControls.Outcome.ERROR, HostControls.classify(null, 409));
        assertEquals(HostControls.Outcome.ERROR, HostControls.classify("", 410));
        assertEquals(HostControls.Outcome.ERROR, HostControls.classify(NvApp.REMOTE_INPUT_UUID, 409));
        assertEquals(HostControls.Outcome.ERROR, HostControls.classify("9a1c5a25-58fe-40e0-b9aa-7d3f00000009", 410));
        assertEquals(HostControls.Outcome.ERROR, HostControls.classify("9a1c5a25-58fe-40e0-b9aa-7d3f000000020", 409));
    }
}
