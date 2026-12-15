package com.limelight.preferences;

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
}
