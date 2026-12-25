package com.limelight.lunimbo.ui;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.preference.PreferenceManager;
import android.provider.Settings;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.setup.DeviceClass;

/**
 * Warns once per stream start, on TVs, when a built-in Miracast / screen mirroring receiver is
 * installed and enabled. These receivers keep Wi-Fi Direct listening for phones even when
 * nobody is mirroring, which takes the Wi-Fi radio off the network for a moment every second or
 * so. On a TCL G10 (com.tcl.miracast) that caused 100-450 ms ping spikes and visible stutter;
 * stopping the receiver brought the stream from ~51 to ~59 fps.
 *
 * It's shown only while the receiver can run: installed, enabled and not force-stopped
 * (ApplicationInfo.FLAG_STOPPED). After "Force stop" in its app info page it stays quiet until
 * someone opens it again from the TV, so the notice doesn't come back after that.
 */
public final class MiracastNotice {
    private MiracastNotice() {}

    private static final String PREF_DISMISSED = "miracast_notice_dismissed";

    // Built-in receivers. com.tcl.miracast was verified on a TCL G10 (Android 14). Each entry
    // must also be listed in <queries> in the manifest to be visible on Android 11+.
    private static final String[] RECEIVER_PACKAGES = {
            "com.tcl.miracast",
    };

    private static String findEnabledReceiver(Context context) {
        PackageManager pm = context.getPackageManager();
        for (String pkg : RECEIVER_PACKAGES) {
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                // FLAG_STOPPED: force-stopped, so not listening (verified on the TCL G10)
                if (ai.enabled && (ai.flags & ApplicationInfo.FLAG_STOPPED) == 0) {
                    return pkg;
                }
            } catch (PackageManager.NameNotFoundException ignored) {
            } catch (Throwable t) {
                LimeLog.info("MiracastNotice: check of " + pkg + " failed: " + t);
            }
        }
        return null;
    }

    public static void maybeShow(final Activity activity) {
        try {
            if (activity == null || activity.isFinishing() || !DeviceClass.isTv(activity)) {
                return;
            }
            final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
            if (prefs.getBoolean(PREF_DISMISSED, false)) {
                return;
            }
            final String pkg = findEnabledReceiver(activity);
            if (pkg == null) {
                return;
            }
            LimeLog.info("MiracastNotice: screen mirroring receiver enabled: " + pkg);

            TvFocus.style(new AlertDialog.Builder(activity)
                    .setTitle(R.string.miracast_notice_title)
                    .setMessage(R.string.miracast_notice_message)
                    .setPositiveButton(R.string.miracast_notice_open_settings, (d, w) -> openSettings(activity, pkg))
                    .setNeutralButton(R.string.miracast_notice_dont_show, (d, w) ->
                            prefs.edit().putBoolean(PREF_DISMISSED, true).apply())
                    .setNegativeButton(android.R.string.ok, null)
                    .show());
        } catch (Throwable t) {
            LimeLog.info("MiracastNotice: not shown: " + t);
        }
    }

    // The receiver's app info page, where "Force stop" is; otherwise the general settings
    private static void openSettings(Activity activity, String pkg) {
        Intent[] candidates = {
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + pkg)),
                new Intent(Settings.ACTION_SETTINGS),
        };
        for (Intent intent : candidates) {
            if (intent == null) {
                continue;
            }
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                activity.startActivity(intent);
                return;
            } catch (Throwable ignored) {}
        }
    }

    // TCL's own screen of the receiver. Opening it starts the receiver again after a force stop.
    private static final String TCL_PACKAGE = "com.tcl.miracast";
    private static final String TCL_MAIN_MENU = "com.tcl.miracast.test.MAINMENU";

    /**
     * Settings > "Turn screen mirroring back on" (experimental): the intent that starts the TCL
     * receiver again, or null on TVs without it. Not yet tried while mirroring a real phone.
     */
    public static Intent reactivateIntent(Context context) {
        try {
            Intent intent = new Intent(TCL_MAIN_MENU).setPackage(TCL_PACKAGE);
            if (!context.getPackageManager().queryIntentActivities(intent, 0).isEmpty()) {
                return intent;
            }
        } catch (Throwable t) {
            LimeLog.info("MiracastNotice: " + t);
        }
        return null;
    }
}
