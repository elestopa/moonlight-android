package com.limelight.lunimbo.net;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.limelight.lunimbo.net.NetCheck.Path;
import com.limelight.lunimbo.net.NetCheck.Verdict;

import org.junit.Test;

import java.util.Arrays;

public class NetCheckTest {
    /** 3 ms, except the given steps: late, or without an answer. */
    private static Path path(float late, int... steps) {
        float[] ms = new float[NetCheck.STEPS];
        Arrays.fill(ms, 3);
        for (int s : steps) {
            ms[s] = late;
        }
        return new Path(ms);
    }

    private static Path silent() {
        return new Path(NetCheck.noAnswers());
    }

    @Test
    public void steadyNetworkIsGoodWhateverTheRouterSays() {
        assertEquals(Verdict.GOOD, NetCheck.verdict(path(3), path(3)));
        assertEquals(Verdict.GOOD, NetCheck.verdict(silent(), path(3)));
        assertEquals(Verdict.GOOD, NetCheck.verdict(path(90, 10, 30, 50, 70), path(3)));
        // Twice in half a minute can be chance, and 20 ms more doesn't count
        assertEquals(Verdict.GOOD, NetCheck.verdict(path(3), path(90, 10, 30)));
        assertEquals(Verdict.GOOD, NetCheck.verdict(path(3), path(23, 10, 30, 50, 70)));
    }

    @Test
    public void delaysOnBothSidesAtOnceAreTheFirstStretch() {
        assertEquals(Verdict.BEFORE_ROUTER, NetCheck.verdict(path(90, 10, 31, 49, 70), path(120, 10, 30, 50, 70)));
        assertEquals(Verdict.BEFORE_ROUTER, NetCheck.verdict(path(Float.NaN, 10, 30, 50), path(Float.NaN, 10, 30, 50)));
    }

    @Test
    public void delaysOnlyToThePcAreBeyondTheRouter() {
        assertEquals(Verdict.AFTER_ROUTER, NetCheck.verdict(path(3), path(120, 10, 30, 50, 70)));
        // The router had its own, at other times
        assertEquals(Verdict.AFTER_ROUTER, NetCheck.verdict(path(90, 20, 100), path(120, 10, 30, 50, 70)));
    }

    @Test
    public void saysItDoesNotKnow() {
        assertEquals(Verdict.BOTH, NetCheck.verdict(path(90, 10, 30), path(120, 10, 30, 50, 70)));
        assertEquals(Verdict.ROUTER_UNKNOWN, NetCheck.verdict(silent(), path(120, 10, 30, 50, 70)));
        assertEquals(Verdict.NO_PC, NetCheck.verdict(path(3), silent()));
        // A router that leaves out one ping in three would match any delay
        int[] third = new int[NetCheck.STEPS / 3];
        for (int i = 0; i < third.length; i++) {
            third[i] = i * 3;
        }
        assertEquals(Verdict.ROUTER_UNKNOWN, NetCheck.verdict(path(Float.NaN, third), path(120, 10, 30, 50, 70)));
    }

    @Test
    public void aRouterThatAnswersPoorlyIsNotBlamed() {
        // One in ten, for its own reasons
        int[] tenth = new int[NetCheck.STEPS / 10];
        for (int i = 0; i < tenth.length; i++) {
            tenth[i] = i * 10;
        }
        assertEquals(Verdict.ROUTER_UNKNOWN, NetCheck.verdict(path(Float.NaN, tenth), path(120, 11, 31, 51)));
    }

    @Test
    public void oneLongPauseIsOneDelay() {
        assertEquals(1, path(Float.NaN, 10, 11, 12, 13, 14).delays);
        assertEquals(3, path(80, 0, 1, 40, 149).delays);
    }

    @Test
    public void readsPing() {
        float[] ms = NetCheck.noAnswers();
        assertTrue(NetCheck.readPing("64 bytes from 192.168.0.1: icmp_seq=1 ttl=64 time=2.35 ms", ms));
        assertTrue(NetCheck.readPing("64 bytes from 192.168.0.1: icmp_seq=150 ttl=64 time=41 ms", ms));
        assertEquals(2.35f, ms[0], 0.001f);
        assertEquals(41f, ms[149], 0.001f);
        assertFalse(NetCheck.readPing("64 bytes from 192.168.0.1: icmp_seq=151 ttl=64 time=2 ms", ms));
        assertFalse(NetCheck.readPing("From 192.168.0.5 icmp_seq=3 Destination Host Unreachable", ms));
        assertFalse(NetCheck.readPing("150 packets transmitted, 150 received, 0% packet loss, time 29801ms", ms));
        assertFalse(NetCheck.readPing("rtt min/avg/max/mdev = 1.2/2.3/9.1/0.8 ms", ms));
    }

    private static int[] steps(int from, int count) {
        int[] s = new int[count];
        for (int i = 0; i < count; i++) {
            s[i] = from + i;
        }
        return s;
    }

    @Test
    public void oneLongCutIsNotAGoodNetwork() {
        // 5 seconds without an answer, only once
        int[] cut = steps(40, 25);
        assertEquals(Verdict.BEFORE_ROUTER, NetCheck.verdict(path(Float.NaN, cut), path(Float.NaN, cut)));
        assertEquals(Verdict.AFTER_ROUTER, NetCheck.verdict(path(3), path(Float.NaN, cut)));
        assertEquals(Verdict.ROUTER_UNKNOWN, NetCheck.verdict(silent(), path(Float.NaN, cut)));
    }

    @Test
    public void oneLostPacketCanBeChance() {
        // The PC's side fills the second it waited for it
        assertEquals(Verdict.GOOD, NetCheck.verdict(path(3), path(Float.NaN, steps(40, 6))));
    }
}
