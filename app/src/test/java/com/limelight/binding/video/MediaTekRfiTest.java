package com.limelight.binding.video;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

// MediaCodecHelper reads android.os.Build when it loads
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 34)
public class MediaTekRfiTest {
    @Test
    public void onlyPowerVrGe8Hangs() {
        assertTrue(MediaCodecHelper.mediaTekHevcRfiHangs("PowerVR Rogue GE8320"));
        assertTrue(MediaCodecHelper.mediaTekHevcRfiHangs("PowerVR Rogue GE8100"));
        assertFalse(MediaCodecHelper.mediaTekHevcRfiHangs("PowerVR Rogue GE9215"));
        assertFalse(MediaCodecHelper.mediaTekHevcRfiHangs("PowerVR Rogue GX6250"));
        assertFalse(MediaCodecHelper.mediaTekHevcRfiHangs("PowerVR B-Series BXM-8-256"));
        assertFalse(MediaCodecHelper.mediaTekHevcRfiHangs("Mali-G615 MC6"));
        assertFalse(MediaCodecHelper.mediaTekHevcRfiHangs(null));
    }
}
