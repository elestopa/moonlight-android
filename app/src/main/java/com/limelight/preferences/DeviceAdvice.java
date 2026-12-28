package com.limelight.preferences;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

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
    /** Sooner or later on screen than at 60 fps by this much, to say so. Estimates: check on devices. */
    private static final float LESS_DELAY_MS = 5f, MORE_DELAY_MS = 15f;

    static final class Device {
        /** Settings in use */
        int width, height;
        float fps;
        CodecBenchmark.Codec codec;
        boolean hdr;
        /** Fastest mode the screen declares; whether it gets there is measured */
        float screenHz;
        /** It declares a 90 Hz mode too: some screens refuse 120 and drop to 60, but do reach 90 */
        boolean screenHas90;
        /** Codecs with a hardware decoder */
        Set<CodecBenchmark.Codec> decoders = EnumSet.noneOf(CodecBenchmark.Codec.class);
        /** Fire TV: AV1 is never suggested */
        boolean avoidAv1;
        /** Realtek TVs: HEVC below 1440p decodes fine but smears colours, which no timing shows */
        boolean avoidHevc1080;
        /** Fire TV: 1080p120 lowers the delay even with the TV at 60 Hz, so measure it as an extra */
        boolean offer120;
        /** On a TV, 120 fps can lower the delay with the screen at 60 Hz. On a phone it only stutters */
        boolean tv;
    }

    /** Is 120 fps worth it on this device? */
    enum Answer120 {
        /** The screen really goes at 120 Hz */
        YES,
        /** The screen stays lower, but the frames reach it sooner */
        LESS_DELAY,
        /** The screen stays lower and there is little to win */
        NO_GAIN,
        /** The frames come out of the decoder, or reach the screen, later than at 60 */
        MORE_DELAY,
        /** The decoder can't do it, not even at 1080p */
        TOO_MUCH,
        /** The system doesn't say when the frames reach the screen: only a session will tell */
        UNKNOWN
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
        /** Hz the screen stayed at, when lower than {@link #screenTestedFps} and than what it declares; else 0 */
        int screenStayedAt;
        int screenTestedFps;
        /** Frame rate the advice is about: the one recommended or, if it doesn't change, the one kept */
        int goodFps;
        /** Lowering the frame rate: the decoder could do it, but the screen didn't get there */
        boolean screenIsTheLimit;
        /** 1080p120 HEVC with lowest latency can be offered as an extra */
        boolean extra120;
        Answer120 answer120 = Answer120.UNKNOWN;
        /** MORE_DELAY was seen in the decoding time, not in the time to the screen */
        boolean delayInDecoder;
        /** What the answer is based on; at60 only if the screen doesn't reach 120. May be null */
        CodecBenchmark.Result at120, at60;
        /** Results the advice is based on */
        List<CodecBenchmark.Result> results = new ArrayList<>();
    }

    private final Device device;
    private final CodecBenchmark.Size size;
    private final int topFps;
    /** Frame rates to try, from the highest; always ends in BASE_FPS */
    private final List<Integer> rates = new ArrayList<>();

    DeviceAdvice(Device device) {
        this.device = device;
        size = CodecBenchmark.Size.forStream(device.width, device.height);
        int screen = device.screenHz >= 118 ? 120 : device.screenHz >= 88 ? 90 : BASE_FPS;
        // 4K above 60 fps isn't suggested, only checked if it is what is already in use
        int wanted = size == CodecBenchmark.Size.P2160 ? BASE_FPS : screen;
        int current = Math.min(CodecBenchmark.MAX_FPS, Math.round(device.fps));
        // 59 or 61 count as 60
        topFps = current > wanted + 2 ? current : wanted;
        TreeSet<Integer> set = new TreeSet<>(Collections.reverseOrder());
        set.add(topFps);
        set.add(BASE_FPS);
        if (current > BASE_FPS + 2) {
            // Always measured, so nothing is said about it without having tried it
            set.add(current);
        }
        if (device.screenHas90 && topFps > 92) {
            set.add(90);
        }
        rates.addAll(set);
    }

    /** The next test, or null if there is enough to give advice. */
    Step next(List<CodecBenchmark.Result> done) {
        if (!measurable()) {
            return firstMissing(size, BASE_FPS, done);
        }
        boolean ok = false;
        for (int fps : rates) {
            Step step = firstMissing(size, fps, done);
            if (step != null) {
                return step;
            }
            if (accepted(at(done, size, fps))) {
                ok = true;
                break;
            }
        }
        if (!ok && size != CodecBenchmark.Size.P1080) {
            Step step = firstMissing(CodecBenchmark.Size.P1080, BASE_FPS, done);
            if (step != null) {
                return step;
            }
            ok = accepted(at(done, CodecBenchmark.Size.P1080, BASE_FPS));
        }
        return ok ? nextFor120(done) : null;
    }

    private Step nextFor120(List<CodecBenchmark.Result> done) {
        CodecBenchmark.Result fast = resultAt120(done);
        if (fast == null) {
            CodecBenchmark.Codec codec = codecFor120(done);
            return codec == null ? null : new Step(codec, CodecBenchmark.Size.P1080, CodecBenchmark.MAX_FPS);
        }
        // Without the same thing at 60 there is no telling whether the delay goes up or down
        return !fast.decodesAll() || (fast.holds() && reaches120(fast)) || find(done, fast.codec, fast.size, BASE_FPS) != null ? null :
                new Step(fast.codec, fast.size, BASE_FPS);
    }

    /** At the resolution in use if it was tried and holds; otherwise at 1080p, which is easier. */
    private CodecBenchmark.Result resultAt120(List<CodecBenchmark.Result> done) {
        List<CodecBenchmark.Result> own = at(done, size, CodecBenchmark.MAX_FPS);
        if (anyHolds(own)) {
            return CodecBenchmark.best(own);
        }
        return find(done, codecFor120(done), CodecBenchmark.Size.P1080, CodecBenchmark.MAX_FPS);
    }

    /**
     * The codec that will be used to play: the one in use or, if it isn't good here, the recommended
     * one. Not {@link #codecs}: on a Realtek TV it leaves HEVC out at 1080p because of the colours,
     * and AV1, which nobody would be using there, answered for it.
     */
    private CodecBenchmark.Codec codecFor120(List<CodecBenchmark.Result> done) {
        if (offers120()) {
            return CodecBenchmark.Codec.HEVC;
        }
        for (int fps : rates) {
            List<CodecBenchmark.Result> own = at(done, size, fps);
            if (accepted(own)) {
                return recommended(own);
            }
        }
        // The resolution goes down to 1080p: only the codecs that look right there
        List<CodecBenchmark.Result> smaller = at(done, CodecBenchmark.Size.P1080, BASE_FPS);
        return accepted(smaller) ? recommended(smaller) : null;
    }

    private CodecBenchmark.Codec recommended(List<CodecBenchmark.Result> results) {
        return CodecBenchmark.advice(results, device.codec) == CodecBenchmark.Advice.KEEP ? device.codec :
                CodecBenchmark.best(results).codec;
    }

    private static boolean reaches120(CodecBenchmark.Result r) {
        return r.screenHz >= CodecBenchmark.MAX_FPS * MIN_ON_SCREEN_RATIO;
    }

    private void answer120(Advice advice, List<CodecBenchmark.Result> done) {
        CodecBenchmark.Result fast = resultAt120(done);
        if (fast == null) {
            return;
        }
        advice.at120 = fast;
        advice.at60 = find(done, fast.codec, fast.size, BASE_FPS);
        CodecBenchmark.Result slow = advice.at60 != null && advice.at60.holds() ? advice.at60 : null;
        if (!fast.decodesAll()) {
            // Failing to start or to finish says nothing about the speed
            advice.answer120 = fast.supported && !fast.failed ? Answer120.TOO_MUCH : Answer120.UNKNOWN;
        } else if (slow != null && fast.avgMs - slow.avgMs >= MORE_DELAY_MS &&
                (fast.tooSlow() || fast.screenMs <= 0 || slow.screenMs <= 0)) {
            // Enough for a "no" when the system doesn't say when frames reach the screen, but never
            // for a "sooner": that depends on the screen
            advice.answer120 = Answer120.MORE_DELAY;
            advice.delayInDecoder = true;
        } else if (!fast.holds()) {
            advice.answer120 = Answer120.TOO_MUCH;
        } else if (reaches120(fast)) {
            advice.answer120 = Answer120.YES;
        } else if (fast.screenHz > 0 && !device.tv) {
            advice.answer120 = Answer120.NO_GAIN;
        } else if (fast.screenHz > 0 && fast.screenMs > 0 && slow != null && slow.screenMs > 0) {
            float more = fast.screenMs - slow.screenMs;
            advice.answer120 = more >= MORE_DELAY_MS ? Answer120.MORE_DELAY :
                    more <= -LESS_DELAY_MS ? Answer120.LESS_DELAY : Answer120.NO_GAIN;
        }
    }

    /** Only to know about 4K60: first what is in use, at 60, and then 4K. Null when both are done. */
    static Step nextFor4k(Device device, List<CodecBenchmark.Result> done) {
        CodecBenchmark.Size size = CodecBenchmark.Size.forStream(device.width, device.height);
        if (device.codec.hasClip(size) && find(done, device.codec, size, BASE_FPS) == null) {
            return new Step(device.codec, size, BASE_FPS);
        }
        return find(done, CodecBenchmark.Codec.HEVC, CodecBenchmark.Size.P2160, BASE_FPS) != null ? null :
                new Step(CodecBenchmark.Codec.HEVC, CodecBenchmark.Size.P2160, BASE_FPS);
    }

    /** It decodes each 4K frame before the next one is due, and without much more delay than now. */
    static boolean takes4k(Device device, List<CodecBenchmark.Result> done) {
        CodecBenchmark.Result uhd = find(done, CodecBenchmark.Codec.HEVC, CodecBenchmark.Size.P2160, BASE_FPS);
        if (uhd == null || !uhd.holds() || uhd.avgMs > 1000f / BASE_FPS ||
                (uhd.shownFps > 0 && uhd.shownFps < BASE_FPS * MIN_ON_SCREEN_RATIO)) {
            return false;
        }
        CodecBenchmark.Result now = find(done, device.codec,
                CodecBenchmark.Size.forStream(device.width, device.height), BASE_FPS);
        return now == null || !now.holds() || uhd.screenMs <= 0 || now.screenMs <= 0 ||
                uhd.screenMs - now.screenMs < MORE_DELAY_MS;
    }

    Advice decide(List<CodecBenchmark.Result> done) {
        Advice advice = new Advice();
        if (!measurable()) {
            advice.results = at(done, size, BASE_FPS);
            advice.verdict = Verdict.NOT_MEASURABLE;
            return advice;
        }
        int good = 0;
        for (int fps : rates) {
            List<CodecBenchmark.Result> results = at(done, size, fps);
            if (advice.screenStayedAt == 0) {
                advice.screenStayedAt = screenStayedAt(results);
                advice.screenTestedFps = advice.screenStayedAt != 0 ? fps : 0;
            }
            if (accepted(results)) {
                good = fps;
                break;
            }
        }
        List<CodecBenchmark.Result> inUse = at(done, size, currentRate());
        boolean decoderHoldsCurrent = anyHolds(inUse);
        if (good == BASE_FPS && currentRate() > BASE_FPS && decoderHoldsCurrent) {
            // Only the screen falls short, and no other rate does better: leave it, but say so
            good = currentRate();
        }
        List<CodecBenchmark.Result> base = at(done, size, BASE_FPS);
        List<CodecBenchmark.Result> smaller = at(done, CodecBenchmark.Size.P1080, BASE_FPS);

        if (good != 0) {
            advice.results = at(done, size, good);
            advice.goodFps = good;
            // Above MAX_FPS the frame rate in use can't be measured, so it stays if MAX_FPS is fine
            advice.fps = raises(good) || good < currentRate() ? good : 0;
            advice.screenIsTheLimit = good < currentRate() && decoderHoldsCurrent;
        } else if (size != CodecBenchmark.Size.P1080 && accepted(smaller)) {
            advice.results = smaller;
            advice.lower1080 = true;
            advice.goodFps = BASE_FPS;
            advice.fps = Math.abs(device.fps - BASE_FPS) > 2 ? BASE_FPS : 0;
        } else {
            advice.results = !smaller.isEmpty() ? smaller : !base.isEmpty() ? base : inUse;
            advice.verdict = Verdict.NOTHING_HOLDS;
            return advice;
        }

        advice.codecReason = CodecBenchmark.advice(advice.results, device.codec);
        if (advice.codecReason != CodecBenchmark.Advice.KEEP) {
            advice.codec = CodecBenchmark.best(advice.results).codec;
        }
        answer120(advice, done);
        if (advice.answer120 == Answer120.MORE_DELAY && advice.at120.size == size &&
                !advice.lower1080 && advice.goodFps == CodecBenchmark.MAX_FPS) {
            // It decodes every frame, but they pile up on the way to the screen
            advice.goodFps = BASE_FPS;
            advice.fps = BASE_FPS;
        }
        if (advice.codec != null || advice.fps != 0 || advice.lower1080) {
            advice.verdict = Verdict.CHANGE;
        }
        if (offers120()) {
            CodecBenchmark.Result fast = find(done, CodecBenchmark.Codec.HEVC, CodecBenchmark.Size.P1080, CodecBenchmark.MAX_FPS);
            advice.extra120 = fast != null && fast.holds() && advice.answer120 != Answer120.MORE_DELAY;
        } else if (device.tv && !device.avoidHevc1080 && advice.goodFps == BASE_FPS &&
                (advice.answer120 == Answer120.LESS_DELAY || advice.answer120 == Answer120.YES)) {
            // Other TVs and boxes: only if the output got to 120 Hz or less delay was measured, and with
            // what the button sets. YES gets here from 1440p or 4K, when only 1080p reaches 120
            advice.extra120 = advice.at120.codec == CodecBenchmark.Codec.HEVC &&
                    advice.at120.size == CodecBenchmark.Size.P1080;
        }
        return advice;
    }

    private boolean measurable() {
        // Without a hardware decoder there is nothing to compare: any other codec is better
        return device.codec.hasClip(size) || !device.decoders.contains(device.codec);
    }

    /** Always at 1080p, also from 4K: a Fire TV took 71 ms at 4K60 and another one 34 at 1080p120. */
    private boolean offers120() {
        return device.offer120 && topFps < CodecBenchmark.MAX_FPS &&
                device.decoders.contains(CodecBenchmark.Codec.HEVC);
    }

    private boolean raises(int fps) {
        return fps > device.fps + 2;
    }

    /** The frame rate in use, as measured: 59 or 61 count as 60, and so does anything lower. */
    int currentRate() {
        int current = Math.min(CodecBenchmark.MAX_FPS, Math.round(device.fps));
        return current > BASE_FPS + 2 ? current : BASE_FPS;
    }

    /** Some codec keeps up and, above 60 fps, the frames get to the screen. */
    private boolean accepted(List<CodecBenchmark.Result> results) {
        if (!anyHolds(results)) {
            return false;
        }
        CodecBenchmark.Result best = CodecBenchmark.best(results);
        if (best.fps <= BASE_FPS) {
            return true;
        }
        // Playing at more than the screen declares is a choice (120 fps on a 60 Hz TV has less delay)
        if (!raises(best.fps) && best.fps > device.screenHz + 2) {
            return true;
        }
        // Both measurements have to agree: a device may count every frame as shown although the screen
        // refreshes at half that rate. With neither there is no proof to recommend raising it.
        float needed = best.fps * MIN_ON_SCREEN_RATIO;
        boolean unknown = best.screenHz <= 0 && best.shownFps <= 0;
        boolean falls = (best.screenHz > 0 && best.screenHz < needed) ||
                (best.shownFps > 0 && best.shownFps < needed);
        return !falls && !(unknown && raises(best.fps));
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
