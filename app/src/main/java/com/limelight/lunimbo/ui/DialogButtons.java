package com.limelight.lunimbo.ui;

import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/**
 * Keeps the buttons of a dialog whole when its text is long.
 *
 * Buttons that don't fit in one row are stacked, and with a long text Android only guarantees the
 * first of them and a strip of the second: the text takes the rest of the screen and the others are
 * cut at the bottom, reached by scrolling a panel that doesn't look like one. Asking for the height
 * they need makes the text, which does scroll, give way instead.
 */
final class DialogButtons {
    private DialogButtons() {}

    /** The dialog must be showing. Does nothing if its layout isn't the usual one. */
    static void keepWhole(Dialog dialog) {
        View button = null;
        for (int id : new int[] {android.R.id.button1, android.R.id.button2, android.R.id.button3}) {
            if (button == null) {
                button = dialog.findViewById(id);
            }
        }
        if (button == null || !(button.getParent() instanceof LinearLayout)) {
            return;
        }
        final LinearLayout bar = (LinearLayout) button.getParent();
        if (!(bar.getParent() instanceof ScrollView)) {
            return;
        }
        final ScrollView panel = (ScrollView) bar.getParent();
        // Again after each layout: whether they are stacked changes with the width
        bar.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            // On a low screen the text needs some room too
            int limit = panel.getResources().getDisplayMetrics().heightPixels / 2;
            int wanted = Math.min(limit, heightOf(bar) + panel.getPaddingTop() + panel.getPaddingBottom());
            if (panel.getMinimumHeight() != wanted) {
                // Not from inside the layout, where asking for another one can be lost
                panel.post(() -> panel.setMinimumHeight(wanted));
            }
        });
        bar.requestLayout();
    }

    /** What the buttons take. Not the height of the bar: it stretches to fill the panel. */
    private static int heightOf(LinearLayout bar) {
        boolean stacked = bar.getOrientation() == LinearLayout.VERTICAL;
        int height = 0;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getVisibility() == View.GONE) {
                continue;
            }
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) child.getLayoutParams();
            int own = child.getMeasuredHeight() + lp.topMargin + lp.bottomMargin;
            height = stacked ? height + own : Math.max(height, own);
        }
        return height + bar.getPaddingTop() + bar.getPaddingBottom();
    }
}
