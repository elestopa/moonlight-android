package com.limelight.lunimbo.update;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;

import com.limelight.BuildConfig;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.lunimbo.setup.FirstSteps;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.utils.HelpLauncher;

/**
 * Short summary of what changed, shown once after an update and always in Settings > Others.
 * The notice before updating (UpdateChecker) shows the release notes; this one is compiled in, so it
 * needs no network and follows the language of the app.
 *
 * For each release with something to tell: write whats_new_text (both languages, few lines, a TV
 * can't show more) and change EDITION. With the same EDITION the summary doesn't come up again.
 */
public final class WhatsNew {
    static final String EDITION = "2026-12-27";

    static final String PREFS = "lunimbo_whats_new";
    static final String KEY_SEEN = "seen_edition";

    private WhatsNew() {}

    /** Call when one of our main screens comes to the front. True if it was shown. */
    public static boolean maybeShow(Activity activity) {
        try {
            SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
            if (activity.isFinishing() || EDITION.equals(prefs.getString(KEY_SEEN, null))) {
                return false;
            }
            prefs.edit().putString(KEY_SEEN, EDITION).apply();
            // Everything is new there: the first steps guide is what helps. Lunimbo 120 has its own releases.
            if (FirstSteps.isNewInstall(activity) || PackageMigration.isLunimbo120(activity)) {
                return false;
            }
            show(activity);
            return true;
        } catch (Throwable t) {
            LimeLog.warning("WhatsNew: " + t);
            return false;
        }
    }

    public static void show(Activity activity) {
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(activity.getString(R.string.whats_new_title, BuildConfig.DIANA_BUILD))
                .setMessage(R.string.whats_new_text)
                .setPositiveButton(android.R.string.ok, null);
        // Most TVs have no browser
        if (!DeviceClass.isTv(activity)) {
            builder.setNeutralButton(R.string.whats_new_full_list, (d, w) ->
                    HelpLauncher.launchUrl(activity, activity.getString(R.string.whats_new_url)));
        }
        AlertDialog dialog = builder.create();
        // One press of OK on the remote closes it
        SelfUpdater.focusPositiveOnShow(dialog);
        dialog.show();
        TvFocus.style(dialog);
    }
}
