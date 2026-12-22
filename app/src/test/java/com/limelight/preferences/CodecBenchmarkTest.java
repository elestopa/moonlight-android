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

    @Test
    public void noDecoder() {
        assertNull(best(new CodecBenchmark.Result(CodecBenchmark.Codec.AV1)));
    }
}
