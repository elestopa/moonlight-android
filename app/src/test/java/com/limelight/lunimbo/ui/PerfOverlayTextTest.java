package com.limelight.lunimbo.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.limelight.preferences.PreferenceConfiguration;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class PerfOverlayTextTest {
    private final PreferenceConfiguration prefs = new PreferenceConfiguration();
    private TextView lite;
    private TextView big;
    private PerfOverlayText overlay;

    @Before
    public void createBoxes() {
        Activity activity = Robolectric.buildActivity(Activity.class).setup().get();
        FrameLayout root = new FrameLayout(activity);
        lite = new TextView(activity);
        big = new TextView(activity);
        for (TextView box : new TextView[] {lite, big}) {
            root.addView(box, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        activity.setContentView(root);
        overlay = new PerfOverlayText(root, lite, big, prefs);
    }

    private void show(String text) {
        overlay.update(text);
        ShadowLooper.idleMainLooper();
    }

    @Test
    public void writesInTheChosenBox() {
        prefs.enablePerfOverlayLite = true;
        show("60 fps");
        assertEquals("60 fps", lite.getText().toString());
        assertEquals("", big.getText().toString());

        prefs.enablePerfOverlayLite = false;
        show("59 fps");
        assertEquals("59 fps", big.getText().toString());
        assertEquals("60 fps", lite.getText().toString());
    }

    @Test
    public void theBoxOnlyGrows() {
        show("a much longer line of stats 1234567890");
        int width = big.getLayoutParams().width;
        assertTrue(width > 0);
        show("1");
        assertEquals("1", big.getText().toString());
        assertEquals(width, big.getLayoutParams().width);
    }

    @Test
    public void aHiddenBoxIsNotPinned() {
        big.setVisibility(View.GONE);
        show("60 fps");
        assertEquals("60 fps", big.getText().toString());
        assertEquals(ViewGroup.LayoutParams.WRAP_CONTENT, big.getLayoutParams().width);
    }

    @Test
    public void theChosenSizeAppliesToBothBoxes() {
        float lite1 = lite.getTextSize(), big1 = big.getTextSize();
        prefs.perfOverlaySize = 150;
        new PerfOverlayText((View) lite.getParent(), lite, big, prefs);
        assertEquals(lite1 * 1.5f, lite.getTextSize(), 0.01f);
        assertEquals(big1 * 1.5f, big.getTextSize(), 0.01f);
    }

    @Test
    public void largeTextShrinksUntilItFitsButNeverBelowNormal() {
        assertEquals(20, PerfOverlayText.fittingSize(20, 10, 500, 1000, 20, 500), 0);
        assertEquals(16, PerfOverlayText.fittingSize(20, 10, 1250, 1000, 20, 500), 0.01f);
        assertEquals(16, PerfOverlayText.fittingSize(20, 10, 500, 1000, 625, 500), 0.01f);
        assertEquals(10, PerfOverlayText.fittingSize(20, 10, 5000, 1000, 20, 500), 0);
        // Before the first layout there is nothing to compare with
        assertEquals(20, PerfOverlayText.fittingSize(20, 10, 500, -28, 20, 500), 0);
    }

    @Test
    public void largeTextComesBackWhenThereIsRoomAgain() {
        float normal = big.getTextSize();
        prefs.perfOverlaySize = 200;
        PerfOverlayText large = new PerfOverlayText((View) big.getParent(), lite, big, prefs);
        String text = "60 fps\n12 ms\n0 %";
        large.shrinkToFit(big, normal, text, 10000, 1);
        assertEquals(normal, big.getTextSize(), 0.01f);
        large.shrinkToFit(big, normal, text, 10000, 10000);
        assertEquals(normal * 2, big.getTextSize(), 0.01f);
    }
}
