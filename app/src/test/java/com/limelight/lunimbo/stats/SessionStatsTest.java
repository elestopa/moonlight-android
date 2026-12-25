package com.limelight.lunimbo.stats;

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
    public void differentMeasuresAreNotCompared() {
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(s("latency", 8, 60));
        h.add(s("latency", 8, 60));
        h.add(s("balanced", 40, 60));
        h.add(s("balanced", 40, 60));
        assertNotNull(SessionStats.decide(h, "balanced", "latency"));
        // With and without the wait for the screen
        for (int i = 0; i < 4; i++) h.get(i).toScreen = i < 2 ? 0 : 1;
        assertNull(SessionStats.decide(h, "balanced", "latency"));
        // Aimed at a refresh or not. Older builds left the default empty
        for (int i = 0; i < 4; i++) h.get(i).toScreen = 0;
        h.get(2).vsyncPresent = h.get(3).vsyncPresent = "on";
        assertNull(SessionStats.decide(h, "balanced", "latency"));
        h.get(2).vsyncPresent = h.get(3).vsyncPresent = "auto";
        assertNotNull(SessionStats.decide(h, "balanced", "latency"));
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

    @Test
    public void shortFirstTryStillGetsTheStatsQuestion() {
        assertFalse(AnonymousStats.everSent(""));
        assertFalse(AnonymousStats.everSent("1798000000000|skipped"));
        assertTrue(AnonymousStats.everSent("1798000000000|ok"));
        assertTrue(AnonymousStats.everSent("1798000000000|http 400 bad"));
    }

    private static boolean pcShort(int fps, int sent, int sentLast, int movingSec, float lost) {
        SessionStats.Session s = s("latency", 9, sent);
        s.fps = fps;
        s.lostPercent = lost;
        s.flow.sentFps = sent;
        s.flow.recentSentFps = sentLast;
        s.flow.movingSec = movingSec;
        return SessionStats.pcFallsShort(s);
    }

    @Test
    public void pcFallsShortInOneShortSession() {
        assertTrue(pcShort(120, 58, 61, 30, 0));
        // Still opening the game
        assertFalse(pcShort(120, 58, 61, 29, 0));
        assertTrue(pcShort(60, 32, 33, 45, 0));
        // Less clear: only with enough video
        assertFalse(pcShort(120, 84, 88, 60, 0));
        assertTrue(pcShort(120, 84, 88, 120, 0));
        // X6 Pro with a video, after finding it at ~105 fps (report 2GBDSN)
        assertTrue(pcShort(120, 55, 54, 92, 0));
        // A slow start (loading, intro) and then the game keeps up
        assertFalse(pcShort(120, 60, 118, 60, 0));
    }

    @Test
    public void pcDoesNotFallShortWithoutGrounds() {
        assertFalse(pcShort(120, 100, 118, 600, 0));
        // Mostly still picture, network loss, 30 fps asked, or no measure
        assertFalse(pcShort(120, 58, 61, 11, 0));
        assertFalse(pcShort(120, 58, 61, 600, 5));
        assertFalse(pcShort(30, 15, 16, 600, 0));
        assertFalse(pcShort(120, -1, -1, 0, 0));
    }

    private static SessionStats.Session first(int sent, int received, int shown, float hz, float lat) {
        SessionStats.Session s = s("latency", lat, shown);
        s.fps = 120;
        s.displayHz = hz;
        s.flow.movingSec = 25;
        s.flow.sentFps = s.flow.recentSentFps = sent;
        s.flow.receivedFps = received;
        s.flow.shownFps = shown;
        s.flow.pauses = 0;
        return s;
    }

    /** On its own screen, not a TV or an external one. */
    private static SessionStats.Session phone(SessionStats.Session s) {
        s.panelLines = 1220;
        return s;
    }

    @Test
    public void firstTryAlwaysHasAnAnswer() {
        assertEquals(SessionDiagnosis.Cause.GOOD, SessionDiagnosis.of(first(118, 118, 117, 120, 7)));
        // A 60 Hz TV that takes every frame, and a system that doesn't report what it shows
        assertEquals(SessionDiagnosis.Cause.GOOD, SessionDiagnosis.of(first(118, 118, 118, 60, 34)));
        assertEquals(SessionDiagnosis.Cause.GOOD, SessionDiagnosis.of(first(118, 118, 0, 120, 7)));
        assertEquals(SessionDiagnosis.Cause.SLOW, SessionDiagnosis.of(first(118, 118, 117, 120, 105)));
        assertEquals(SessionDiagnosis.Cause.EARLY, SessionDiagnosis.of(first(58, 58, 58, 120, 7)));
        assertEquals(SessionDiagnosis.Cause.ALMOST, SessionDiagnosis.of(first(90, 90, 90, 120, 7)));
        assertEquals(SessionDiagnosis.Cause.SCREEN, SessionDiagnosis.of(phone(first(118, 118, 60, 60, 11))));
        assertEquals(SessionDiagnosis.Cause.DEVICE, SessionDiagnosis.of(first(118, 116, 46, 120, 11)));
        SessionStats.Session s = first(118, 110, 110, 120, 7);
        s.flow.pauses = 3;
        assertEquals(SessionDiagnosis.Cause.UNCLEAR, SessionDiagnosis.of(s));
        s.flow.pausesWithLoss = 3;
        assertEquals(SessionDiagnosis.Cause.NETWORK, SessionDiagnosis.of(s));
        s.flow.movingSec = 11;
        assertEquals(SessionDiagnosis.Cause.TOO_SHORT, SessionDiagnosis.of(s));
        assertEquals(SessionDiagnosis.Cause.TOO_SHORT, SessionDiagnosis.of(new SessionStats.Session()));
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

    @Test
    public void fpsAdviceUsesPeakWhenMenusLowerTheAverage() {
        // Average only 80 fps arrive (menus, loading screens), but while playing 118 arrive and
        // ~50 are shown. The old 75 % of the average (90) would have blamed the PC.
        List<SessionStats.Session> h = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            SessionStats.Session x = hfr(80, 36);
            x.peakRxFps = 118;
            x.peakShownFps = 52;
            h.add(x);
        }
        SessionStats.FpsAdvice a = SessionStats.decideFps(h);
        assertNotNull(a);
        assertEquals(SessionStats.FpsAdvice.CAUSE_DEVICE, a.cause);
    }

    @Test
    public void noFpsAdviceWhenPeakSaysPcIsTheLimit() {
        // Even while playing only ~70 fps arrive: the PC/game is the limit
        List<SessionStats.Session> h = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            SessionStats.Session x = hfr(100, 45);
            x.peakRxFps = 70;
            h.add(x);
        }
        assertNull(SessionStats.decideFps(h));
    }

    @Test
    public void fpsAdviceForScreenAtSixtyHz() {
        // HyperOS kept the panel at 60 Hz: 115 arrive, ~59 shown (ratio 0.51)
        List<SessionStats.Session> h = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            SessionStats.Session x = phone(hfr(115, 59));
            x.peakRxFps = 119;
            x.peakShownFps = 60;
            x.displayHz = 60;
            h.add(x);
        }
        SessionStats.FpsAdvice a = SessionStats.decideFps(h);
        assertNotNull(a);
        assertEquals(SessionStats.FpsAdvice.CAUSE_SCREEN, a.cause);
        assertEquals(60, a.displayHz);
        assertEquals(60, a.to);
    }

    @Test
    public void noFpsAdviceWhenSixtyHzScreenTakesAllFrames() {
        // Fire TV Stick 4K Max, 60 Hz screen: all of the 120 fps are taken, with less latency
        // than at 60. The desktop and menus lower the averages, not the peak.
        List<SessionStats.Session> h = new ArrayList<>();
        float[][] rxShown = {{60.2f, 60.1f}, {64.8f, 64.9f}, {94.8f, 94.9f}};
        for (float[] v : rxShown) {
            SessionStats.Session x = hfr(v[0], v[1]);
            x.resolution = "1920x1080";
            x.peakRxFps = 120;
            x.peakShownFps = 120;
            x.displayHz = 60;
            h.add(x);
        }
        assertNull(SessionStats.decideFps(h));
    }

    @Test
    public void noFpsAdviceWhenATvOnlyCountsWhatComesOut() {
        // The same Fire TV on a system that reports the 60 frames that come out, not the 120 it takes
        List<SessionStats.Session> h = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            SessionStats.Session x = hfr(118, 59);
            x.peakRxFps = 120;
            x.displayHz = 60;
            x.latencyMs = 35;
            h.add(x);
        }
        assertNull(SessionStats.decideFps(h));
    }

    @Test
    public void fpsAdviceWhenSixtyHzTvDecoderCantKeepUp() {
        // TCL G10 (60 Hz) at 1440p120: the decoder only manages 75-87 fps
        List<SessionStats.Session> h = new ArrayList<>();
        for (float shown : new float[]{75, 81, 87}) {
            SessionStats.Session x = hfr(118, shown);
            x.resolution = "2560x1440";
            x.peakRxFps = 120;
            x.peakShownFps = 87;
            x.latencyMs = 250;
            x.displayHz = 60;
            h.add(x);
        }
        SessionStats.FpsAdvice a = SessionStats.decideFps(h);
        assertNotNull(a);
        assertEquals(60, a.to);
    }

    @Test
    public void noScreenAdviceAtFullRefreshRate() {
        // Screen at 120 Hz and everything shown: nothing to say
        List<SessionStats.Session> h = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            SessionStats.Session x = hfr(115, 113);
            x.displayHz = 120;
            h.add(x);
        }
        assertNull(SessionStats.decideFps(h));
    }

    @Test
    public void histogramPercentile() {
        int[] hist = new int[241];
        assertEquals(-1f, SessionStats.histPercentile(hist, 0.9f), 0f);
        hist[60] = 50;   // menus
        hist[118] = 50;  // playing
        assertEquals(118f, SessionStats.histPercentile(hist, 0.9f), 0f);
        assertEquals(60f, SessionStats.histPercentile(hist, 0.5f), 0f);
    }
}
