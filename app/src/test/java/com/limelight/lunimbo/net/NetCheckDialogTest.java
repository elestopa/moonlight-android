package com.limelight.lunimbo.net;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.limelight.R;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Arrays;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class NetCheckDialogTest {
    @Test
    public void everyAnswerHasItsTextAndNumbers() {
        Context c = ApplicationProvider.getApplicationContext();
        float[] ms = new float[NetCheck.STEPS];
        Arrays.fill(ms, 4);
        ms[10] = 90;
        NetCheck.Path pc = new NetCheck.Path(ms), silent = new NetCheck.Path(NetCheck.noAnswers());
        for (NetCheck.Verdict v : NetCheck.Verdict.values()) {
            for (String network : new String[]{"wifi", "ethernet"}) {
                assertFalse(c.getString(NetCheckDialog.title(v, network)).isEmpty());
                String message = NetCheckDialog.message(c, v, silent, pc, network);
                assertFalse(message.contains("NaN"));
                if (v != NetCheck.Verdict.NO_PC) {
                    assertTrue(message.contains(c.getString(R.string.net_check_pc_line, 4f, 1)));
                    assertTrue(message.contains(c.getString(R.string.net_check_router_line_silent)));
                }
            }
        }
    }
}
