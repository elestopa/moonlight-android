package com.limelight.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.limelight.preferences.CodecBenchmark.Codec;
import com.limelight.preferences.CodecBenchmark.Result;
import com.limelight.preferences.CodecBenchmark.Size;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

public class DeviceAdviceTest {
    /** Simulated device: how many frames per second each decoder gives and how fast the screen goes. */
    private interface Decoder {
        float maxFps(Codec codec, Size size);
    }

    private final List<Result> results = new ArrayList<>();

    private interface Screen {
        float hz(int fps);
    }

    /** From due to on screen, at 60 and at 120 fps; -1 = the system doesn't say */
    private float toScreen60 = -1, toScreen120 = -1;
    private float decode120 = 7;

    private DeviceAdvice.Advice measure(DeviceAdvice.Device device, float hz, Decoder decoder) {
        return measure(device, fps -> hz, decoder);
    }

    private DeviceAdvice.Advice measure(DeviceAdvice.Device device, Screen screen, Decoder decoder) {
        DeviceAdvice advisor = new DeviceAdvice(device);
        results.clear();
        DeviceAdvice.Step step;
        while ((step = advisor.next(results)) != null) {
            assertTrue("too many tests", results.size() < 13);
            float out = Math.min(step.fps, decoder.maxFps(step.codec, step.size));
            Result r = new Result(step.codec, step.size, step.fps);
            r.supported = true;
            r.sent = 1000;
            r.decoded = Math.round(1000 * out / step.fps);
            r.decodedFps = out;
            r.avgMs = out < step.fps ? 150 : step.fps > 90 ? decode120 : 7;
            // As on the Honor: every frame counts as shown, whatever the screen does
            r.shownFps = out;
            r.screenHz = screen.hz(step.fps);
            r.screenMs = step.fps > 90 ? toScreen120 : toScreen60;
            results.add(r);
        }
        return advisor.decide(results);
    }

    private static DeviceAdvice.Device device(int width, int height, float fps, Codec codec, float hz) {
        DeviceAdvice.Device d = new DeviceAdvice.Device();
        d.width = width;
        d.height = height;
        d.fps = fps;
        d.codec = codec;
        d.screenHz = hz;
        d.decoders = EnumSet.allOf(Codec.class);
        return d;
    }

    private static DeviceAdvice.Device fireTv(float fps) {
        DeviceAdvice.Device d = device(1920, 1080, fps, Codec.HEVC, 60);
        d.avoidAv1 = true;
        d.offer120 = true;
        return d;
    }

    private static DeviceAdvice.Device realtekTv(int width, int height, float fps) {
        DeviceAdvice.Device d = device(width, height, fps, Codec.HEVC, 60);
        d.avoidHevc1080 = true;
        d.decoders = EnumSet.of(Codec.HEVC, Codec.H264);
        return d;
    }

    @Test
    public void phoneAlreadyWellSetIsLeftAlone() {
        DeviceAdvice.Advice a = measure(device(2592, 1220, 120, Codec.AV1, 120), 120, (c, s) -> 240);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        assertEquals(3, results.size());
        assertEquals(Size.P1440, results.get(0).size);
        assertEquals(120, results.get(0).fps);
    }

    @Test
    public void raisesTheFrameRateWhenScreenAndDecoderReachIt() {
        DeviceAdvice.Advice a = measure(device(1920, 1080, 60, Codec.HEVC, 120), 120, (c, s) -> 240);
        assertEquals(DeviceAdvice.Verdict.CHANGE, a.verdict);
        assertEquals(120, a.fps);
        assertNull(a.codec);
        assertFalse(a.lower1080);
        assertEquals(90, measure(device(1920, 1080, 60, Codec.HEVC, 90), 90, (c, s) -> 240).fps);
    }

    @Test
    public void doesNotRaiseItIfTheScreenStaysAt60() {
        DeviceAdvice.Advice a = measure(device(1800, 1080, 60, Codec.HEVC, 120), 60, (c, s) -> 240);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        assertEquals(0, a.fps);
        assertEquals(60, a.screenStayedAt);
        // Already at 120 fps: left alone, but it says so
        a = measure(device(1800, 1080, 120, Codec.HEVC, 120), 60, (c, s) -> 240);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        assertEquals(60, a.screenStayedAt);
    }

    /** Honor Pad X9a: declares 120 Hz but drops to 60 if asked for it; asked for 90, it goes to 90. */
    private DeviceAdvice.Advice measureHonor(float fps) {
        DeviceAdvice.Device d = device(1800, 1080, fps, Codec.HEVC, 120);
        d.screenHas90 = true;
        d.decoders = EnumSet.of(Codec.HEVC, Codec.H264);
        return measure(d, f -> f == 90 ? 90 : 60, (c, s) -> 240);
    }

    @Test
    public void screenThatRefuses120ButReaches90() {
        DeviceAdvice.Advice a = measureHonor(90);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        assertEquals(90, a.goodFps);
        assertEquals(120, a.screenTestedFps);
        assertEquals(60, a.screenStayedAt);

        a = measureHonor(60);
        assertEquals(DeviceAdvice.Verdict.CHANGE, a.verdict);
        assertEquals(90, a.fps);

        a = measureHonor(120);
        assertEquals(90, a.fps);
        assertTrue(a.screenIsTheLimit);
    }

    @Test
    public void neverLowersAFrameRateItHasNotMeasured() {
        // 90 fps in use and no 90 Hz mode declared: 90 is measured anyway
        DeviceAdvice.Advice a = measure(device(1920, 1080, 90, Codec.HEVC, 120), 60, (c, s) -> 240);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        boolean measured = false;
        for (Result r : results) {
            measured |= r.fps == 90;
        }
        assertTrue(measured);
        // The decoder is the limit: lower to what does hold
        a = measure(device(1920, 1080, 90, Codec.HEVC, 120), 120, (c, s) -> 70);
        assertEquals(60, a.fps);
        assertFalse(a.screenIsTheLimit);
    }

    @Test
    public void screenRateIsTheUsualTimeBetweenVsyncs() {
        long[] periods = new long[100];
        Arrays.fill(periods, 16_666_667L);
        // Missed vsyncs
        periods[3] = periods[50] = 50_000_000L;
        assertEquals(60, ScreenRateMeter.rate(periods), 0.1f);
        assertEquals(-1, ScreenRateMeter.rate(new long[5]), 0);
    }

    @Test
    public void fireTvKeeps60AndOffers120AsAnExtra() {
        DeviceAdvice.Advice a = measure(fireTv(60), 60, (c, s) -> 130);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        assertTrue(a.extra120);
        for (Result r : results) {
            assertTrue(r.codec != Codec.AV1);
        }
        assertFalse(measure(fireTv(60), 60, (c, s) -> 100).extra120);
    }

    @Test
    public void fireTvAt4kIsOffered1080p120Too() {
        DeviceAdvice.Device tv = fireTv(60);
        tv.width = 3840;
        tv.height = 2160;
        DeviceAdvice.Advice a = measure(tv, 60, (c, s) -> 130);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        assertTrue(a.extra120);
        // 4K60 is too much for it: 1080p60 is the recommendation and 120 still the extra
        a = measure(tv, 60, (c, s) -> s == Size.P1080 ? 130 : 40);
        assertTrue(a.lower1080);
        assertTrue(a.extra120);
    }

    @Test
    public void saysIf120IsWorthItWhenTheScreenReachesIt() {
        DeviceAdvice.Advice a = measure(device(1920, 1080, 60, Codec.HEVC, 120), fps -> fps, (c, s) -> 130);
        assertEquals(DeviceAdvice.Answer120.YES, a.answer120);
        // A phone kept at 60 Hz: more frames than refreshes only stutter
        toScreen60 = 40;
        toScreen120 = 20;
        a = measure(device(1920, 1080, 60, Codec.HEVC, 120), 60, (c, s) -> 130);
        assertEquals(DeviceAdvice.Answer120.NO_GAIN, a.answer120);
    }

    @Test
    public void tvAt60HzGoesByTheDelayMeasured() {
        DeviceAdvice.Device tv = fireTv(60);
        tv.tv = true;
        toScreen60 = 45;
        toScreen120 = 30;
        DeviceAdvice.Advice a = measure(tv, 60, (c, s) -> 130);
        assertEquals(DeviceAdvice.Answer120.LESS_DELAY, a.answer120);
        assertTrue(a.extra120);
        toScreen120 = 43;
        assertEquals(DeviceAdvice.Answer120.NO_GAIN, measure(tv, 60, (c, s) -> 130).answer120);
        toScreen120 = 200;
        a = measure(tv, 60, (c, s) -> 130);
        assertEquals(DeviceAdvice.Answer120.MORE_DELAY, a.answer120);
        assertFalse(a.extra120);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        toScreen60 = toScreen120 = -1;
        assertEquals(DeviceAdvice.Answer120.UNKNOWN, measure(tv, 60, (c, s) -> 130).answer120);
    }

    @Test
    public void otherTvsGetTheButtonOnlyWithLessDelayMeasured() {
        DeviceAdvice.Device tv = device(1920, 1080, 60, Codec.HEVC, 60);
        tv.tv = true;
        toScreen60 = 45;
        toScreen120 = 30;
        DeviceAdvice.Advice a = measure(tv, 60, (c, s) -> 130);
        assertEquals(DeviceAdvice.Answer120.LESS_DELAY, a.answer120);
        assertTrue(a.extra120);
        toScreen120 = 43;
        assertFalse(measure(tv, 60, (c, s) -> 130).extra120);
        toScreen60 = toScreen120 = -1;
        assertFalse(measure(tv, 60, (c, s) -> 130).extra120);
        // Realtek smears HEVC at 1080p, whatever the delay
        toScreen60 = 45;
        toScreen120 = 30;
        tv = realtekTv(1920, 1080, 60);
        tv.tv = true;
        assertFalse(measure(tv, 60, (c, s) -> 130).extra120);
    }

    @Test
    public void aBoxAt4kIsOffered1080p120WhenOnlyThatReaches120Hz() {
        DeviceAdvice.Device box = device(3840, 2160, 60, Codec.HEVC, 60);
        box.tv = true;
        DeviceAdvice.Advice a = measure(box, fps -> fps, (c, s) -> 130);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        assertEquals(DeviceAdvice.Answer120.YES, a.answer120);
        assertTrue(a.extra120);
        // At 1080p it is the recommendation itself, not an extra
        box = device(1920, 1080, 60, Codec.HEVC, 120);
        box.tv = true;
        a = measure(box, fps -> fps, (c, s) -> 130);
        assertEquals(120, a.fps);
        assertFalse(a.extra120);
    }

    private static Result at60(Codec codec, Size size, float decodeMs, float screenMs) {
        Result r = new Result(codec, size, 60);
        r.supported = true;
        r.sent = r.decoded = 600;
        r.decodedFps = 60;
        r.avgMs = decodeMs;
        r.screenMs = screenMs;
        return r;
    }

    @Test
    public void takes4kOnlyInTimeAndWithoutMuchMoreDelay() {
        DeviceAdvice.Device tv = device(1920, 1080, 60, Codec.H264, 60);
        List<Result> done = new ArrayList<>();
        assertEquals(Size.P1080, DeviceAdvice.nextFor4k(tv, done).size);
        done.add(at60(Codec.H264, Size.P1080, 8, 40));
        assertEquals(Size.P2160, DeviceAdvice.nextFor4k(tv, done).size);
        assertFalse(DeviceAdvice.takes4k(tv, done));
        done.add(at60(Codec.HEVC, Size.P2160, 12, 45));
        assertNull(DeviceAdvice.nextFor4k(tv, done));
        assertTrue(DeviceAdvice.takes4k(tv, done));
        // Too slow to decode
        done.set(1, at60(Codec.HEVC, Size.P2160, 20, 45));
        assertFalse(DeviceAdvice.takes4k(tv, done));
        // In time, but later on screen
        done.set(1, at60(Codec.HEVC, Size.P2160, 12, 60));
        assertFalse(DeviceAdvice.takes4k(tv, done));
        // The system doesn't tell
        done.set(1, at60(Codec.HEVC, Size.P2160, 12, -1));
        assertTrue(DeviceAdvice.takes4k(tv, done));
        done.get(1).decoded = 500;
        assertFalse(DeviceAdvice.takes4k(tv, done));
    }

    @Test
    public void tvPlayingAt120WithMoreDelayGoesBackTo60() {
        DeviceAdvice.Device tv = realtekTv(1920, 1080, 120);
        tv.tv = true;
        toScreen60 = 50;
        toScreen120 = 200;
        DeviceAdvice.Advice a = measure(tv, 60, (c, s) -> 130);
        assertEquals(DeviceAdvice.Answer120.MORE_DELAY, a.answer120);
        assertEquals(DeviceAdvice.Verdict.CHANGE, a.verdict);
        assertEquals(60, a.fps);
    }

    /** Measured on a Realtek TCL: no time to the screen, nothing lost, 14 ms at 60 and 135 at 120. */
    @Test
    public void decodingTimeIsEnoughForANo() {
        DeviceAdvice.Device tv = realtekTv(2560, 1440, 60);
        tv.tv = true;
        tv.decoders = EnumSet.allOf(Codec.class);
        decode120 = 135;
        DeviceAdvice.Advice a = measure(tv, 60, (c, s) -> 240);
        assertEquals(DeviceAdvice.Answer120.MORE_DELAY, a.answer120);
        assertTrue(a.delayInDecoder);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        // With the codec it plays with, not with another one
        assertEquals(Codec.HEVC, a.at120.codec);
        assertEquals(Codec.HEVC, a.at60.codec);
        // Playable, but clearly worse than at 60
        decode120 = 40;
        assertEquals(DeviceAdvice.Answer120.MORE_DELAY, measure(tv, 60, (c, s) -> 240).answer120);
        // About the same: that doesn't say whether the frames get to the screen sooner
        decode120 = 9;
        assertEquals(DeviceAdvice.Answer120.UNKNOWN, measure(tv, 60, (c, s) -> 240).answer120);
    }

    @Test
    public void fireTvAsMeasured() {
        DeviceAdvice.Device tv = fireTv(120);
        tv.tv = true;
        toScreen60 = 68;
        toScreen120 = 35.6f;
        decode120 = 8.7f;
        DeviceAdvice.Advice a = measure(tv, 60, (c, s) -> 240);
        assertEquals(DeviceAdvice.Answer120.LESS_DELAY, a.answer120);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
    }

    @Test
    public void slowDecoderIsAskedAt1080p() {
        DeviceAdvice.Advice a = measure(realtekTv(2560, 1440, 60), 60, (c, s) -> 87);
        assertEquals(DeviceAdvice.Answer120.TOO_MUCH, a.answer120);
        assertEquals(Size.P1080, a.at120.size);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
    }

    @Test
    public void tvThatDecodes120TooLateGoesBackTo60() {
        // Realtek TCL: every frame at 1080p120, but 135 ms late
        decode120 = 135;
        DeviceAdvice.Advice a = measure(realtekTv(1920, 1080, 120), 60, (c, s) -> 130);
        assertEquals(DeviceAdvice.Verdict.CHANGE, a.verdict);
        assertEquals(60, a.fps);
        // And it isn't recommended either, even if the screen gets to 120 Hz
        a = measure(device(1920, 1080, 60, Codec.HEVC, 120), 120, (c, s) -> 130);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        assertEquals(60, a.goodFps);
    }

    @Test
    public void fireTvAlreadyAt120IsLeftAlone() {
        DeviceAdvice.Advice a = measure(fireTv(120), 60, (c, s) -> 130);
        assertEquals(DeviceAdvice.Verdict.KEEP, a.verdict);
        assertFalse(a.extra120);
        assertEquals(0, a.screenStayedAt);
    }

    @Test
    public void realtekTvAt1440p120GoesBackTo60() {
        // Measured on a TCL: 75-87 fps at 1440p120
        DeviceAdvice.Advice a = measure(realtekTv(2560, 1440, 120), 60, (c, s) -> 87);
        assertEquals(DeviceAdvice.Verdict.CHANGE, a.verdict);
        assertEquals(60, a.fps);
        assertNull(a.codec);
        assertFalse(a.lower1080);
        assertEquals(DeviceAdvice.Verdict.KEEP, measure(realtekTv(2560, 1440, 60), 60, (c, s) -> 87).verdict);
    }

    @Test
    public void realtekTvNeverGoesToHevcAt1080p() {
        DeviceAdvice.Advice a = measure(realtekTv(2560, 1440, 60), 60, (c, s) -> s == Size.P1080 ? 70 : 50);
        assertTrue(a.lower1080);
        assertEquals(Codec.H264, a.codec);
        // Unless it is what the user already plays with
        assertEquals(DeviceAdvice.Verdict.KEEP, measure(realtekTv(1920, 1080, 60), 60, (c, s) -> 70).verdict);
    }

    @Test
    public void lowersTheResolutionOnlyIfItDoesNotHold60() {
        DeviceAdvice.Advice a = measure(device(3840, 2160, 60, Codec.HEVC, 60), 60, (c, s) -> s == Size.P2160 ? 40 : 90);
        assertEquals(DeviceAdvice.Verdict.CHANGE, a.verdict);
        assertTrue(a.lower1080);
        assertEquals(0, a.fps);
        assertNull(a.codec);
    }

    @Test
    public void otherCodecWhenTheOneInUseDoesNotHold() {
        DeviceAdvice.Advice a = measure(device(1920, 1080, 60, Codec.AV1, 60), 60, (c, s) -> c == Codec.AV1 ? 45 : 90);
        assertEquals(DeviceAdvice.Verdict.CHANGE, a.verdict);
        assertEquals(Codec.HEVC, a.codec);
        assertEquals(CodecBenchmark.Advice.LOSES_FRAMES, a.codecReason);
        assertEquals(0, a.fps);
    }

    @Test
    public void codecWithoutHardwareDecoder() {
        DeviceAdvice.Device d = device(3840, 2160, 60, Codec.AV1, 60);
        d.decoders = EnumSet.of(Codec.HEVC);
        assertEquals(Codec.HEVC, measure(d, 60, (c, s) -> 90).codec);
    }

    @Test
    public void hdrNeverMovesToH264() {
        DeviceAdvice.Device d = device(1920, 1080, 60, Codec.HEVC, 60);
        d.hdr = true;
        measure(d, 60, (c, s) -> c == Codec.H264 ? 200 : 50);
        for (Result r : results) {
            assertTrue(r.codec != Codec.H264);
        }
    }

    @Test
    public void saysSoWhenItCannotCompareOrNothingHolds() {
        assertEquals(DeviceAdvice.Verdict.NOT_MEASURABLE,
                measure(device(3840, 2160, 60, Codec.H264, 60), 60, (c, s) -> 200).verdict);
        assertEquals(DeviceAdvice.Verdict.NOTHING_HOLDS,
                measure(device(1920, 1080, 120, Codec.HEVC, 120), 120, (c, s) -> 40).verdict);
        DeviceAdvice.Device none = device(1920, 1080, 60, Codec.H264, 60);
        none.decoders = EnumSet.noneOf(Codec.class);
        assertEquals(DeviceAdvice.Verdict.NOTHING_HOLDS, measure(none, 60, (c, s) -> 40).verdict);
    }
}
