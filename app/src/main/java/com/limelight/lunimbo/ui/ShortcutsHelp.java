package com.limelight.lunimbo.ui;

import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import androidx.preference.PreferenceManager;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.ContextThemeWrapper;
import android.widget.ScrollView;
import android.widget.TextView;

import com.limelight.R;
import com.limelight.lunimbo.setup.DeviceClass;

/**
 * "Help: shortcuts and settings": every gamepad, TV remote, keyboard and touch shortcut, plus a
 * one-line explanation of the settings that matter most.
 * <p>
 * A dialog and not an activity, so it can be opened from the game menu without stopping the
 * stream. Same scrolling text as DeviceSetup: on a Fire TV it's taller than the dialog, and the
 * D-pad only scrolls it if the ScrollView itself takes focus.
 */
public final class ShortcutsHelp {

    private ShortcutsHelp() {}

    public static void show(Context context) {
        Context themed = new ContextThemeWrapper(context, context.getApplicationInfo().theme);

        SpannableStringBuilder text = new SpannableStringBuilder();
        boolean shortcutsOn = PreferenceManager.getDefaultSharedPreferences(context)
                .getBoolean("checkbox_gamepad_shortcuts", true);
        section(context, text, R.string.shortcuts_section_gamepad, R.string.shortcuts_gamepad);
        if (!shortcutsOn) {
            text.append(context.getString(R.string.shortcuts_help_disabled_note)).append("\n\n");
        }
        section(context, text, R.string.shortcuts_section_remote, R.string.shortcuts_remote);
        section(context, text, R.string.shortcuts_section_keyboard, R.string.shortcuts_keyboard);
        section(context, text, R.string.shortcuts_section_touch, R.string.shortcuts_touch);
        section(context, text, R.string.shortcuts_section_settings, R.string.shortcuts_settings);

        int pad = Math.round(20 * context.getResources().getDisplayMetrics().density);
        TextView view = new TextView(themed);
        view.setText(trimEnd(text));
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        view.setPadding(pad, pad / 2, pad, pad / 2);
        view.setFocusable(false);
        ScrollView scroll = new ScrollView(themed);
        scroll.setFocusable(true);
        if (DeviceClass.isTv(context)) {
            scroll.setFocusableInTouchMode(true);
        }
        scroll.addView(view);

        AlertDialog dialog = new AlertDialog.Builder(themed)
                .setTitle(R.string.shortcuts_help_title)
                .setView(scroll)
                .setPositiveButton(R.string.shortcuts_help_close, null)
                .create();
        // Start on the text so the D-pad scrolls it right away; at the end, Down reaches the button
        dialog.setOnShowListener(d -> scroll.requestFocus());
        dialog.show();
    }

    private static void section(Context context, SpannableStringBuilder out, int title, int body) {
        int start = out.length();
        out.append(context.getString(title));
        out.setSpan(new StyleSpan(Typeface.BOLD), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        out.setSpan(new RelativeSizeSpan(1.1f), start, out.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        out.append('\n').append(context.getString(body)).append("\n\n");
    }

    private static CharSequence trimEnd(SpannableStringBuilder s) {
        int end = s.length();
        while (end > 0 && s.charAt(end - 1) == '\n') {
            end--;
        }
        return s.subSequence(0, end);
    }
}
