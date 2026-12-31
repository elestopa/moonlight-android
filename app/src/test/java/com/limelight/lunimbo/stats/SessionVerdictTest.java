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
    public void offers120OnlyOnASlowTv() {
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

    @Test
    public void offers120OnA120HzOutputOnlyWhenAllWentWell() {
        SessionStats.Session s = s("latency", 60, 60, 25);
        s.decodeMs = 8;
        assertTrue(SessionVerdict.worthTrying120Output(s));
        s.decodeMs = 24;
        assertFalse(SessionVerdict.worthTrying120Output(s));
        s.decodeMs = 8;
        s.lostPercent = 5;
        assertFalse(SessionVerdict.worthTrying120Output(s));
        s.lostPercent = 0;
        // The PC doesn't even reach 60
        s.flow.receivedFps = 45;
        assertFalse(SessionVerdict.worthTrying120Output(s));
        s.flow.receivedFps = 60;
        s.fps = 120;
        assertFalse(SessionVerdict.worthTrying120Output(s));
    }

    @Test
    public void above1080IsToldThatItLosesSharpness() {
        SessionStats.Session s = s("latency", 60, 60, 60);
        assertFalse(SessionVerdict.above1080(s));
        s.resolution = "3840x2160";
        assertTrue(SessionVerdict.above1080(s));
    }

    @Test
    public void offers4kOnlyAtHomeAndBelowIt() {
        SessionStats.Session s = s("latency", 60, 60, 25);
        s.decodeMs = 8;
        assertTrue(SessionVerdict.worthTrying4k(s));
        s.resolution = "3840x2160";
        assertFalse(SessionVerdict.worthTrying4k(s));
        s.resolution = "2560x1440";
        assertTrue(SessionVerdict.worthTrying4k(s));
        s.remote = true;
        assertFalse(SessionVerdict.worthTrying4k(s));
        s.remote = false;
        s.lostPercent = 5;
        assertFalse(SessionVerdict.worthTrying4k(s));
    }

    private static List<SessionStats.Session> decoding(int fps, int... ms) {
        List<SessionStats.Session> l = new ArrayList<>();
        for (int decode : ms) {
            SessionStats.Session s = s("latency", fps, fps, decode + 20);
            s.decodeMs = decode;
            l.add(s);
        }
        return l;
    }

    @Test
    public void slowDecoderIsWorthMeasuring() {
        // An Amlogic box at 60 fps
        assertEquals(24, SessionVerdict.slowDecoderMs(decoding(60, 23, 24, 25)));
        assertEquals(0, SessionVerdict.slowDecoderMs(decoding(60, 24, 24)));
        // One bad stream doesn't count, nor what is normal on a Realtek TCL and a phone at 120
        assertEquals(0, SessionVerdict.slowDecoderMs(decoding(60, 13, 60, 13)));
        assertEquals(0, SessionVerdict.slowDecoderMs(decoding(60, 13, 13, 24, 24)));
        assertEquals(0, SessionVerdict.slowDecoderMs(decoding(120, 7, 7, 7)));
        // The same time is fine at 30
        assertEquals(0, SessionVerdict.slowDecoderMs(decoding(30, 24, 24, 24)));
        assertEquals(0, SessionVerdict.slowDecoderMs(new ArrayList<>()));
    }

    @Test
    public void slowDecoderOnlyWithTheSameSettingsAndASteadyNetwork() {
        List<SessionStats.Session> h = decoding(60, 24, 24, 24);
        h.get(0).codec = "H264";
        assertEquals(0, SessionVerdict.slowDecoderMs(h));
        h = decoding(60, 24, 24, 24);
        h.get(1).rttVarMs = 15;
        assertEquals(0, SessionVerdict.slowDecoderMs(h));
        h = decoding(60, 24, 24, 24);
        h.get(1).flow.movingSec = 1;
        assertEquals(0, SessionVerdict.slowDecoderMs(h));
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

    /** A TV that only tells which frames it showed while something is drawn over the video. */
    private static SessionStats.Session untold(int fps, float latency, int decode) {
        SessionStats.Session s = s("balanced", fps, 60, latency);
        s.toScreen = 1;
        s.shownFps = -1;
        s.flow.shownFps = 0;
        s.rttVarMs = 0;
        s.lostPercent = 8;
        s.decodeMs = decode;
        return s;
    }

    @Test
    public void theDelayOfAFewFramesDoesNotBlameTheDevice() {
        SessionStats.Session s = untold(60, 284, 13);
        assertFalse(SessionVerdict.deviceOverloaded(s));
        assertEquals(SessionDiagnosis.Cause.NETWORK, SessionDiagnosis.of(s));
        s.lostPercent = 0;
        s.flow.sentHighFps = s.flow.receivedLowFps = 60;
        assertEquals(SessionDiagnosis.Cause.GOOD, SessionDiagnosis.of(s));
        assertFalse(SessionVerdict.highFpsHurts(untold(120, 230, 13), true));
        // The same with every frame told
        s.flow.shownFps = 60;
        assertEquals(SessionDiagnosis.Cause.SLOW, SessionDiagnosis.of(s));
        s.lostPercent = 8;
        assertTrue(SessionVerdict.deviceOverloaded(s));
    }

    @Test
    public void theDecodeTimeStillTellsWhenAndroidDoesNot() {
        // The other way round: the few frames told were fine and the decoder was full
        SessionStats.Session s = untold(60, 45, 420);
        assertTrue(SessionVerdict.deviceOverloaded(s));
        assertEquals(420, SessionVerdict.deviceDelayMs(s), 0);
        assertEquals(SessionDiagnosis.Cause.OVERLOADED, SessionDiagnosis.of(s));
    }

    @Test
    public void framePacingIsNotComparedWithTheDelayOfAFewFrames() {
        List<SessionStats.Session> h = new ArrayList<>(times(s("latency", 60, 60, 39), 2));
        h.addAll(times(s("balanced", 60, 60, 66), 2));
        assertNotNull(SessionStats.decide(h, "balanced", "balanced"));
        for (SessionStats.Session s : h) {
            s.toScreen = 1;
            s.flow.shownFps = 0;
        }
        assertNull(SessionStats.decide(h, "balanced", "balanced"));
    }

    @Test
    public void balancedForTheFewFramesThatLowestLatencyDoesNotShow() {
        // TCL at 1440p60, nothing lost: 56 of 60 shown
        SessionStats.Session s = s("latency", 60, 60, 39);
        s.toScreen = 1;
        s.flow.shownFps = 56;
        assertTrue(SessionVerdict.balancedWouldShowMore(s));
        s.flow.shownFps = 59;
        assertFalse(SessionVerdict.balancedWouldShowMore(s));
        s.flow.shownFps = 0; // Unknown
        assertFalse(SessionVerdict.balancedWouldShowMore(s));
        s.flow.shownFps = 56;
        s.pacing = "balanced";
        assertFalse(SessionVerdict.balancedWouldShowMore(s));
        s.pacing = "latency";
        s.toScreen = 0; // It counts the frames handed over, not the ones shown
        assertFalse(SessionVerdict.balancedWouldShowMore(s));
        s.toScreen = 1;
        s.flow.receivedFps = 50; // They didn't arrive
        s.flow.shownFps = 46;
        assertFalse(SessionVerdict.balancedWouldShowMore(s));
        // More fps than the screen has
        s.fps = s.flow.receivedFps = 120;
        s.flow.shownFps = 60;
        assertFalse(SessionVerdict.balancedWouldShowMore(s));
    }

    @Test
    public void frameGenerationOnlyWhereHighFpsWereFaster() {
        java.util.List<SessionStats.Session> history = new java.util.ArrayList<>();
        for (int i = 0; i < 6; i++) {
            history.add(at(i < 3 ? 120 : 60, i < 3 ? 34 : 60));
        }
        SessionStats.Session s = at(120, 34);
        s.flow.sentFps = 75;
        float[] ms = SessionVerdict.highFpsGain(history, s);
        org.junit.Assert.assertNotNull(ms);
        org.junit.Assert.assertEquals(34, ms[0], 0);
        org.junit.Assert.assertEquals(60, ms[1], 0);
        s.flow.sentFps = 40; // Not even with twice as many
        org.junit.Assert.assertNull(SessionVerdict.highFpsGain(history, s));
        s.flow.sentFps = 75;
        org.junit.Assert.assertNull(SessionVerdict.highFpsGain(history.subList(0, 4), s));
        for (SessionStats.Session o : history) {
            o.latencyMs = 40;
        }
        org.junit.Assert.assertNull(SessionVerdict.highFpsGain(history, s));
    }

    private static SessionStats.Session at(int fps, float latencyMs) {
        SessionStats.Session s = new SessionStats.Session();
        s.resolution = "1920x1080";
        s.codec = "HEVC";
        s.pacing = "latency";
        s.fps = fps;
        s.latencyMs = latencyMs;
        s.toScreen = 1;
        s.flow.shownFps = 60;
        return s;
    }
}
