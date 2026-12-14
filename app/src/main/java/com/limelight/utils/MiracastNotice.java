package com.limelight.utils;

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

/**
 * Warns once per stream start, on TVs, when a built-in Miracast / screen mirroring receiver is
 * installed and enabled. These receivers keep Wi-Fi Direct listening for phones even when
 * nobody is mirroring, which takes the Wi-Fi radio off the network for a moment every second or
 * so. On a TCL G10 (com.tcl.miracast) that caused 100-450 ms ping spikes and visible stutter;
 * stopping the receiver brought the stream from ~51 to ~59 fps.
 *
 * Detection is only "installed and enabled", which is cheap but can't tell whether the receiver
 * is listening right now, so the notice is non-blocking and can be turned off.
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
                if (ai.enabled) {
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

    // Tries the receiver's own screen, then the system cast settings, then its app info page,
    // then the general settings.
    private static void openSettings(Activity activity, String pkg) {
        Intent[] candidates = {
                activity.getPackageManager().getLeanbackLaunchIntentForPackage(pkg),
                activity.getPackageManager().getLaunchIntentForPackage(pkg),
                new Intent(Settings.ACTION_CAST_SETTINGS),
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
}
