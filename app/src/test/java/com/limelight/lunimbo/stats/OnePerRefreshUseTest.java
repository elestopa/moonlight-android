package com.limelight.lunimbo.stats;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class OnePerRefreshUseTest {
    private static SessionStats.Session session(char kind) {
        SessionStats.Session s = new SessionStats.Session();
        s.pacing = "latency";
        if (kind == '1' || kind == '?') {
            s.onePerRefresh = true;
            s.onePerRefreshAddedMs = kind == '1' ? 2.1f : -1;
        } else if (kind == '0') {
            s.sharedRefreshPercent = 0;
        }
        return s;
    }

    /** 1: on, 0: off, ?: on but it couldn't act, -: off and it couldn't have acted. */
    private static String news(String sessions) {
        String state = "", all = "";
        for (char c : sessions.toCharArray()) {
            OnePerRefreshUse use = OnePerRefreshUse.after(state, session(c));
            state = use.state;
            all += use.news == null ? "." : "[" + use.news + "]";
        }
        return all;
    }

    @Test
    public void whoNeverTriesItSaysNothing() {
        assertEquals("......", news("000-?0"));
    }

    @Test
    public void keptIsSaidOnce() {
        assertEquals("..[first].[kept]....", news("001111111"));
    }

    @Test
    public void droppedIsSaidOnceAndTryingAgainStartsNothing() {
        assertEquals("[first]..[dropped].....", news("100011111"));
        assertEquals("[first].[kept]..[dropped_later]....", news("1110001111"));
    }

    @Test
    public void turningItOffToCompareIsNotDroppingIt() {
        assertEquals("[first]......[kept]", news("10010111"));
    }

    @Test
    public void sessionsWhereItCannotActDoNotCount() {
        assertEquals("[first].....[kept]", news("1--1?-1"));
    }

    @Test
    public void anUnreadableStateDoesNotBreakIt() {
        assertEquals(null, OnePerRefreshUse.after("trying:x:on", session('1')).news);
        assertEquals("first", OnePerRefreshUse.after("?", session('1')).news);
    }

    @Test
    public void itsSessionsGoApartFromLowestLatency() {
        assertEquals("latency-one", AnonymousStats.pacing(session('1')));
        assertEquals("latency-one", AnonymousStats.pacing(session('?')));
        assertEquals("latency", AnonymousStats.pacing(session('0')));
    }
}
