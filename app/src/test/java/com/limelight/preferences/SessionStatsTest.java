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

    private static SessionStats.Session hfr(float rx, float shown) {
        SessionStats.Session s = s("latency", 11, shown);
        s.resolution = "2712x1220";
        s.fps = 120;
        s.network = "mobile";
        s.rxFps = rx;
        return s;
    }

    @Test
    public void fpsAdviceWhenDeviceDropsArrivingFrames() {
        // PC sends ~115 fps, phone shows ~46: the phone is the bottleneck
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(hfr(114, 45));
        h.add(hfr(116, 47));
        h.add(hfr(115, 46));
        SessionStats.FpsAdvice a = SessionStats.decideFps(h);
        assertNotNull(a);
        assertEquals(120, a.from);
        assertEquals(60, a.to);
        assertEquals(115, a.rxFps);
        assertEquals(46, a.shownFps);
    }

    @Test
    public void noFpsAdviceWhenPcIsTheLimit() {
        // Only ~48 fps arrive and all are shown: the game/PC is slow, 60 fps wouldn't help
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(hfr(48, 47.5f));
        h.add(hfr(49, 48.5f));
        h.add(hfr(47, 46.8f));
        assertNull(SessionStats.decideFps(h));
    }

    @Test
    public void noFpsAdviceWithoutReceivedFps() {
        // Sessions from builds that didn't measure received frames
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(hfr(-1, 45));
        h.add(hfr(-1, 47));
        h.add(hfr(-1, 46));
        assertNull(SessionStats.decideFps(h));
    }

    @Test
    public void noFpsAdviceAtSixtyOrWithFewSessions() {
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(hfr(115, 46));
        h.add(hfr(115, 46));
        assertNull(SessionStats.decideFps(h));
        List<SessionStats.Session> h60 = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            SessionStats.Session k = hfr(58, 40);
            k.fps = 60;
            h60.add(k);
        }
        assertNull(SessionStats.decideFps(h60));
    }
}
