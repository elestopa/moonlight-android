package com.limelight.lunimbo.setup;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.input.ControllerHandler;
import com.limelight.lunimbo.stats.SessionStats;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.nvstream.http.ComputerDetails;
import com.limelight.preferences.PreferenceConfiguration;

/**
 * What somebody who has never done this trips over between installing Lunimbo and the first game:
 * preparing the PC, where the PIN goes, what the game list is, Apollo's permissions and having
 * nothing to play with on a phone.
 */
public final class NewPcHelp {
    private NewPcHelp() {}

    private static final String INTRO_SHOWN_PREF = "lunimbo_game_list_intro_shown";
    private static final String PERMISSION_TOLD_PREF_PREFIX = "lunimbo_permission_told_";
    static final String CONTROLS_ASKED_PREF = "lunimbo_controls_asked";

    /** What was already said here. It holds the PC's id, and another device has yet to say it. */
    static boolean belongsToDevice(String key) {
        return key.equals(INTRO_SHOWN_PREF) || key.equals(CONTROLS_ASKED_PREF) ||
                key.startsWith(PERMISSION_TOLD_PREF_PREFIX);
    }

    // Apollo's permission bits, listed in ComputerDetails
    private static final int CONTROLLER = 0x00000100, TOUCH = 0x00000200, MOUSE = 0x00000800, KEYBOARD = 0x00001000;
    private static final int PLAY = CONTROLLER | MOUSE | KEYBOARD;
    private static final int LAUNCH = 0x04000000;

    /** How to prepare the PC, step by step, inside the app: also for a TV without a browser. */
    public static void showPcGuide(Activity activity) {
        if (activity.isFinishing()) {
            return;
        }
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        TextView text = new TextView(activity);
        text.setText(R.string.pc_guide);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        text.setPadding(pad, pad / 2, pad, pad / 2);
        // Scrolls with the D-pad, like FirstSteps
        ScrollView scroll = new ScrollView(activity);
        scroll.setFocusable(true);
        scroll.addView(text);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.pc_guide_title)
                .setView(scroll)
                .setPositiveButton(R.string.first_steps_close, null)
                .create();
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
    }

    /** The PIN, big, and where to type it. */
    public static CharSequence pinMessage(Context context, String pin) {
        SpannableStringBuilder text = new SpannableStringBuilder(context.getString(R.string.pair_pairing_msg)).append("\n\n");
        int start = text.length();
        text.append(pin);
        text.setSpan(new RelativeSizeSpan(2.5f), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text.append("\n\n").append(context.getString(R.string.pair_pairing_help));
    }

    /**
     * Apollo gives every permission to the first device paired, and only "look" to the rest: they
     * can't open games, or can't control them. Sunshine doesn't say anything, and 0 is what Apollo
     * answers when it doesn't know who asks.
     */
    static boolean lacksPermission(int permission) {
        return permission > 0 && ((permission & LAUNCH) == 0 || (permission & PLAY) != PLAY);
    }

    /** With the game list on screen. True if it showed something. */
    public static boolean maybeShowOnGameList(Activity activity, ComputerDetails pc, boolean newlyPaired) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return false;
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        if (lacksPermission(pc.permission)) {
            // Once for each set of permissions: it may be on purpose, for a child or a friend
            String key = PERMISSION_TOLD_PREF_PREFIX + pc.uuid;
            if (prefs.getInt(key, 0) == pc.permission) {
                return false;
            }
            prefs.edit().putInt(key, pc.permission).apply();
            LimeLog.info("NewPcHelp: missing permissions in Apollo, 0x" + Integer.toHexString(pc.permission));
            show(activity, R.string.apollo_permission_title, activity.getString((pc.permission & LAUNCH) == 0 ?
                    R.string.apollo_permission_launch : R.string.apollo_permission_play) + "\n\n" +
                    activity.getString(R.string.apollo_permission_steps));
            return true;
        }
        if (newlyPaired && !prefs.getBoolean(INTRO_SHOWN_PREF, false)) {
            prefs.edit().putBoolean(INTRO_SHOWN_PREF, true).apply();
            show(activity, R.string.game_list_intro_title, activity.getString(R.string.game_list_intro));
            return true;
        }
        return false;
    }

    private static void show(Activity activity, int title, String message) {
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton(R.string.device_setup_ok, null)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
    }

    /**
     * Runs {@code start}. Before the first game on a phone or tablet with no gamepad, keyboard or
     * mouse, asks once whether to put a gamepad on the screen: otherwise the game shows up and
     * nothing seems to work.
     */
    public static void askControlsThen(Activity activity, Runnable start) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        if (prefs.getBoolean(CONTROLS_ASKED_PREF, false) || !SessionStats.isFirstTry(activity) ||
                DeviceClass.isTv(activity) ||
                !activity.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) ||
                PreferenceConfiguration.readPreferences(activity).onscreenController ||
                activity.getResources().getConfiguration().keyboard == Configuration.KEYBOARD_QWERTY ||
                ControllerHandler.getAttachedControllerMask(activity) != 0) {
            start.run();
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.controls_ask_title)
                .setMessage(R.string.controls_ask)
                .setPositiveButton(R.string.controls_ask_show, (d, w) -> {
                    PreferenceConfiguration.showOnscreenController(prefs.edit().putBoolean(CONTROLS_ASKED_PREF, true)).apply();
                    start.run();
                })
                .setNegativeButton(R.string.controls_ask_touch, (d, w) -> {
                    prefs.edit().putBoolean(CONTROLS_ASKED_PREF, true).apply();
                    start.run();
                })
                .create();
        dialog.setCanceledOnTouchOutside(false);
        dialog.show();
        TvFocus.style(dialog);
    }
}
