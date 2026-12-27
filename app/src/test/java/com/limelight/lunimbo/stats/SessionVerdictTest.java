package com.limelight.lunimbo.stats;

import static org.junit.Assert.*;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;

// Robolectric only for org.json, which the plain unit tests don't have
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33}, application = android.app.Application.class)
public class SessionVerdictTest {
    private static SessionStats.Session s(String pacing, int fps, float hz, float latency) {
        SessionStats.Session s = new SessionStats.Session();
        s.pacing = pacing;
        s.resolution = "1920x1080";
        s.fps = fps;
        s.codec = "HEVC";
        s.network = "wifi";
        s.latencyMs = latency;
        s.shownFps = fps;
        s.rxFps = fps;
        s.displayHz = hz;
        s.durationSec = s.flow.totalSec = 600;
        s.flow.movingSec = 500;
        s.flow.sentFps = s.flow.recentSentFps = s.flow.receivedFps = s.flow.shownFps = fps;
        s.flow.pauses = 0;
        return s;
    }

    private static List<SessionStats.Session> times(SessionStats.Session s, int n) {
        List<SessionStats.Session> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(s);
        return l;
    }

    private static boolean balanced(String pacing, int fps, float varMs, float lost, boolean lfr) {
        SessionStats.Session s = s(pacing, fps, 120, 9);
        s.rttVarMs = varMs;
        s.lostPercent = lost;
        s.lfr = lfr;
        return SessionVerdict.balancedWouldHelp(s);
    }

    @Test
    public void oneFramePerRefreshOnlyWhenItWouldShow() throws Exception {
        SessionStats.Session s = s("latency", 120, 120, 9);
        assertFalse(SessionVerdict.oneFramePerRefreshWouldHelp(s)); // Unknown
        s.sharedRefreshPercent = 7.5f;
        assertTrue(SessionVerdict.oneFramePerRefreshWouldHelp(s));
        assertEquals(7.5f, SessionStats.Session.fromJson(s.toJson()).sharedRefreshPercent, 0.01f);
        s.sharedRefreshPercent = 1;
        assertFalse(SessionVerdict.oneFramePerRefreshWouldHelp(s));
        s.sharedRefreshPercent = 7.5f;
        s.rttVarMs = 6.5f; // Balanced is for this
        assertFalse(SessionVerdict.oneFramePerRefreshWouldHelp(s));
        s.rttVarMs = 0;
        s.onePerRefresh = true;
        assertFalse(SessionVerdict.oneFramePerRefreshWouldHelp(s));
        s.onePerRefresh = false;
        s.pacing = "balanced";
        assertFalse(SessionVerdict.oneFramePerRefreshWouldHelp(s));
    }

    @Test
    public void unevenNetworkSuggestsBalanced() {
        // Poco X6 Pro at 120 fps: mobile data, someone else's Wi-Fi, and home
        assertTrue(balanced("latency", 120, 6.5f, 0, false));
        assertTrue(balanced("latency", 120, 59, 0, false));
        assertFalse(balanced("latency", 120, 0.4f, 0, false));
        // The same variation is less than half a frame at 60
        assertFalse(balanced("latency", 60, 6.5f, 0, false));
        assertFalse(balanced("balanced", 120, 59, 0, false));
        assertFalse(balanced("latency", 120, 59, 8, false));
        assertFalse(balanced("latency", 120, 59, 0, true));
        assertFalse(balanced("latency", 120, -1, 0, false));
    }

    @Test
    public void neverSuggestsGoingBackAndForth() {
        List<SessionStats.Session> h = new ArrayList<>();
        SessionStats.Session before = s("latency", 120, 120, 9);
        before.rttVarMs = 17;
        SessionStats.Session after = s("balanced", 120, 120, 30);
        after.rttVarMs = 17;
        h.add(before);
        h.add(after);
        h.add(after);
        assertNull(SessionStats.decide(h, "balanced", "latency"));
        // On a steady network the difference does count
        before.rttVarMs = after.rttVarMs = 0;
        assertNotNull(SessionStats.decide(h, "balanced", "latency"));
    }

    @Test
    public void highFpsOnlyHurtsWhereItWasMeasured() {
        assertTrue(SessionVerdict.highFpsHurts(s("balanced", 120, 60, 230), true));
        // Fire TV Stick 4K Max: 34 ms
        assertFalse(SessionVerdict.highFpsHurts(s("latency", 120, 60, 34), true));
        assertFalse(SessionVerdict.highFpsHurts(s("balanced", 120, 120, 230), true));
        assertFalse(SessionVerdict.highFpsHurts(s("balanced", 60, 60, 230), true));
        assertFalse(SessionVerdict.highFpsHurts(s("balanced", 120, 60, 230), false));
    }

    /** TCL (Realtek) at 1080p120 over cable: its decoder falls behind and the drops count as loss. */
    private static SessionStats.Session tcl(float lost) {
        SessionStats.Session s = s("balanced", 120, 60, 246.3f);
        s.network = "ethernet";
        s.decodeMs = 188;
        s.rttMs = s.rttMaxMs = 1;
        s.rttVarMs = 0;
        s.lostPercent = lost;
        s.flow.sentFps = s.flow.recentSentFps = 131;
        s.flow.receivedFps = 102;
        s.flow.shownFps = 60;
        s.flow.pauses = s.flow.pausesWithLoss = 5;
        return s;
    }

    @Test
    public void aDeviceThatCannotKeepUpIsNotTheNetwork() {
        for (float lost : new float[]{0, 21.97f, 25.8f}) {
            assertTrue(SessionVerdict.deviceOverloaded(tcl(lost)));
            assertTrue(SessionVerdict.highFpsHurts(tcl(lost), true));
            assertEquals(SessionDiagnosis.Cause.OVERLOADED, SessionDiagnosis.of(tcl(lost)));
        }
        // 4K60 that the decoder can't handle: also the device, though going to 60 fps isn't the way out
        SessionStats.Session s = tcl(12);
        s.fps = 60;
        assertEquals(SessionDiagnosis.Cause.OVERLOADED, SessionDiagnosis.of(s));
    }

    /** TCL at 1440p60, over cable. */
    private static SessionStats.Session tcl60(long when, float latency) {
        SessionStats.Session s = s("balanced", 60, 60, latency);
        s.resolution = "2560x1440";
        s.network = "ethernet";
        s.bitrateKbps = 51_000;
        s.lostPercent = latency > 100 ? 8 : 0; // What piles up is dropped in the end
        s.rttVarMs = 0;
        s.when = when;
        return s;
    }

    @Test
    public void oneBadStreamDoesNotProveThatTheDeviceCannot() {
        SessionStats.Session stuck = tcl60(9, 284);
        assertEquals(SessionDiagnosis.Cause.OVERLOADED, SessionDiagnosis.of(stuck));
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(stuck); // Itself
        assertFalse(SessionVerdict.keptUpBefore(h, stuck));
        h.add(0, tcl60(1, 67));
        assertTrue(SessionVerdict.keptUpBefore(h, stuck));
        // It falls behind more often than not
        h.add(1, tcl60(2, 284));
        assertTrue(SessionVerdict.keptUpBefore(h, stuck));
        h.add(2, tcl60(3, 284));
        assertFalse(SessionVerdict.keptUpBefore(h, stuck));
    }

    @Test
    public void onlyTheSameLoadProvesThatTheDeviceCan() {
        SessionStats.Session stuck = tcl60(9, 284);
        SessionStats.Session[] others = new SessionStats.Session[7];
        for (int i = 0; i < others.length; i++) others[i] = tcl60(1, 67);
        others[0].resolution = "1920x1080";
        others[1].codec = "H.264";
        others[2].bitrateKbps = 20_000;
        others[3].flow.receivedFps = 25; // The game never got to 60
        others[4].flow.movingSec = 30;
        others[5].lostPercent = 8;
        others[6].fps = 30;
        for (SessionStats.Session o : others) {
            assertFalse(SessionVerdict.keptUpBefore(times(o, 1), stuck));
        }
    }

    @Test
    public void hevcAt1080pNeedsMoreThan60FpsOnRealtek() {
        SessionStats.Session s = tcl(22);
        assertTrue(SessionVerdict.hevcBelow1440(s));
        s.resolution = "2560x1440";
        assertFalse(SessionVerdict.hevcBelow1440(s));
        s.resolution = "1920x1080";
        s.codec = "H.264";
        assertFalse(SessionVerdict.hevcBelow1440(s));
    }

    @Test
    public void aBadNetworkIsStillTheNetwork() {
        // Loss with the device keeping up, on a steady and on an uneven network
        SessionStats.Session s = tcl(25);
        s.fps = 60;
        s.latencyMs = 66;
        s.decodeMs = 13;
        assertEquals(SessionDiagnosis.Cause.NETWORK, SessionDiagnosis.of(s));
        s = tcl(25);
        s.latencyMs = 34;
        s.decodeMs = 9;
        s.rttVarMs = 40;
        assertEquals(SessionDiagnosis.Cause.NETWORK, SessionDiagnosis.of(s));
        assertFalse(SessionVerdict.highFpsHurts(s, true));
        // Frames that arrive in bunches also wait: with an uneven or unknown network, there is no telling which came first
        s = tcl(25);
        s.rttVarMs = 40;
        assertEquals(SessionDiagnosis.Cause.MIXED, SessionDiagnosis.of(s));
        assertFalse(SessionVerdict.highFpsHurts(s, true));
        s.rttVarMs = -1;
        assertEquals(SessionDiagnosis.Cause.MIXED, SessionDiagnosis.of(s));
    }

    @Test
    public void offers120OnlyOnASlowFireTv() {
        assertTrue(SessionVerdict.worthTrying120(times(s("latency", 60, 60, 61), 3), true));
        assertFalse(SessionVerdict.worthTrying120(times(s("latency", 60, 60, 61), 2), true));
        SessionStats.Session unseen = s("latency", 60, 60, 61);
        unseen.toScreen = 0;
        assertFalse(SessionVerdict.worthTrying120(times(unseen, 3), true));
        assertFalse(SessionVerdict.worthTrying120(times(s("latency", 60, 60, 30), 3), true));
        assertFalse(SessionVerdict.worthTrying120(times(s("latency", 60, 60, 61), 3), false));
        assertFalse(SessionVerdict.worthTrying120(times(s("latency", 120, 60, 61), 3), true));
        assertFalse(SessionVerdict.worthTrying120(new ArrayList<>(), true));
    }

    private static String enough(String resolution, int panelLines, int sessions) {
        SessionStats.Session s = s("balanced", 120, 120, 26);
        s.resolution = resolution;
        s.panelLines = panelLines;
        return SessionVerdict.enoughResolution(times(s, sessions));
    }

    @Test
    public void fourKOnASmallerScreen() {
        assertEquals("2560x1440", enough("3840x2160", 1220, 3));
        assertEquals("1920x1080", enough("3840x2160", 1080, 3));
        // 1440p would leave this tablet short, and TVs and external screens say nothing
        assertNull(enough("3840x2160", 1504, 3));
        assertNull(enough("3840x2160", 0, 3));
        assertNull(enough("2592x1220", 1220, 3));
        assertNull(enough("3840x2160", 1220, 2));
        assertNull(enough("native", 1220, 3));
    }

    private static SessionStats.Session lost(int mbps, float lost, boolean remote, long when) {
        SessionStats.Session s = s("balanced", 120, 120, 24);
        s.bitrateKbps = mbps * 1000;
        s.lostPercent = lost;
        s.remote = remote;
        s.when = when;
        return s;
    }

    private static int offered(SessionStats.Session... all) {
        return SessionVerdict.lowerBitrate(java.util.Arrays.asList(all), all[all.length - 1]);
    }

    @Test
    public void repeatedLossSuggestsLessBitrate() {
        // Poco X6 Pro on someone else's Wi-Fi
        assertEquals(21_000, offered(lost(57, 0.9f, true, 1), lost(57, 9.6f, true, 2), lost(36, 14.1f, true, 3)));
        assertEquals(10_000, offered(lost(15, 8, true, 1), lost(15, 8, true, 2)));
        // Once, or long ago
        assertEquals(0, offered(lost(57, 0.9f, true, 1), lost(57, 9.6f, true, 2)));
        assertEquals(0, offered(lost(57, 9.6f, true, 1), lost(57, 1, true, 2), lost(57, 1, true, 3), lost(57, 9, true, 4)));
        // The earlier one was at home
        assertEquals(0, offered(lost(57, 9.6f, false, 1), lost(57, 9.6f, true, 2)));
        // This one went well
        assertEquals(0, offered(lost(57, 9.6f, true, 1), lost(57, 9.6f, true, 2), lost(57, 1, true, 3)));
    }

    @Test
    public void noLessBitrateWhereItWouldNotHelp() {
        // Already lost as much at 30
        assertEquals(0, offered(lost(30, 12, true, 1), lost(57, 9.6f, true, 2), lost(57, 9.6f, true, 3)));
        // Nothing left to lower
        assertEquals(0, offered(lost(10, 12, true, 1), lost(10, 12, true, 2)));
        // The device drops them, not the network
        SessionStats.Session a = lost(57, 9.6f, true, 1), b = lost(57, 9.6f, true, 2);
        a.latencyMs = b.latencyMs = 240;
        a.rttVarMs = b.rttVarMs = 1;
        assertEquals(0, offered(a, b));
    }

    @Test
    public void shortStreamOutsideTheHistoryCounts() {
        List<SessionStats.Session> h = new ArrayList<>();
        h.add(lost(57, 9.6f, true, 1));
        assertEquals(34_000, SessionVerdict.lowerBitrate(h, lost(57, 22.6f, true, 2)));
    }

    @Test
    public void oneMessageADay() {
        long hour = 60L * 60 * 1000, now = 1_000 * hour;
        assertTrue(SessionVerdict.quietOver(0, now));
        assertFalse(SessionVerdict.quietOver(now - 2 * hour, now));
        assertTrue(SessionVerdict.quietOver(now - 21 * hour, now));
        // The clock was set back
        assertTrue(SessionVerdict.quietOver(now + hour, now));
    }

    @Test
    public void newNumbersSurviveTheHistory() throws Exception {
        SessionStats.Session s = s("latency", 120, 120, 9);
        s.rttVarMs = 6.5f;
        s.displayHzLow = 60;
        s.panelLines = 1220;
        s = SessionStats.Session.fromJson(s.toJson());
        assertEquals(6.5f, s.rttVarMs, 0.01f);
        assertEquals(1220, s.panelLines);
        String line = SessionStats.line(s);
        assertTrue(line, line.contains("screen 120 Hz (down to 60)"));
    }
}
