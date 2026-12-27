package com.limelight.lunimbo.setup;

import java.util.ArrayList;
import java.util.List;

/**
 * Ready-made settings to pick from, built for what this device can do. Nothing here is applied
 * until the user chooses one ({@link OptimizedPresetsDialog}). No Android classes, so it can be
 * tested on the PC.
 *
 * The numbers come from measurements on real devices:
 * - TCL TV, Realtek RTD6748: HEVC at 1080p smears colours whatever the decoder options, HEVC at
 *   1440p is clean and reaches the screen in ~60 ms. So no preset uses HEVC below 1440p there.
 * - Fire TV Stick 4K Max: Balanced 103-112 ms, lowest latency 50-69 ms.
 * - Fire TV at 120 fps (HIGH_FPS): not measured yet. Only offered when the TV reports a 1080p mode
 *   at 120 Hz and the decoder says it handles HEVC 1080p120; never the default.
 */
public final class OptimizedPresets {
    enum Kind { RECOMMENDED, LESS_DELAY, SMOOTHER, SHARPER, HIGH_FPS, WEAK_NETWORK }

    static final String PACING_BALANCED = "balanced";
    public static final String PACING_LATENCY = "latency";
    static final String H264 = "neverh265";
    public static final String HEVC = "forceh265";
    public static final String RES_1080P = "1920x1080";
    static final String RES_4K = "3840x2160";

    /** What the device can do and what Diana already recommends for it. */
    static final class Device {
        String resolution;
        String fps;
        String codec;
        String pacing;
        int bitrateKbps;
        boolean realtekTv;
        boolean plays4k;
        int maxBitrateKbps;
        /** Fire TV whose TV has a 1080p 120 Hz mode and whose decoder takes HEVC 1080p120. */
        boolean plays1080p120;
        /** Bitrate for 1080p120, already capped for the device. */
        int highFpsBitrateKbps;
        /** Whether "One frame per refresh" is recommended with resolution, fps and pacing above. */
        boolean onePerRefresh;
    }

    static final class Preset {
        final Kind kind;
        final String resolution;
        final String fps;
        final String codec;
        final String pacing;
        final int bitrateKbps;
        /** "One frame per refresh" on or off; null leaves it as the user has it. */
        final Boolean onePerRefresh;

        Preset(Kind kind, String resolution, String fps, String codec, String pacing, int bitrateKbps,
               Boolean onePerRefresh) {
            this.kind = kind;
            this.resolution = resolution;
            this.fps = fps;
            this.codec = codec;
            this.pacing = pacing;
            this.bitrateKbps = bitrateKbps;
            this.onePerRefresh = onePerRefresh;
        }
    }

    private OptimizedPresets() {}

    static List<Preset> forDevice(Device d) {
        List<Preset> list = new ArrayList<>();
        // Devices it isn't recommended for keep whatever the user chose
        Boolean off = d.onePerRefresh ? Boolean.FALSE : null;
        list.add(new Preset(Kind.RECOMMENDED, d.resolution, d.fps, d.codec, d.pacing, d.bitrateKbps,
                d.onePerRefresh ? Boolean.TRUE : null));
        if (d.onePerRefresh) {
            // About 3 ms sooner, but Android drops some frames
            list.add(new Preset(Kind.LESS_DELAY, d.resolution, d.fps, d.codec, d.pacing, d.bitrateKbps, off));
        }

        // The recommended one already takes a side; offer the other
        boolean balanced = PACING_BALANCED.equals(d.pacing);
        list.add(new Preset(balanced ? Kind.LESS_DELAY : Kind.SMOOTHER, d.resolution, d.fps, d.codec,
                balanced ? PACING_LATENCY : PACING_BALANCED, d.bitrateKbps, off));

        if (d.plays4k && !RES_4K.equals(d.resolution)) {
            list.add(new Preset(Kind.SHARPER, RES_4K, "60", HEVC, d.pacing, Math.min(40000, d.maxBitrateKbps), off));
        }

        // Test option: lowest latency (Balanced adds ~45 ms on Fire TV) and the device's 1080p120 bitrate
        if (d.plays1080p120 && !"120".equals(d.fps)) {
            list.add(new Preset(Kind.HIGH_FPS, RES_1080P, "120", HEVC, PACING_LATENCY,
                    Math.min(d.highFpsBitrateKbps, d.maxBitrateKbps), off));
        }

        list.add(new Preset(Kind.WEAK_NETWORK, RES_1080P, "60", d.realtekTv ? H264 : d.codec, d.pacing, 10000, off));
        return list;
    }
}
