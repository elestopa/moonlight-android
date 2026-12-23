package com.limelight.preferences;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Settings > Recommend settings > Measure: which tests to run with {@link CodecBenchmark} and what
 * their results mean for resolution, frame rate and codec. It only gives advice on what was
 * measured, so nothing here looks at frame pacing, HDR or the low latency options. No Android
 * classes, so it can be tested on the PC.
 */
final class DeviceAdvice {
    /** Lowest frame rate worth recommending; below this it is the resolution that has to go down. */
    static final int BASE_FPS = 60;
    /** Fewer than this share of the frames on screen: the screen didn't go up to that rate. */
    private static final float MIN_ON_SCREEN_RATIO = 0.9f;

    static final class Device {
        /** Settings in use */
        int width, height;
        float fps;
        CodecBenchmark.Codec codec;
        boolean hdr;
        /** Fastest mode the screen declares; whether it gets there is measured */
        float screenHz;
        /** Codecs with a hardware decoder */
        Set<CodecBenchmark.Codec> decoders = EnumSet.noneOf(CodecBenchmark.Codec.class);
        /** Fire TV: AV1 is never suggested */
        boolean avoidAv1;
        /** Realtek TVs: HEVC below 1440p decodes fine but smears colours, which no timing shows */
        boolean avoidHevc1080;
        /** Fire TV: 1080p120 lowers the delay even with the TV at 60 Hz, so measure it as an extra */
        boolean offer120;
    }

    static final class Step {
        final CodecBenchmark.Codec codec;
        final CodecBenchmark.Size size;
        final int fps;

        Step(CodecBenchmark.Codec codec, CodecBenchmark.Size size, int fps) {
            this.codec = codec;
            this.size = size;
            this.fps = fps;
        }
    }

    enum Verdict {
        /** The settings in use are fine */
        KEEP,
        CHANGE,
        /** Not even 1080p60 */
        NOTHING_HOLDS,
        /** There is no clip for the codec in use at this resolution, so it can't be compared */
        NOT_MEASURABLE
    }

    static final class Advice {
        Verdict verdict = Verdict.KEEP;
        /** null = leave as it is */
        CodecBenchmark.Codec codec;
        /** Why change codec, when {@link #codec} isn't null */
        CodecBenchmark.Advice codecReason = CodecBenchmark.Advice.KEEP;
        /** 0 = leave as it is */
        int fps;
        boolean lower1080;
        /** Hz the screen stayed at, when lower than the frame rate tested and than what it declares; else 0 */
        int screenStayedAt;
        /** 1080p120 HEVC with lowest latency can be offered as an extra */
        boolean extra120;
        /** Results the advice is based on */
        List<CodecBenchmark.Result> results = new ArrayList<>();
    }

    private final Device device;
    private final CodecBenchmark.Size size;
    private final int topFps;

    DeviceAdvice(Device device) {
        this.device = device;
        size = CodecBenchmark.Size.forStream(device.width, device.height);
        int screen = device.screenHz >= 118 ? 120 : device.screenHz >= 88 ? 90 : BASE_FPS;
        // 4K above 60 fps isn't suggested, only checked if it is what is already in use
        int wanted = size == CodecBenchmark.Size.P2160 ? BASE_FPS : screen;
        int current = Math.min(CodecBenchmark.MAX_FPS, Math.round(device.fps));
        // 59 or 61 count as 60
        topFps = current > wanted + 2 ? current : wanted;
    }

    /** The next test, or null if there is enough to give advice. */
    Step next(List<CodecBenchmark.Result> done) {
        if (!measurable()) {
            return firstMissing(size, BASE_FPS, done);
        }
        Step step = firstMissing(size, topFps, done);
        if (step != null) {
            return step;
        }
        boolean ok = accepted(at(done, size, topFps));
        if (!ok && topFps > BASE_FPS) {
            step = firstMissing(size, BASE_FPS, done);
            if (step != null) {
                return step;
            }
            ok = accepted(at(done, size, BASE_FPS));
        }
        if (!ok && size != CodecBenchmark.Size.P1080) {
            return firstMissing(CodecBenchmark.Size.P1080, BASE_FPS, done);
        }
        if (ok && offers120()) {
            CodecBenchmark.Codec hevc = CodecBenchmark.Codec.HEVC;
            return find(done, hevc, size, CodecBenchmark.MAX_FPS) != null ? null :
                    new Step(hevc, size, CodecBenchmark.MAX_FPS);
        }
        return null;
    }

    Advice decide(List<CodecBenchmark.Result> done) {
        Advice advice = new Advice();
        if (!measurable()) {
            advice.results = at(done, size, BASE_FPS);
            advice.verdict = Verdict.NOT_MEASURABLE;
            return advice;
        }
        List<CodecBenchmark.Result> top = at(done, size, topFps);
        List<CodecBenchmark.Result> base = at(done, size, BASE_FPS);
        List<CodecBenchmark.Result> smaller = at(done, CodecBenchmark.Size.P1080, BASE_FPS);
        advice.screenStayedAt = screenStayedAt(top);

        if (accepted(top)) {
            advice.results = top;
            advice.fps = raises(topFps) ? topFps : 0;
        } else if (accepted(base)) {
            advice.results = base;
            advice.fps = Math.abs(device.fps - BASE_FPS) > 2 ? BASE_FPS : 0;
        } else if (size != CodecBenchmark.Size.P1080 && accepted(smaller)) {
            advice.results = smaller;
            advice.lower1080 = true;
            advice.fps = Math.abs(device.fps - BASE_FPS) > 2 ? BASE_FPS : 0;
        } else {
            advice.results = !smaller.isEmpty() ? smaller : !base.isEmpty() ? base : top;
            advice.verdict = Verdict.NOTHING_HOLDS;
            return advice;
        }

        advice.codecReason = CodecBenchmark.advice(advice.results, device.codec);
        if (advice.codecReason != CodecBenchmark.Advice.KEEP) {
            advice.codec = CodecBenchmark.best(advice.results).codec;
        }
        if (advice.codec != null || advice.fps != 0 || advice.lower1080) {
            advice.verdict = Verdict.CHANGE;
        }
        if (offers120()) {
            CodecBenchmark.Result fast = find(done, CodecBenchmark.Codec.HEVC, size, CodecBenchmark.MAX_FPS);
            advice.extra120 = fast != null && fast.holds();
        }
        return advice;
    }

    private boolean measurable() {
        // Without a hardware decoder there is nothing to compare: any other codec is better
        return device.codec.hasClip(size) || !device.decoders.contains(device.codec);
    }

    private boolean offers120() {
        return device.offer120 && size == CodecBenchmark.Size.P1080 && topFps < CodecBenchmark.MAX_FPS &&
                device.decoders.contains(CodecBenchmark.Codec.HEVC);
    }

    private boolean raises(int fps) {
        return fps > device.fps + 2;
    }

    /** Some codec keeps up and, if this means raising the frame rate, the frames got to the screen. */
    private boolean accepted(List<CodecBenchmark.Result> results) {
        if (!anyHolds(results)) {
            return false;
        }
        CodecBenchmark.Result best = CodecBenchmark.best(results);
        return !raises(best.fps) || best.fps <= BASE_FPS || reachesScreen(best);
    }

    /**
     * Both measurements have to agree: a device may count every frame as shown although the screen
     * refreshes at half that rate. With neither there is no proof, so no.
     */
    private static boolean reachesScreen(CodecBenchmark.Result r) {
        float needed = r.fps * MIN_ON_SCREEN_RATIO;
        return (r.screenHz > 0 || r.shownFps > 0) && (r.screenHz <= 0 || r.screenHz >= needed) &&
                (r.shownFps <= 0 || r.shownFps >= needed);
    }

    private int screenStayedAt(List<CodecBenchmark.Result> results) {
        for (CodecBenchmark.Result r : results) {
            if (r.screenHz > 0 && r.screenHz < Math.min(r.fps, device.screenHz) * MIN_ON_SCREEN_RATIO) {
                return Math.round(r.screenHz);
            }
        }
        return 0;
    }

    private static boolean anyHolds(List<CodecBenchmark.Result> results) {
        for (CodecBenchmark.Result r : results) {
            if (r.holds()) {
                return true;
            }
        }
        return false;
    }

    private Step firstMissing(CodecBenchmark.Size size, int fps, List<CodecBenchmark.Result> done) {
        for (CodecBenchmark.Codec codec : codecs(size)) {
            if (find(done, codec, size, fps) == null) {
                return new Step(codec, size, fps);
            }
        }
        return null;
    }

    /** The codecs worth measuring: the one in use and the ones that could be recommended. */
    List<CodecBenchmark.Codec> codecs(CodecBenchmark.Size size) {
        List<CodecBenchmark.Codec> list = new ArrayList<>();
        for (CodecBenchmark.Codec codec : CodecBenchmark.Codec.values()) {
            if (!device.decoders.contains(codec) || !codec.hasClip(size)) {
                continue;
            }
            boolean smears = codec == CodecBenchmark.Codec.HEVC && device.avoidHevc1080 &&
                    size == CodecBenchmark.Size.P1080;
            boolean avoid = smears || (codec == CodecBenchmark.Codec.AV1 && device.avoidAv1) ||
                    (codec == CodecBenchmark.Codec.H264 && device.hdr);
            // What is in use gets measured anyway, unless the resolution would change to one it is bad at
            if (!avoid || (codec == device.codec && !(smears && size != this.size))) {
                list.add(codec);
            }
        }
        return list;
    }

    private static List<CodecBenchmark.Result> at(List<CodecBenchmark.Result> done, CodecBenchmark.Size size, int fps) {
        List<CodecBenchmark.Result> list = new ArrayList<>();
        for (CodecBenchmark.Result r : done) {
            if (r.size == size && r.fps == fps) {
                list.add(r);
            }
        }
        return list;
    }

    static CodecBenchmark.Result find(List<CodecBenchmark.Result> done, CodecBenchmark.Codec codec,
                                      CodecBenchmark.Size size, int fps) {
        for (CodecBenchmark.Result r : done) {
            if (r.codec == codec && r.size == size && r.fps == fps) {
                return r;
            }
        }
        return null;
    }
}
