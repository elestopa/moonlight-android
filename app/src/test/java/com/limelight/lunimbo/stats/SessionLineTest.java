package com.limelight.lunimbo.stats;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SessionLineTest {
    @Test
    public void newSessionShowsNetworkAndSettings() {
        SessionStats.Session s = new SessionStats.Session();
        s.decoder = "c2.mtk.av1.decoder.lowlatency";
        s.ull = true;
        s.rttMs = 48;
        s.rttMaxMs = 120;
        s.remote = true;
        s.network = "mobile";
        String line = SessionStats.line(s);
        assertTrue(line, line.contains("mobile (remote)"));
        assertTrue(line, line.contains("network round trip 48 ms (highest 120 ms)"));
        assertTrue(line, line.contains("ull=true"));
        assertFalse(line, line.contains("pauses"));
        assertFalse(line, line.contains("without the wait"));
        s.toScreen = 0;
        assertTrue(SessionStats.line(s).contains("0 ms without the wait for the screen (decode"));
        assertFalse(line, line.contains("one-per-refresh"));
        s.onePerRefresh = true;
        assertTrue(SessionStats.line(s).contains("vsync=auto one-per-refresh]"));
        s.flow.pauses = 2;
        s.flow.longestPauseMs = 340;
        line = SessionStats.line(s);
        assertTrue(line, line.endsWith("; 2 pauses of 100 ms or more (longest 340 ms, 0 with lost frames)"));
    }

    @Test
    public void oldSessionDoesNotClaimSettingsWereOff() {
        String line = SessionStats.line(new SessionStats.Session());
        assertFalse(line, line.contains("ull="));
        assertTrue(line, line.contains("decoder settings unknown"));
        assertTrue(line, line.contains("network round trip unknown"));
    }
}
