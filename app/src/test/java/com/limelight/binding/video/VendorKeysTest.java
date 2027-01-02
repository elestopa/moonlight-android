package com.limelight.binding.video;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.media.MediaCodecInfo;
import android.media.MediaFormat;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.MediaCodecInfoBuilder;

@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34)
public class VendorKeysTest {
    private static final String HEVC = "video/hevc";
    private static final String PICTURE_ORDER = "vendor.qti-ext-dec-picture-order.enable";

    @Before
    public void setUp() {
        MediaCodecHelper.initialize(RuntimeEnvironment.getApplication(), "Adreno (TM) 740");
    }

    private static MediaFormat configure(String decoder, String mime, int tryNumber) {
        MediaCodecInfo info = MediaCodecInfoBuilder.newBuilder().setName(decoder).build();
        MediaFormat format = MediaFormat.createVideoFormat(mime, 1920, 1080);
        MediaCodecHelper.setDecoderLowLatencyOptions(format, info, true, tryNumber);
        return format;
    }

    @Test
    public void amlogicStallIsLimitedToTheReportedDecoders() {
        assertTrue(MediaCodecHelper.amlogicHevcLowLatencyStalls("c2.amlogic.hevc.decoder", HEVC, false, 34));
        assertFalse(MediaCodecHelper.amlogicHevcLowLatencyStalls("c2.amlogic.hevc.decoder", HEVC, true, 34));
        assertFalse(MediaCodecHelper.amlogicHevcLowLatencyStalls("c2.amlogic.hevc.decoder", HEVC, false, 31));
        assertFalse(MediaCodecHelper.amlogicHevcLowLatencyStalls("c2.amlogic.avc.decoder", "video/avc", false, 34));
        assertFalse(MediaCodecHelper.amlogicHevcLowLatencyStalls("OMX.amlogic.hevc.decoder.awesome2", HEVC, false, 34));
        assertFalse(MediaCodecHelper.amlogicHevcLowLatencyStalls("c2.mtk.hevc.decoder", HEVC, false, 34));
        assertFalse(MediaCodecHelper.amlogicHevcLowLatencyStalls(null, HEVC, false, 34));
    }

    @Test
    public void amlogicHevcGetsNoLowLatencyKeys() {
        for (int tryNumber = 0; tryNumber < 3; tryNumber++) {
            MediaFormat format = configure("c2.amlogic.hevc.decoder", HEVC, tryNumber);
            assertFalse(format.containsKey("low-latency"));
            assertFalse(format.containsKey("vdec-lowlatency"));
            assertFalse(format.containsKey("vendor.low-latency.enable"));
        }
        assertTrue(configure("c2.amlogic.avc.decoder", "video/avc", 0).containsKey("low-latency"));
    }

    @Test
    public void snapdragonOutputsInDecodeOrder() {
        for (String decoder : new String[]{"c2.qti.hevc.decoder", "OMX.qcom.video.decoder.hevc"}) {
            for (int tryNumber = 0; tryNumber < 4; tryNumber++) {
                MediaFormat format = configure(decoder, HEVC, tryNumber);
                assertEquals(1, format.getInteger(PICTURE_ORDER));
                assertFalse(format.containsKey("vendor.qti-ext-dec-frame-drop.enable"));
            }
            // Later tries must really send fewer keys
            assertFalse(configure(decoder, HEVC, 4).containsKey(PICTURE_ORDER));
            assertFalse(configure(decoder, HEVC, 0).containsKey(MediaFormat.KEY_PRIORITY));
        }
    }

    @Test
    public void mediaTekQueueKeysOnlySkippedForAv1OnFireTv() {
        assertFalse(MediaCodecHelper.mtkQueueKeysAllowed("video/av01", true));
        assertTrue(MediaCodecHelper.mtkQueueKeysAllowed(HEVC, true));
        assertTrue(MediaCodecHelper.mtkQueueKeysAllowed("video/av01", false));

        // The Dimensity phone format stays as it was
        MediaFormat format = configure("c2.mtk.av1.decoder", "video/av01", 0);
        assertEquals(3, format.getInteger("vendor.mtk.vdec.input.max.queue.depth"));
        assertEquals(4, format.getInteger("vendor.mtk.vdec.buffer.fetch.timeout.ms.value"));
        assertEquals(1, format.getInteger("vendor.mtk.vdec.preload.frame.count"));
    }

    @Test
    public void anAmlogicDecoderThatKeepsHangingLosesTheLowLatencyKeys() {
        String box = "OMX.amlogic.hevc.decoder.awesome";
        MediaFormat before = configure(box, HEVC, 0);
        assertTrue(before.containsKey("vdec-lowlatency"));
        assertTrue(before.containsKey("vendor.low-latency.enable"));
        assertTrue(MediaCodecHelper.canDropLowLatency(box, HEVC));
        try {
            MediaCodecHelper.dropLowLatency(box);
            MediaFormat after = configure(box, HEVC, 0);
            assertFalse(after.containsKey("low-latency"));
            assertFalse(after.containsKey("vdec-lowlatency"));
            assertFalse(after.containsKey("vendor.low-latency.enable"));
            // Only once, and only that decoder
            assertFalse(MediaCodecHelper.canDropLowLatency(box, HEVC));
            assertTrue(configure("OMX.amlogic.avc.decoder.awesome", "video/avc", 0).containsKey("vdec-lowlatency"));
        } finally {
            MediaCodecHelper.forgetDroppedLowLatency();
        }
    }

    @Test
    public void onlyAmlogicOutsideFireTvCanLoseThem() {
        assertTrue(MediaCodecHelper.canDropLowLatency("OMX.amlogic.hevc.decoder.awesome", HEVC, false));
        assertFalse(MediaCodecHelper.canDropLowLatency("OMX.amlogic.hevc.decoder.awesome", HEVC, true));
        for (String other : new String[]{"c2.mtk.hevc.decoder", "OMX.MTK.VIDEO.DECODER.HEVC", "c2.realtek.hevc.decoder",
                "c2.qti.hevc.decoder", "OMX.Exynos.hevc.dec", "OMX.Nvidia.h265.decode"}) {
            assertFalse(other, MediaCodecHelper.canDropLowLatency(other, HEVC, false));
        }
        // Already goes without them
        assertFalse(MediaCodecHelper.canDropLowLatency("c2.amlogic.hevc.decoder", HEVC, false));
    }
}
