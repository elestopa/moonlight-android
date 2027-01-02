package com.limelight.lunimbo.video;

import static org.junit.Assert.*;

import com.limelight.lunimbo.video.OutputModes.Mode;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class OutputModesTest {
    private static final Mode UHD60 = new Mode(1, 3840, 2160, 60);
    private static final Mode FHD60 = new Mode(2, 1920, 1080, 60);
    private static final Mode FHD120 = new Mode(3, 1920, 1080, 119.88f);
    /** A box with HDMI 2.0 on a 120 Hz monitor or TV */
    private static final List<Mode> BOX = Arrays.asList(UHD60, FHD60, FHD120);

    @Test
    public void aBoxGoesDownTo1080pFor120() {
        assertSame(FHD120, OutputModes.pick(BOX, UHD60, 1920, 1080, 120));
        assertSame(FHD120, OutputModes.pick(BOX, FHD60, 1920, 1080, 120));
        // 1440p and 4K have no 120 Hz there
        assertNull(OutputModes.pick(BOX, UHD60, 2560, 1440, 120));
        assertEquals(60, OutputModes.maxHz(BOX, 3840, 2160), 0);
        assertEquals(60, OutputModes.maxHz(BOX, 2560, 1440), 0);
        assertEquals(119.88f, OutputModes.maxHz(BOX, 1920, 1080), 0);
    }

    @Test
    public void staysWhereItIsWhenThatIsEnough() {
        assertNull(OutputModes.pick(BOX, FHD120, 1920, 1080, 120));
        assertNull(OutputModes.pick(BOX, UHD60, 1920, 1080, 60));
        assertNull(OutputModes.pick(Arrays.asList(UHD60, FHD60), UHD60, 1920, 1080, 120));
        assertEquals(0, OutputModes.maxHz(Arrays.asList(FHD60, FHD120), 3840, 2160), 0);
    }

    @Test
    public void keepsTheSizeAndTheLowestRateThatIsEnough() {
        Mode uhd120 = new Mode(4, 3840, 2160, 120), uhd144 = new Mode(5, 3840, 2160, 144);
        assertSame(uhd120, OutputModes.pick(Arrays.asList(FHD120, uhd144, uhd120, UHD60), UHD60, 1920, 1080, 120));
        // Declared in portrait
        Mode portrait = new Mode(6, 1080, 1920, 120);
        assertSame(portrait, OutputModes.pick(Arrays.asList(FHD60, portrait), FHD60, 1920, 1080, 120));
    }
}
