package com.limelight.lunimbo.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.Display;

import androidx.preference.PreferenceManager;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.session.TclGameMode;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.lunimbo.setup.DeviceSetup;

/**
 * Says once, on TVs, how to turn off motion smoothing and the rest of the picture processing by hand.
 *
 * An app can't turn it off: it can only ask ({@link com.limelight.lunimbo.session.StreamWindow}), and
 * the TV decides. Where Android says the screen has a low latency mode to switch to, there is nothing
 * to tell; that is a promise of the TV, not proof that every effect goes off.
 */
public final class TvPictureNotice {
    private TvPictureNotice() {}

    static final String SHOWN_PREF = "lunimbo_tv_picture_shown";

    /** Before Android 11 an app can't even ask, so there the answer is always yes. */
    static boolean needed(boolean tv, int sdk, boolean lowLatencySupported, boolean gameModeCorrupts) {
        // On a TCL whose game mode corrupts the picture, advising it would do harm
        return tv && !gameModeCorrupts && !(sdk >= Build.VERSION_CODES.R && lowLatencySupported);
    }

    private static boolean lowLatencySupported(Activity activity) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return false;
        }
        Display display = activity.getWindowManager().getDefaultDisplay();
        return display != null && display.isMinimalPostProcessingSupported();
    }

    /** True if it showed it. */
    public static boolean maybeShow(Activity activity) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        if (prefs.getBoolean(SHOWN_PREF, false) ||
                !needed(DeviceClass.isTv(activity), Build.VERSION.SDK_INT, lowLatencySupported(activity),
                        TclGameMode.corrupts(TclGameMode.firmware(), 3840, 2160))) {
            return false;
        }
        LimeLog.info("TvPictureNotice: the screen doesn't report a low latency mode");
        show(activity);
        prefs.edit().putBoolean(SHOWN_PREF, true).apply();
        return true;
    }

    static void show(Activity activity) {
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.tv_picture_notice_title)
                .setMessage(R.string.tv_picture_notice)
                .setPositiveButton(android.R.string.ok, null)
                .create();
        // A stray touch when leaving the stream must not close it unread
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
    }
}
