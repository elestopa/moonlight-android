package com.limelight.lunimbo.video;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.content.Context;
import android.os.PerformanceHintManager;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@Config(sdk = {33})
@RunWith(RobolectricTestRunner.class)
public class DecodeHintsTest {
    private final Context context = mock(Context.class);
    private final PerformanceHintManager phm = mock(PerformanceHintManager.class);
    private final PerformanceHintManager.Session session = mock(PerformanceHintManager.Session.class);
    private final DecodeHints hints = new DecodeHints();

    @Before
    public void aDeviceWithHints() {
        when(context.getSystemService(PerformanceHintManager.class)).thenReturn(phm);
        when(phm.getPreferredUpdateRateNanos()).thenReturn(1_000_000L);
        when(phm.createHintSession(any(), anyLong())).thenReturn(session);
    }

    @Test
    public void theTargetIsOneFrame() {
        hints.open(context, 120);
        verify(phm).createHintSession(any(), eq(8_333_333L));
        hints.report(7_000_000L);
        verify(session).reportActualWorkDuration(7_000_000L);
    }

    @Test
    public void impossibleTimesAreNotReported() {
        hints.open(context, 0);
        verify(phm).createHintSession(any(), eq(16_666_666L));
        hints.report(0);
        hints.report(1_000_000_000L);
        verify(session, never()).reportActualWorkDuration(anyLong());
    }

    @Test
    public void nothingIsReportedOnceClosed() {
        hints.open(context, 60);
        hints.close();
        hints.report(5_000_000L);
        hints.close();
        verify(session).close();
        verify(session, never()).reportActualWorkDuration(anyLong());
    }

    @Test
    public void withoutSupportThereIsNoSession() {
        when(phm.getPreferredUpdateRateNanos()).thenReturn(-1L);
        hints.open(context, 60);
        hints.report(5_000_000L);
        hints.close();
        verify(phm, never()).createHintSession(any(), anyLong());
    }
}
