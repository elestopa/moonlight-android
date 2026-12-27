package com.limelight.lunimbo.setup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

public class OptimizedPresetsTest {
    private static OptimizedPresets.Device device(String res, String codec, String pacing, int kbps) {
        OptimizedPresets.Device d = new OptimizedPresets.Device();
        d.resolution = res;
        d.fps = "60";
        d.codec = codec;
        d.pacing = pacing;
        d.bitrateKbps = kbps;
        d.maxBitrateKbps = 40000;
        return d;
    }

    private static List<OptimizedPresets.Kind> kinds(List<OptimizedPresets.Preset> presets) {
        List<OptimizedPresets.Kind> kinds = new ArrayList<>();
        for (OptimizedPresets.Preset p : presets) {
            kinds.add(p.kind);
        }
        return kinds;
    }

    @Test
    public void realtekNeverGetsHevcAt1080p() {
        OptimizedPresets.Device d = device("2560x1440", OptimizedPresets.HEVC, OptimizedPresets.PACING_BALANCED, 30000);
        d.realtekTv = true;
        d.plays4k = true;
        List<OptimizedPresets.Preset> presets = OptimizedPresets.forDevice(d);
        assertEquals(4, presets.size());
        for (OptimizedPresets.Preset p : presets) {
            assertFalse(p.kind.toString(), OptimizedPresets.HEVC.equals(p.codec) && OptimizedPresets.RES_1080P.equals(p.resolution));
        }
    }

    @Test
    public void offersTheOtherSideOfTheRecommendedPacing() {
        assertTrue(kinds(OptimizedPresets.forDevice(device("1920x1080", OptimizedPresets.HEVC,
                OptimizedPresets.PACING_LATENCY, 20000))).contains(OptimizedPresets.Kind.SMOOTHER));
        assertTrue(kinds(OptimizedPresets.forDevice(device("1920x1080", OptimizedPresets.HEVC,
                OptimizedPresets.PACING_BALANCED, 20000))).contains(OptimizedPresets.Kind.LESS_DELAY));
    }

    @Test
    public void oneFramePerRefreshIsOfferedButNeverTheDefault() {
        OptimizedPresets.Device d = device("2592x1220", "forceav1", OptimizedPresets.PACING_LATENCY, 47000);
        d.fps = "120";
        for (OptimizedPresets.Preset p : OptimizedPresets.forDevice(d)) {
            assertEquals(null, p.onePerRefresh); // it can't act here
        }
        d.onePerRefresh = true;
        List<OptimizedPresets.Preset> presets = OptimizedPresets.forDevice(d);
        assertEquals(OptimizedPresets.Kind.RECOMMENDED, presets.get(0).kind);
        assertEquals(Boolean.FALSE, presets.get(0).onePerRefresh);
        assertEquals(OptimizedPresets.Kind.ONE_PER_REFRESH, presets.get(1).kind);
        assertEquals(Boolean.TRUE, presets.get(1).onePerRefresh);
        assertEquals(presets.get(0).fps, presets.get(1).fps);
        assertEquals(presets.get(0).pacing, presets.get(1).pacing);
    }

    @Test
    public void fourKOnlyWhereItPlaysAndWithinTheLimit() {
        OptimizedPresets.Device d = device("1920x1080", OptimizedPresets.HEVC, OptimizedPresets.PACING_LATENCY, 20000);
        assertFalse(kinds(OptimizedPresets.forDevice(d)).contains(OptimizedPresets.Kind.SHARPER));
        d.plays4k = true;
        d.maxBitrateKbps = 35000;
        for (OptimizedPresets.Preset p : OptimizedPresets.forDevice(d)) {
            if (p.kind == OptimizedPresets.Kind.SHARPER) {
                assertEquals(35000, p.bitrateKbps);
                return;
            }
        }
        throw new AssertionError("no 4K preset");
    }

    @Test
    public void fireTv4kMaxGetsAll4kAt35WithLowestLatency() {
        // Fire TV 4K Max: Diana recommends 1080p60 HEVC with lowest latency, capped at 35 Mbps
        OptimizedPresets.Device d = device("1920x1080", OptimizedPresets.HEVC, OptimizedPresets.PACING_LATENCY, 20000);
        d.plays4k = true;
        d.maxBitrateKbps = 35000;
        List<OptimizedPresets.Preset> presets = OptimizedPresets.forDevice(d);
        assertEquals(4, presets.size());
        assertTrue(kinds(presets).contains(OptimizedPresets.Kind.SMOOTHER));
        assertFalse(kinds(presets).contains(OptimizedPresets.Kind.LESS_DELAY));
        for (OptimizedPresets.Preset p : presets) {
            if (p.kind == OptimizedPresets.Kind.SHARPER) {
                assertEquals(OptimizedPresets.RES_4K, p.resolution);
                assertEquals(OptimizedPresets.HEVC, p.codec);
                assertEquals(OptimizedPresets.PACING_LATENCY, p.pacing);
                assertEquals(35000, p.bitrateKbps);
            }
        }
    }

    @Test
    public void highFpsOnlyWhenTheTvTakes120AndNeverAsRecommended() {
        OptimizedPresets.Device d = device("1920x1080", OptimizedPresets.HEVC, OptimizedPresets.PACING_LATENCY, 20000);
        d.maxBitrateKbps = 35000;
        d.highFpsBitrateKbps = 28000;
        assertFalse(kinds(OptimizedPresets.forDevice(d)).contains(OptimizedPresets.Kind.HIGH_FPS));
        d.plays1080p120 = true;
        List<OptimizedPresets.Preset> presets = OptimizedPresets.forDevice(d);
        assertEquals(OptimizedPresets.Kind.RECOMMENDED, presets.get(0).kind);
        assertEquals("60", presets.get(0).fps);
        boolean found = false;
        for (OptimizedPresets.Preset p : presets) {
            if (p.kind == OptimizedPresets.Kind.HIGH_FPS) {
                found = true;
                assertEquals("120", p.fps);
                assertEquals(OptimizedPresets.RES_1080P, p.resolution);
                assertEquals(OptimizedPresets.HEVC, p.codec);
                assertEquals(OptimizedPresets.PACING_LATENCY, p.pacing);
                assertEquals(28000, p.bitrateKbps);
            }
        }
        assertTrue(found);
        d.highFpsBitrateKbps = 50000;
        for (OptimizedPresets.Preset p : OptimizedPresets.forDevice(d)) {
            if (p.kind == OptimizedPresets.Kind.HIGH_FPS) {
                assertEquals(35000, p.bitrateKbps);
            }
        }
    }
}
