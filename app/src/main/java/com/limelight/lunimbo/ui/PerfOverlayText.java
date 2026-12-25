package com.limelight.lunimbo.ui;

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

    private String lastText;
    private final Runnable updater = new Runnable() {
        @Override
        public void run() {
            String text = lastText;
            if (text != null) {
                setTextWithoutRelayout(prefConfig.enablePerfOverlayLite ? lite : big, text);
            }
        }
    };

    public PerfOverlayText(View overlay, TextView lite, TextView big, PreferenceConfiguration prefConfig) {
        this.overlay = overlay;
        this.lite = lite;
        this.big = big;
        this.prefConfig = prefConfig;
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
        int needed = 0;
        for (String line : text.split("\n")) {
            needed = Math.max(needed, (int) Math.ceil(tv.getPaint().measureText(line)));
        }
        needed += tv.getCompoundPaddingLeft() + tv.getCompoundPaddingRight();

        ViewGroup.LayoutParams lp = tv.getLayoutParams();
        if (lp.width == ViewGroup.LayoutParams.WRAP_CONTENT || lp.width < needed) {
            // A little slack so the box doesn't grow again for one extra digit
            lp.width = needed + (int) (8 * tv.getResources().getDisplayMetrics().density);
            tv.setLayoutParams(lp);
        }
        tv.setText(text);
    }
}
