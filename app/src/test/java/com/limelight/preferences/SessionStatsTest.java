package com.limelight.preferences;

import static org.junit.Assert.*;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class SessionStatsTest {
    private static SessionStats.Session s(String pacing, float lat, float fps) {
        SessionStats.Session s = new SessionStats.Session();
        s.pacing = pacing;
        s.resolution = "1920x1080";
        s.fps = 60;
        s.codec = "HEVC";
        s.network = "wifi";
        s.latencyMs = lat;
        s.shownFps = fps;
        s.durationSec = 600;
        return s;
    }

    @Test
    public void fireTvBalancedVsLatency() {
        // Fire TV Stick 4K Max, measured: Balanced ~105 ms, "Prefer lowest latency" ~60 ms
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(s("latency", 60, 59.5f));
        h.add(s("latency", 58, 59.8f));
        h.add(s("balanced", 105, 59.9f));
        h.add(s("balanced", 103, 59.9f));
        SessionStats.Advice a = SessionStats.decide(h, "balanced", "latency");
        assertNotNull(a);
        assertEquals("latency", a.to);
        assertEquals(104, a.fromMs);
        assertEquals(59, a.toMs);
        assertTrue(a.measured);
    }

    @Test
    public void noAdviceWhenAlreadyBest() {
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(s("balanced", 105, 60));
        h.add(s("latency", 60, 60));
        h.add(s("latency", 61, 60));
        assertNull(SessionStats.decide(h, "latency", "latency"));
    }

    @Test
    public void noAdviceWhenFasterButChoppy() {
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(s("warp", 40, 45));
        h.add(s("balanced", 80, 60));
        h.add(s("balanced", 82, 60));
        assertNull(SessionStats.decide(h, "balanced", "balanced"));
    }

    @Test
    public void smallDifferenceIsIgnored() {
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(s("latency", 30, 60));
        h.add(s("balanced", 38, 60));
        h.add(s("balanced", 40, 60));
        assertNull(SessionStats.decide(h, "balanced", "balanced"));
    }

    @Test
    public void otherVideoSettingsAreNotCompared() {
        List<SessionStats.Session> h = new ArrayList<>();
        SessionStats.Session k = s("latency", 50, 60);
        k.resolution = "1280x720";
        h.add(k);
        h.add(s("balanced", 105, 60));
        h.add(s("balanced", 105, 60));
        assertNull(SessionStats.decide(h, "balanced", "balanced"));
    }

    @Test
    public void suggestsUntriedRecommendedWhenSlow() {
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(s("balanced", 105, 60));
        h.add(s("balanced", 104, 60));
        h.add(s("balanced", 110, 60));
        SessionStats.Advice a = SessionStats.decide(h, "balanced", "latency");
        assertNotNull(a);
        assertEquals("latency", a.to);
        assertFalse(a.measured);
        // Needs at least 3 sessions, and none if it's already fast
        h.remove(2);
        assertNull(SessionStats.decide(h, "balanced", "latency"));
    }

    @Test
    public void shortSessionsDoNotCount() {
        List<SessionStats.Session> h = new ArrayList<>();
        SessionStats.Session quick = s("latency", 50, 60);
        quick.durationSec = 20;
        h.add(quick);
        h.add(s("balanced", 105, 60));
        h.add(s("balanced", 105, 60));
        assertNull(SessionStats.decide(h, "balanced", "balanced"));
    }

    @Test
    public void notNowWaitsForTenNewerSessionsEvenWithAFullHistory() {
        List<SessionStats.Session> h = new ArrayList<>();
        for (int i = 1; i <= 60; i++) {
            SessionStats.Session x = s("balanced", 105, 60);
            x.when = i;
            h.add(x);
        }
        assertTrue(SessionStats.snoozeOver(h, 0));
        long mark = 60;
        assertFalse(SessionStats.snoozeOver(h, mark));
        // The history stays at 60: the oldest drop out as new ones arrive
        for (int i = 61; i <= 69; i++) {
            h.remove(0);
            SessionStats.Session x = s("balanced", 105, 60);
            x.when = i;
            h.add(x);
        }
        assertFalse(SessionStats.snoozeOver(h, mark));
        h.remove(0);
        SessionStats.Session x = s("balanced", 105, 60);
        x.when = 70;
        h.add(x);
        assertTrue(SessionStats.snoozeOver(h, mark));
    }
}
