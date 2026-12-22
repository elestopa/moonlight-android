package com.limelight.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Arrays;

public class CodecBenchmarkTest {
    private static CodecBenchmark.Result result(CodecBenchmark.Codec codec, float ms, float shown, int decoded) {
        CodecBenchmark.Result r = new CodecBenchmark.Result(codec);
        r.supported = true;
        r.sent = 1000;
        r.decoded = decoded;
        r.avgMs = ms;
        r.shownFps = shown;
        return r;
    }

    private static CodecBenchmark.Codec best(CodecBenchmark.Result... results) {
        CodecBenchmark.Result r = CodecBenchmark.best(Arrays.asList(results));
        return r != null ? r.codec : null;
    }

    @Test
    public void hevcWinsWhenTheyMeasureTheSame() {
        assertEquals(CodecBenchmark.Codec.HEVC, best(
                result(CodecBenchmark.Codec.HEVC, 6, 120, 1000),
                result(CodecBenchmark.Codec.AV1, 21, 60, 970),
                result(CodecBenchmark.Codec.H264, 5, 120, 1000)));
    }

    @Test
    public void clearlyFasterCodecWins() {
        assertEquals(CodecBenchmark.Codec.H264, best(
                result(CodecBenchmark.Codec.HEVC, 20, 60, 1000),
                result(CodecBenchmark.Codec.H264, 8, 60, 1000)));
    }

    @Test
    public void fastCodecThatDropsFramesLoses() {
        assertEquals(CodecBenchmark.Codec.H264, best(
                result(CodecBenchmark.Codec.HEVC, 5, 120, 900),
                result(CodecBenchmark.Codec.AV1, 5, 60, 1000),
                result(CodecBenchmark.Codec.H264, 9, 120, 1000)));
    }

    @Test
    public void ifNoneKeepsUpPicksTheOneThatLosesLeast() {
        assertEquals(CodecBenchmark.Codec.AV1, best(
                result(CodecBenchmark.Codec.HEVC, 50, 60, 600),
                result(CodecBenchmark.Codec.AV1, 50, 60, 800)));
    }

    private static CodecBenchmark.Advice advice(CodecBenchmark.Codec inUse, CodecBenchmark.Result... results) {
        return CodecBenchmark.advice(Arrays.asList(results), inUse);
    }

    @Test
    public void adviceKeepsACodecThatIsAlreadyFine() {
        // Measured on a Dimensity 8300 phone that uses AV1
        CodecBenchmark.Result[] phone = {
                result(CodecBenchmark.Codec.HEVC, 5.9f, 120, 1000),
                result(CodecBenchmark.Codec.AV1, 6.9f, 120, 1000),
                result(CodecBenchmark.Codec.H264, 5.7f, 120, 1000)};
        for (CodecBenchmark.Codec codec : CodecBenchmark.Codec.values()) {
            assertEquals(CodecBenchmark.Advice.KEEP, advice(codec, phone));
        }
    }

    @Test
    public void adviceSaysWhyToChange() {
        CodecBenchmark.Result hevc = result(CodecBenchmark.Codec.HEVC, 6, 120, 1000);
        assertEquals(CodecBenchmark.Advice.SLOWER, advice(CodecBenchmark.Codec.AV1,
                hevc, result(CodecBenchmark.Codec.AV1, 21, 120, 1000)));
        assertEquals(CodecBenchmark.Advice.LOSES_FRAMES, advice(CodecBenchmark.Codec.AV1,
                hevc, result(CodecBenchmark.Codec.AV1, 6, 120, 950)));
        assertEquals(CodecBenchmark.Advice.FEWER_FPS, advice(CodecBenchmark.Codec.AV1,
                hevc, result(CodecBenchmark.Codec.AV1, 6, 60, 1000)));
        assertEquals(CodecBenchmark.Advice.NOT_WORKING, advice(CodecBenchmark.Codec.AV1,
                hevc, new CodecBenchmark.Result(CodecBenchmark.Codec.AV1)));
    }

    @Test
    public void noDecoder() {
        assertNull(best(new CodecBenchmark.Result(CodecBenchmark.Codec.AV1)));
    }
}
