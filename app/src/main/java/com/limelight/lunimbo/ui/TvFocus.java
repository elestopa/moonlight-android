package com.limelight.lunimbo.ui;

import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.Window;
import android.widget.AbsListView;
import android.widget.AdapterView;
import android.widget.Button;
import android.widget.ListView;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.limelight.R;

/**
 * Diana focus style for TV, D-pad and gamepad.
 *
 * Before, the focused button in a dialog changed its text to black while the others stayed
 * white, which made it hard to tell which one was selected. Now the text keeps one colour and
 * the focused element gets a violet "aura": a translucent violet fill, a light violet border
 * and a small zoom. Touch keeps its ripple, so phones look almost the same.
 */
public final class TvFocus {
    private static final float BUTTON_FOCUS_SCALE = 1.08f;
    private static final float GRID_FOCUS_SCALE = 1.06f;
    private static final long ANIM_MS = 120;

    private TvFocus() {}

    /**
     * Applies the focus style to every button and list of a dialog that is already showing.
     * Safe to call with null and on any kind of dialog; it never throws.
     */
    public static <T extends Dialog> T style(T dialog) {
        if (dialog == null) {
            return null;
        }
        try {
            Window window = dialog.getWindow();
            if (window != null) {
                styleTree(window.getDecorView());
                DialogButtons.keepWhole(dialog);
            }
        } catch (Throwable ignored) {
            // A look-and-feel helper must never break a dialog.
        }
        return dialog;
    }

    private static void styleTree(View view) {
        if (view instanceof Button) {
            styleButton((Button) view);
        } else if (view instanceof ListView) {
            styleList((ListView) view);
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                styleTree(group.getChildAt(i));
            }
        }
    }

    /** Violet aura and zoom on focus; the text colour no longer flips between states. */
    public static void styleButton(Button button) {
        if (button == null || Boolean.TRUE.equals(button.getTag(R.id.diana_focus_styled))) {
            return;
        }
        button.setTag(R.id.diana_focus_styled, Boolean.TRUE);

        int left = button.getPaddingLeft(), top = button.getPaddingTop();
        int right = button.getPaddingRight(), bottom = button.getPaddingBottom();
        Drawable bg = button.getContext().getDrawable(R.drawable.diana_focus_button);
        if (bg != null) {
            button.setBackground(bg);
            button.setPadding(left, top, right, bottom);
        }
        lockTextColor(button);

        // Material buttons draw their own state overlay on top of the background
        button.setBackgroundTintList(null);
        button.setStateListAnimator(null);

        unclipParents(button, 3);
        View.OnFocusChangeListener previous = button.getOnFocusChangeListener();
        button.setOnFocusChangeListener((v, hasFocus) -> {
            zoom(v, hasFocus, BUTTON_FOCUS_SCALE);
            if (previous != null) {
                previous.onFocusChange(v, hasFocus);
            }
        });
        if (button.isFocused()) {
            zoom(button, true, BUTTON_FOCUS_SCALE);
        }
    }

    /** Floating and filled buttons keep their own look: a light border and the zoom say which one is focused. */
    public static void styleOwnLook(MaterialButton button) {
        if (button == null || Boolean.TRUE.equals(button.getTag(R.id.diana_focus_styled))) {
            return;
        }
        button.setTag(R.id.diana_focus_styled, Boolean.TRUE);
        int border = Math.round(3 * button.getResources().getDisplayMetrics().density);
        ColorStateList ownColor = button.getStrokeColor();
        int ownWidth = button.getStrokeWidth();
        if (button.isFocused()) {
            button.setStrokeColor(ColorStateList.valueOf(Color.WHITE));
            button.setStrokeWidth(border);
        }
        button.setOnFocusChangeListener((v, hasFocus) -> {
            button.setStrokeColor(hasFocus ? ColorStateList.valueOf(Color.WHITE) : ownColor);
            button.setStrokeWidth(hasFocus ? border : ownWidth);
            zoom(v, hasFocus, BUTTON_FOCUS_SCALE);
        });
    }

    /** Rows of dialog menus: violet rounded highlight, text keeps its colour. */
    public static void styleList(ListView list) {
        if (list == null || Boolean.TRUE.equals(list.getTag(R.id.diana_focus_styled))) {
            return;
        }
        list.setTag(R.id.diana_focus_styled, Boolean.TRUE);
        list.setSelector(R.drawable.diana_focus_list);
        list.setDrawSelectorOnTop(false);

        for (int i = 0; i < list.getChildCount(); i++) {
            lockRowText(list.getChildAt(i));
        }
        list.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
            @Override
            public void onChildViewAdded(View parent, View child) {
                lockRowText(child);
            }

            @Override
            public void onChildViewRemoved(View parent, View child) {
            }
        });
    }

    /**
     * PC and game grids: small zoom on the selected card, only while navigating with D-pad,
     * remote or gamepad. The violet ring comes from the grid's own drawables
     * (grid_card_focus, grid_pc_selector), which also avoid the blinking white box on TVs.
     */
    public static void styleGrid(AbsListView grid) {
        if (grid == null) {
            return;
        }
        try {
            grid.setClipChildren(false);

            final View[] zoomed = new View[1];
            grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    if (zoomed[0] != null && zoomed[0] != view) {
                        zoom(zoomed[0], false, GRID_FOCUS_SCALE);
                    }
                    if (view != null && !parent.isInTouchMode()) {
                        zoom(view, true, GRID_FOCUS_SCALE);
                    }
                    zoomed[0] = view;
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {
                    if (zoomed[0] != null) {
                        zoom(zoomed[0], false, GRID_FOCUS_SCALE);
                        zoomed[0] = null;
                    }
                }
            });
            grid.setOnFocusChangeListener((v, hasFocus) -> {
                if (!hasFocus && zoomed[0] != null) {
                    zoom(zoomed[0], false, GRID_FOCUS_SCALE);
                } else if (hasFocus && !v.isInTouchMode()) {
                    View selected = ((AbsListView) v).getSelectedView();
                    if (selected != null) {
                        zoom(selected, true, GRID_FOCUS_SCALE);
                        zoomed[0] = selected;
                    }
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static void lockRowText(View row) {
        if (row instanceof TextView) {
            lockTextColor((TextView) row);
        } else if (row instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) row;
            for (int i = 0; i < group.getChildCount(); i++) {
                lockRowText(group.getChildAt(i));
            }
        }
    }

    /**
     * Uses the unfocused text colour for every state, keeping only a dimmed one for disabled,
     * so the focused item no longer turns black.
     */
    private static void lockTextColor(TextView text) {
        ColorStateList colors = text.getTextColors();
        if (colors == null) {
            return;
        }
        int normal = colors.getColorForState(new int[]{android.R.attr.state_enabled}, colors.getDefaultColor());
        int disabled = (normal & 0x00FFFFFF) | 0x61000000;
        text.setTextColor(new ColorStateList(
                new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}},
                new int[]{disabled, normal}));
    }

    private static void zoom(View v, boolean in, float scale) {
        float target = in ? scale : 1f;
        v.animate().cancel();
        v.animate().scaleX(target).scaleY(target).translationZ(in ? 6f : 0f)
                .setDuration(ANIM_MS).start();
    }

    private static void unclipParents(View v, int levels) {
        ViewParent parent = v.getParent();
        while (levels-- > 0 && parent instanceof ViewGroup) {
            ((ViewGroup) parent).setClipChildren(false);
            ((ViewGroup) parent).setClipToPadding(false);
            parent = parent.getParent();
        }
    }
}
