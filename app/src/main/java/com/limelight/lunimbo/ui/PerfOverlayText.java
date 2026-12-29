package com.limelight.lunimbo.ui;

import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.limelight.preferences.PreferenceConfiguration;

/** Writes the on-screen stats without making the whole window lay out again every second. */
public final class PerfOverlayText {
    private final View overlay;
    private final TextView lite;
    private final TextView big;
    private final PreferenceConfiguration prefConfig;

    /** The sizes in the layout: the stats never get smaller than that. */
    private final float liteBasePx, bigBasePx;

    /** The room the last text was fitted to: with another one, the size starts again. */
    private float fittedWidth, fittedHeight;

    private String lastText;
    private final Runnable updater = new Runnable() {
        @Override
        public void run() {
            String text = lastText;
            if (text != null) {
                TextView box = prefConfig.enablePerfOverlayLite ? lite : big;
                shrinkToFit(box, prefConfig.enablePerfOverlayLite ? liteBasePx : bigBasePx, text);
                setTextWithoutRelayout(box, text);
            }
        }
    };

    public PerfOverlayText(View overlay, TextView lite, TextView big, PreferenceConfiguration prefConfig) {
        this.overlay = overlay;
        this.lite = lite;
        this.big = big;
        this.prefConfig = prefConfig;
        liteBasePx = lite.getTextSize();
        bigBasePx = big.getTextSize();
        if (prefConfig.perfOverlaySize > 100) {
            lite.setTextSize(TypedValue.COMPLEX_UNIT_PX, liteBasePx * prefConfig.perfOverlaySize / 100f);
            big.setTextSize(TypedValue.COMPLEX_UNIT_PX, bigBasePx * prefConfig.perfOverlaySize / 100f);
        }
    }

    /** With large text, a long line or the full list may not fit: then as large as it does. */
    private void shrinkToFit(TextView tv, float basePx, String text) {
        // Hidden as a whole in picture-in-picture, where the window is tiny
        if (prefConfig.perfOverlaySize <= 100 || tv.getVisibility() != View.VISIBLE ||
                overlay.getVisibility() != View.VISIBLE) {
            return;
        }
        // Room for the margins and the slack of the box
        float room = 28 * tv.getResources().getDisplayMetrics().density;
        shrinkToFit(tv, basePx, text, overlay.getWidth() - room, overlay.getRootView().getHeight() - room);
    }

    void shrinkToFit(TextView tv, float basePx, String text, float maxWidth, float maxHeight) {
        if (maxWidth != fittedWidth || maxHeight != fittedHeight) {
            // The window changed (split screen, rotation): what didn't fit before may fit now
            fittedWidth = maxWidth;
            fittedHeight = maxHeight;
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, basePx * prefConfig.perfOverlaySize / 100f);
        }
        float px = tv.getTextSize();
        String[] lines = text.split("\n");
        float fitting = fittingSize(px, basePx, widest(tv, lines) + tv.getCompoundPaddingLeft() + tv.getCompoundPaddingRight(),
                maxWidth, lines.length * tv.getLineHeight(), maxHeight);
        if (fitting < px) {
            tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, fitting);
        }
    }

    static float fittingSize(float px, float basePx, float width, float maxWidth, float height, float maxHeight) {
        if (maxWidth <= 0 || maxHeight <= 0) {
            // Not laid out yet
            return px;
        }
        float over = Math.max(width / maxWidth, height / maxHeight);
        return over <= 1 ? px : Math.max(basePx, px / over);
    }

    private static int widest(TextView tv, String[] lines) {
        int widest = 0;
        for (String line : lines) {
            widest = Math.max(widest, (int) Math.ceil(tv.getPaint().measureText(line)));
        }
        return widest;
    }

    /** Called about once a second from a background thread. */
    public void update(String text) {
        // Skip if nothing changed
        if (text.equals(lastText)) {
            return;
        }
        lastText = text;
        overlay.removeCallbacks(updater);
        overlay.post(updater);
    }

    // A wrap_content TextView asks the whole window to lay out again on every setText(),
    // and on the Fire TV that relayout lands on top of the video. Pin the box to the
    // widest text seen so far: then a new number only redraws the box itself, and the
    // window is laid out again only when the text gets wider (or gains a line).
    private static void setTextWithoutRelayout(TextView tv, String text) {
        if (tv.getVisibility() != View.VISIBLE) {
            tv.setText(text);
            return;
        }
        int needed = widest(tv, text.split("\n")) + tv.getCompoundPaddingLeft() + tv.getCompoundPaddingRight();

        ViewGroup.LayoutParams lp = tv.getLayoutParams();
        if (lp.width == ViewGroup.LayoutParams.WRAP_CONTENT || lp.width < needed) {
            // A little slack so the box doesn't grow again for one extra digit
            lp.width = needed + (int) (8 * tv.getResources().getDisplayMetrics().density);
            tv.setLayoutParams(lp);
        }
        tv.setText(text);
    }
}
