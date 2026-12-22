package com.limelight.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;

import com.limelight.LimeLog;
import com.limelight.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Diana's package name changes from com.limelight.noirdebug (inherited from Artemis "noir") to
 * com.limelight.lunimbo, in the same step that renames the app to Lunimbo. Android treats them as
 * two different apps, so this class moves users over without losing their paired PCs and settings:
 *
 *  1. The last builds with the old name (this code) export their data through
 *     {@link MigrationProvider}, only to apps signed with the same key.
 *  2. Their updater accepts a release whose notes carry {@code <!-- diana-package: X -->}
 *     with X = {@link #NEW_PACKAGE}, and installs it as a new app (see SelfUpdater).
 *  3. The new app, on its first start and before anything reads its settings, copies the old
 *     app's files, databases and preferences (client certificate included, so the PCs stay
 *     paired) and then offers to uninstall the old app.
 */
public final class PackageMigration {
    private PackageMigration() {}

    public static final String LEGACY_PACKAGE = "com.limelight.noirdebug";
    public static final String NEW_PACKAGE = "com.limelight.lunimbo";

    // Marker and settings names keep "diana": installed builds already read them
    static final String MARKER = "diana-package:";

    // In noBackupFilesDir, so a restored backup doesn't skip or repeat the import
    private static final String DONE_FILE = "package_migration_done";
    private static final String PREFS = "diana_package_migration";
    private static final String KEY_STATE = "state";
    private static final String STATE_IMPORTED = "imported";
    private static final String STATE_NOT_IMPORTED = "not_imported";
    private static final String STATE_SHOWN = "shown";

    /** Package a release is installed as: our own, or the new name when we are the old app. */
    static String installTarget(Context context, String releasePackage) {
        String own = context.getPackageName();
        if (LEGACY_PACKAGE.equals(own) && NEW_PACKAGE.equals(releasePackage)) {
            return NEW_PACKAGE;
        }
        return own;
    }

    /** "<!-- diana-package: com.limelight.lunimbo -->" in the release notes, or null. */
    static String packageFromNotes(String body) {
        if (body == null) {
            return null;
        }
        int i = body.indexOf(MARKER);
        if (i < 0) {
            return null;
        }
        String rest = body.substring(i + MARKER.length()).trim();
        int end = 0;
        while (end < rest.length() && (Character.isLetterOrDigit(rest.charAt(end)) ||
                rest.charAt(end) == '.' || rest.charAt(end) == '_')) {
            end++;
        }
        return end > 0 ? rest.substring(0, end) : null;
    }

    static boolean isInstalled(Context context, String pkg) {
        try {
            context.getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    /**
     * Called first thing in Application.onCreate: copies the old app's data once, before any
     * SharedPreferences or database of this process is opened.
     */
    public static void importFromLegacyIfNeeded(Context context) {
        if (!context.getPackageName().startsWith(NEW_PACKAGE)) {
            return;
        }
        File done = new File(noBackupDir(context), DONE_FILE);
        if (done.exists()) {
            return;
        }
        String state = null;
        if (isInstalled(context, LEGACY_PACKAGE)) {
            state = importBundle(context) ? STATE_IMPORTED : STATE_NOT_IMPORTED;
        }
        try {
            //noinspection ResultOfMethodCallIgnored
            done.createNewFile();
        } catch (Exception e) {
            LimeLog.warning("PackageMigration: can't write marker: " + e);
        }
        if (state != null) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_STATE, state).commit();
        }
    }

    private static boolean importBundle(Context context) {
        Uri uri = Uri.parse("content://" + LEGACY_PACKAGE + MigrationProvider.AUTHORITY_SUFFIX + "/" +
                MigrationProvider.PATH_BUNDLE);
        File dataDir = new File(context.getApplicationInfo().dataDir);
        int count = 0;
        try (InputStream raw = context.getContentResolver().openInputStream(uri)) {
            if (raw == null) {
                return false;
            }
            try (ZipInputStream zip = new ZipInputStream(raw)) {
                ZipEntry entry;
                byte[] buf = new byte[32 * 1024];
                String base = dataDir.getCanonicalPath() + File.separator;
                while ((entry = zip.getNextEntry()) != null) {
                    String name = entry.getName();
                    if (entry.isDirectory() || !MigrationProvider.isExportedPath(name)) {
                        continue;
                    }
                    File out = new File(dataDir, name);
                    if (!out.getCanonicalPath().startsWith(base)) {
                        continue;
                    }
                    File parent = out.getParentFile();
                    if (parent != null) {
                        //noinspection ResultOfMethodCallIgnored
                        parent.mkdirs();
                    }
                    try (OutputStream os = new FileOutputStream(out)) {
                        int n;
                        while ((n = zip.read(buf)) > 0) {
                            os.write(buf, 0, n);
                        }
                    }
                    count++;
                }
            }
            LimeLog.info("PackageMigration: imported " + count + " files from " + LEGACY_PACKAGE);
            return count > 0;
        } catch (Exception e) {
            // Old app without the exporter, or signed with another key
            LimeLog.info("PackageMigration: nothing imported: " + e);
            return false;
        }
    }

    /** PcView: once, after the import, say what happened and offer to remove the old app. */
    public static void showNoticeIfNeeded(final Activity activity) {
        final SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String state = prefs.getString(KEY_STATE, null);
        if (state == null || STATE_SHOWN.equals(state)) {
            return;
        }
        prefs.edit().putString(KEY_STATE, STATE_SHOWN).apply();
        if (!isInstalled(activity, LEGACY_PACKAGE)) {
            return;
        }
        new AlertDialog.Builder(activity)
                .setTitle(R.string.migration_title)
                .setMessage(STATE_IMPORTED.equals(state) ? R.string.migration_imported :
                        R.string.migration_not_imported)
                .setPositiveButton(R.string.migration_uninstall_old, (d, w) ->
                        uninstall(activity, LEGACY_PACKAGE))
                .setNegativeButton(R.string.update_available_later, null)
                .show();
    }

    /** Old app, once the new one is installed: point to it and offer to remove this one. */
    static void showMovedDialog(final Activity activity) {
        new AlertDialog.Builder(activity)
                .setTitle(R.string.migration_title)
                .setMessage(R.string.migration_moved)
                .setPositiveButton(R.string.migration_open_new, (d, w) -> launchNewApp(activity, NEW_PACKAGE))
                .setNeutralButton(R.string.migration_uninstall_this, (d, w) ->
                        uninstall(activity, activity.getPackageName()))
                .setNegativeButton(R.string.update_available_later, null)
                .show();
    }

    static void launchNewApp(Context context, String pkg) {
        PackageManager pm = context.getPackageManager();
        Intent launch = pm.getLaunchIntentForPackage(pkg);
        if (launch == null) {
            launch = pm.getLeanbackLaunchIntentForPackage(pkg);
        }
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                context.startActivity(launch);
            } catch (Exception e) {
                LimeLog.info("PackageMigration: can't open " + pkg + ": " + e);
            }
        }
    }

    private static void uninstall(Activity activity, String pkg) {
        try {
            //noinspection deprecation
            activity.startActivity(new Intent(Intent.ACTION_UNINSTALL_PACKAGE, Uri.parse("package:" + pkg)));
        } catch (Exception e) {
            LimeLog.info("PackageMigration: can't open uninstall: " + e);
        }
    }

    private static File noBackupDir(Context context) {
        return Build.VERSION.SDK_INT >= 21 ? context.getNoBackupFilesDir() : context.getFilesDir();
    }
}
