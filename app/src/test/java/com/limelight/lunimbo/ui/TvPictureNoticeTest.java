package com.limelight.lunimbo.ui;

import org.junit.Test;

import static org.junit.Assert.*;

public class TvPictureNoticeTest {
    @Test
    public void onlyOnTvsThatDoNotReportALowLatencyMode() {
        assertTrue(TvPictureNotice.needed(true, 34, false, false));
        assertFalse(TvPictureNotice.needed(true, 34, true, false));
        assertFalse(TvPictureNotice.needed(false, 34, false, false));
    }

    @Test
    public void beforeAndroid11AnAppCannotAsk() {
        assertTrue(TvPictureNotice.needed(true, 29, false, false));
        assertTrue(TvPictureNotice.needed(true, 29, true, false));
    }

    @Test
    public void neverAdvisesGameModeWhereItCorruptsThePicture() {
        assertFalse(TvPictureNotice.needed(true, 34, false, true));
    }
}
