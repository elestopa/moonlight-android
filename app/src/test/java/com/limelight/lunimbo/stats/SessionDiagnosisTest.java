package com.limelight.lunimbo.stats;

import static org.junit.Assert.*;

import com.limelight.lunimbo.stats.SessionDiagnosis.Cause;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

// Robolectric only for org.json, which the plain unit tests don't have
@RunWith(RobolectricTestRunner.class)
@Config(sdk = {33}, application = android.app.Application.class)
public class SessionDiagnosisTest {
    /** A stream of 120 fps with everything right. */
    private static SessionStats.Session good(int seconds) {
        SessionStats.Session s = new SessionStats.Session();
        s.pacing = "balanced";
        s.resolution = "2560x1440";
        s.fps = 120;
        s.network = "wifi";
        s.latencyMs = 18;
        s.decodeMs = 8;
        s.displayHz = 120;
        s.durationSec = s.flow.totalSec = s.flow.movingSec = seconds;
        s.flow.sentFps = s.flow.recentSentFps = s.flow.receivedFps = s.flow.shownFps = 118;
        s.flow.pauses = 0;
        return s;
    }

    private static Cause sent(int seconds, int fps, int last30, int pauses, int withLoss, float lost) {
        SessionStats.Session s = good(seconds);
        s.flow.sentFps = s.flow.receivedFps = s.flow.shownFps = fps;
        s.flow.recentSentFps = last30;
        s.flow.pauses = pauses;
        s.flow.pausesWithLoss = withLoss;
        s.lostPercent = lost;
        return SessionDiagnosis.of(s);
    }

    @Test
    public void cutsAreTheNetworkEvenWithLittleLost() {
        // The shape of real streams away from home: under 2 % lost, and a stop every few seconds
        assertEquals(Cause.NETWORK, sent(1880, 96, 92, 92, 47, 0.8f));
        assertEquals(Cause.NETWORK, sent(490, 102, 100, 17, 11, 0.6f));
        assertEquals(Cause.NETWORK, sent(330, 99, 95, 138, 57, 6.7f));
        // A try of 20 seconds is enough
        assertEquals(Cause.NETWORK, sent(20, 118, 118, 4, 3, 1));
    }

    @Test
    public void aFewCutsInALongStreamAreNotAFault() {
        assertEquals(Cause.GOOD, sent(7200, 118, 118, 3, 3, 0));
        assertEquals(Cause.GOOD, sent(7200, 118, 118, 6, 0, 0));
        assertEquals(Cause.NETWORK, sent(360, 118, 118, 3, 3, 0));
    }

    @Test
    public void fewFpsFromThePc() {
        assertEquals(Cause.PC, sent(900, 74, 97, 20, 1, 0));
        assertEquals(Cause.PC, sent(90, 37, 36, 2, 0, 0));
        assertEquals(Cause.ALMOST, sent(90, 100, 100, 0, 0, 0));
    }

    @Test
    public void pausesWithoutLossAreNotBlamedOnAnyone() {
        assertEquals(Cause.UNCLEAR, sent(80, 117, 79, 4, 0, 0));
        assertEquals(Cause.UNCLEAR, sent(68, 104, 103, 5, 0, 0.1f));
    }

    @Test
    public void pausesAreBlamedOnWhoeverHadMostOfThem() {
        assertEquals(Cause.PC_PAUSES, pauses(11, 1, 9));
        assertEquals(Cause.LATE_NETWORK, pauses(11, 1, 1));
        // The TCL of report R983HA: half and half
        assertEquals(Cause.UNCLEAR, pauses(11, 1, 5));
        // Old hosts don't tell
        assertEquals(Cause.UNCLEAR, pauses(11, 1, -1));
        assertTrue(SessionDiagnosis.isFault(Cause.PC_PAUSES));
        assertTrue(SessionDiagnosis.isFault(Cause.LATE_NETWORK));
    }

    private static Cause pauses(int all, int withLoss, int fromPc) {
        SessionStats.Session s = good(426);
        s.flow.pauses = all;
        s.flow.pausesWithLoss = withLoss;
        s.flow.pausesFromPc = fromPc;
        return SessionDiagnosis.of(s);
    }

    @Test
    public void lossOnASlowDeviceIsOnlyTheDeviceIfTheNetworkIsSteady() {
        SessionStats.Session s = good(60);
        s.lostPercent = 5;
        s.latencyMs = 130;
        s.rttVarMs = 0;
        assertEquals(Cause.OVERLOADED, SessionDiagnosis.of(s));
        s.rttVarMs = 20;
        assertEquals(Cause.MIXED, SessionDiagnosis.of(s));
        // Unknown
        s.rttVarMs = -1;
        assertEquals(Cause.MIXED, SessionDiagnosis.of(s));
        s.latencyMs = 30;
        assertEquals(Cause.NETWORK, SessionDiagnosis.of(s));
    }

    @Test
    public void unevenNetworkOnlyWhereBalancedHelps() {
        SessionStats.Session s = good(60);
        s.rttVarMs = 7;
        assertEquals(Cause.GOOD, SessionDiagnosis.of(s));
        s.pacing = "latency";
        assertEquals(Cause.UNEVEN_NETWORK, SessionDiagnosis.of(s));
    }

    @Test
    public void sixtyHzTvAt120FpsIsNotAFaultIfTheDelayIsFine() {
        // A system that counts only the frames that come out
        SessionStats.Session s = good(60);
        s.displayHz = 60;
        s.flow.shownFps = 60;
        s.latencyMs = 35;
        assertEquals(Cause.GOOD, SessionDiagnosis.of(s));
        // It drops more than the screen needs to
        s.flow.shownFps = 40;
        assertEquals(Cause.SCREEN, SessionDiagnosis.of(s));
        // The frames pile up
        s.flow.shownFps = 60;
        s.latencyMs = 230;
        assertEquals(Cause.SCREEN, SessionDiagnosis.of(s));
        s.rttVarMs = 0;
        assertEquals(Cause.OVERLOADED, SessionDiagnosis.of(s));
        // A phone left at 60 Hz: its screen may go up to 120
        s.latencyMs = 11;
        s.panelLines = 1220;
        assertEquals(Cause.SCREEN, SessionDiagnosis.of(s));
    }

    @Test
    public void sixtyFpsIsOnlySuggestedForAGameThatStaysThere() {
        // A game capped at 60 with 120 requested, on a phone at 120 Hz
        SessionStats.Session s = good(60);
        s.panelLines = 1220;
        s.flow.sentFps = 60;
        assertTrue(SessionVerdict.worthTrying60(s));
        s.flow.sentFps = 80;
        assertFalse(SessionVerdict.worthTrying60(s));
        // A 60 Hz TV where 120 may lower the delay, also if the game gives fewer than 60
        s.panelLines = 0;
        s.displayHz = 60;
        s.latencyMs = 35;
        s.flow.sentFps = s.flow.shownFps = 45;
        assertFalse(SessionVerdict.worthTrying60(s));
        s.latencyMs = 230;
        assertTrue(SessionVerdict.worthTrying60(s));
        s.fps = 60;
        assertFalse(SessionVerdict.worthTrying60(s));
    }

    @Test
    public void stretchesOfFewFpsAreNotAPcThatCannotKeepUp() {
        // A game at 60 that at times fell to about 20: the average was 48, the median stays at 60
        SessionStats.Session s = good(300);
        s.fps = 60;
        s.flow.sentFps = s.flow.recentSentFps = s.flow.receivedFps = s.flow.shownFps = s.flow.sentHighFps = 60;
        s.flow.receivedLowFps = 21;
        assertEquals(Cause.DIPS, SessionDiagnosis.of(s));
        assertFalse(SessionDiagnosis.isFault(Cause.DIPS));
        s.flow.receivedLowFps = 55;
        assertEquals(Cause.GOOD, SessionDiagnosis.of(s));
        // Most of the time at 20: the PC did send that, but it could do more
        s.flow.sentFps = s.flow.recentSentFps = s.flow.receivedFps = s.flow.shownFps = 21;
        assertEquals(Cause.PC, SessionDiagnosis.of(s));
        assertTrue(SessionDiagnosis.pcSendsMoreAtTimes(s));
        s.flow.sentHighFps = 23;
        assertFalse(SessionDiagnosis.pcSendsMoreAtTimes(s));
    }

    /** Opened from the desktop, loading and settings first, and then the game itself. */
    private static SessionStats.Session preparedThenPlayed() {
        SessionStats.Session s = good(240);
        s.flow.sentFps = s.flow.receivedFps = s.flow.shownFps = 58;
        s.flow.receivedLowFps = 22;
        s.flow.sentHighFps = s.flow.recentSentFps = 94;
        return s;
    }

    @Test
    public void gettingTheGameReadyIsNotAPcThatFallsShort() {
        SessionStats.Session s = preparedThenPlayed();
        assertEquals(Cause.ENDED_WELL, SessionDiagnosis.of(s));
        assertFalse(SessionDiagnosis.isFault(Cause.ENDED_WELL));
        // Still too few at the end
        s.flow.recentSentFps = 80;
        assertEquals(Cause.PC, SessionDiagnosis.of(s));
        // Half an hour, of which only the last 30 seconds are known to be good: a menu while leaving
        s = preparedThenPlayed();
        s.durationSec = s.flow.totalSec = s.flow.movingSec = 1800;
        assertEquals(Cause.PC, SessionDiagnosis.of(s));
    }

    @Test
    public void aGoodEndingDoesNotHideOtherFaults() {
        SessionStats.Session s = preparedThenPlayed();
        s.lostPercent = 6;
        assertEquals(Cause.NETWORK, SessionDiagnosis.of(s));
        s = preparedThenPlayed();
        s.flow.pauses = s.flow.pausesWithLoss = 9;
        assertEquals(Cause.NETWORK, SessionDiagnosis.of(s));
        s = preparedThenPlayed();
        s.flow.shownFps = 35;
        assertEquals(Cause.DEVICE, SessionDiagnosis.of(s));
        s = preparedThenPlayed();
        s.flow.pauses = 9;
        assertEquals(Cause.UNCLEAR, SessionDiagnosis.of(s));
    }

    @Test
    public void aMedianOf60DoesNotHideAGameThatGoesHigher() {
        // Loading and slow stretches first, then the game at about 85 with 120 requested
        SessionStats.Session s = good(240);
        s.panelLines = 1220;
        s.flow.sentFps = s.flow.receivedFps = s.flow.shownFps = 60;
        s.flow.sentHighFps = 86;
        s.flow.recentSentFps = 58; // ended in a menu
        assertEquals(Cause.PC, SessionDiagnosis.of(s));
        assertTrue(SessionDiagnosis.pcSendsMoreAtTimes(s));
        assertFalse(SessionVerdict.worthTrying60(s));
        // Really capped at 60, with the odd second above it
        s.flow.sentHighFps = s.flow.recentSentFps = 61;
        assertFalse(SessionDiagnosis.pcSendsMoreAtTimes(s));
        assertTrue(SessionVerdict.worthTrying60(s));
        // Saved by a version that didn't keep the best stretches
        s.flow.sentHighFps = -1;
        assertFalse(SessionDiagnosis.pcSendsMoreAtTimes(s));
        assertTrue(SessionVerdict.worthTrying60(s));
    }

    @Test
    public void aNormalTvIsNotSlow() {
        SessionStats.Session s = good(60);
        s.latencyMs = 78;
        assertEquals(Cause.GOOD, SessionDiagnosis.of(s));
        s.latencyMs = 105;
        assertEquals(Cause.SLOW, SessionDiagnosis.of(s));
    }

    @Test
    public void onlyClearFaultsSkipTheDailyLimit() {
        for (Cause c : Cause.values()) {
            if (SessionDiagnosis.isClearFault(c)) {
                assertTrue(SessionDiagnosis.isFault(c));
            }
        }
        assertTrue(SessionDiagnosis.isClearFault(Cause.OVERLOADED));
        assertTrue(SessionDiagnosis.isClearFault(Cause.NETWORK));
        // Often on purpose, or nobody knows why
        assertFalse(SessionDiagnosis.isClearFault(Cause.PC));
        assertFalse(SessionDiagnosis.isClearFault(Cause.UNCLEAR));
    }

    @Test
    public void someoneWhoGivesUpSoon() {
        // Under 10 seconds nobody is blamed, however bad it looked
        assertEquals(Cause.TOO_SHORT, sent(9, 40, 40, 9, 9, 20));
        // From there a network that loses plenty and stops, even if the picture hardly moved...
        SessionStats.Session s = good(15);
        s.flow.movingSec = 5;
        s.flow.sentFps = s.flow.recentSentFps = s.flow.receivedFps = s.flow.shownFps = -1;
        assertEquals(Cause.TOO_SHORT, SessionDiagnosis.of(s));
        s.flow.pauses = s.flow.pausesWithLoss = 4;
        assertEquals(Cause.TOO_SHORT, SessionDiagnosis.of(s));
        s.lostPercent = 12;
        assertEquals(Cause.NETWORK, SessionDiagnosis.of(s));
        // ...unless this device is slow as well
        s.latencyMs = 230;
        assertEquals(Cause.MIXED, SessionDiagnosis.of(s));
        // The PC, only after half a minute
        assertEquals(Cause.EARLY, sent(20, 40, 40, 0, 0, 0));
        assertEquals(Cause.PC, sent(30, 40, 40, 0, 0, 0));
        assertEquals(Cause.GOOD, sent(20, 118, 118, 0, 0, 0));
        assertEquals(Cause.NETWORK, sent(20, 40, 40, 5, 5, 6));
    }

    @Test
    public void staysQuietWhenThereIsNothingToFix() {
        for (Cause c : new Cause[]{Cause.TOO_SHORT, Cause.EARLY, Cause.ALMOST, Cause.SLOW, Cause.GOOD}) {
            assertFalse(SessionDiagnosis.isFault(c));
        }
        assertEquals(Cause.TOO_SHORT, SessionDiagnosis.of(new SessionStats.Session()));
        assertTrue(SessionDiagnosis.isFault(Cause.UNCLEAR));
    }

    @Test
    public void theLastStreamIsKeptWithWhatTheDiagnosisNeeds() throws Exception {
        SessionStats.Session s = good(20);
        s.flow.pauses = 5;
        s.flow.pausesWithLoss = 4;
        s.flow.longestPauseMs = 400;
        s.lostPercent = 2;
        s = SessionStats.Session.fromJson(s.toJson());
        assertEquals(Cause.NETWORK, SessionDiagnosis.of(s));
        assertEquals(400, s.flow.longestPauseMs);
    }

    @Test
    public void neverAgainAtThatFrameRate() {
        assertFalse(SessionStats.snoozeOver(java.util.Collections.nCopies(20, good(60)), SessionStats.SNOOZE_FOREVER));
    }

    @Test
    public void saysIfThePictureKeptStoppingOnTheWay() {
        SessionStats.Session s = good(600);
        assertFalse(SessionDiagnosis.stopsOnTheWay(s));
        // The averages of a moto e15: many pauses, hardly any with lost frames or from the PC
        s.pacing = "latency";
        s.rttVarMs = 7;
        s.flow.pauses = 114;
        s.flow.pausesWithLoss = 4;
        s.flow.pausesFromPc = 6;
        assertEquals(Cause.UNEVEN_NETWORK, SessionDiagnosis.of(s));
        assertTrue(SessionDiagnosis.stopsOnTheWay(s));
        s.flow.pausesFromPc = 100;
        assertFalse(SessionDiagnosis.stopsOnTheWay(s));
    }

    /** Report RMQ6Y7: the restarts lost frames and stopped the picture, and the network got the blame. */
    @Test
    public void aDecoderThatKeepsHangingIsNotTheNetwork() throws Exception {
        SessionStats.Session s = good(46);
        s.fps = 60;
        s.flow.sentFps = s.flow.receivedFps = 60;
        s.flow.shownFps = 0;
        s.flow.pauses = s.flow.pausesWithLoss = 4;
        s.lostPercent = 1.35f;
        assertEquals(Cause.NETWORK, SessionDiagnosis.of(s));
        s.hangs = 4;
        assertEquals(Cause.HANGS, SessionDiagnosis.of(s));
        assertTrue(SessionDiagnosis.isClearFault(Cause.HANGS));
        assertTrue(SessionDiagnosis.isFault(Cause.HANGS));
        assertEquals(4, SessionStats.Session.fromJson(s.toJson()).hangs);
    }
}
