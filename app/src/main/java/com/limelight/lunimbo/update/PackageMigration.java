package com.limelight.lunimbo.update;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.XmlResourceParser;
import android.net.Uri;
import android.os.Build;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.utils.MigrationProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
 *     paired) and then offers to uninstall the old app. Android names the main settings file
 *     after the package, so its contents are moved to the new name (restoreLegacySettings).
 */
public final class PackageMigration {
    private PackageMigration() {}

    public static final String LEGACY_PACKAGE = "com.limelight.noirdebug";
    public static final String NEW_PACKAGE = "com.limelight.lunimbo";
    /** "Lunimbo 120", the separate experimental app for Honor (honor120 flavor in build.gradle) */
    public static final String PACKAGE_120 = "com.example.android.apis";

    // Marker and settings names keep "diana": installed builds already read them
    static final String MARKER = "diana-package:";

    // In noBackupFilesDir, so a restored backup doesn't skip or repeat the import
    private static final String DONE_FILE = "package_migration_done";
    private static final String PREFS = "diana_package_migration";
    private static final String KEY_STATE = "state";
    private static final String STATE_IMPORTED = "imported";
    private static final String STATE_NOT_IMPORTED = "not_imported";
    private static final String STATE_SHOWN = "shown";

    public static boolean isLunimbo120(Context context) {
        return PACKAGE_120.equals(context.getPackageName());
    }

    /** App whose data is copied on the first start: Lunimbo 120 takes it from the normal Lunimbo. */
    static String importSource(Context context) {
        return isLunimbo120(context) ? NEW_PACKAGE : LEGACY_PACKAGE;
    }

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
        if (!context.getPackageName().startsWith(NEW_PACKAGE) && !isLunimbo120(context)) {
            return;
        }
        File done = new File(noBackupDir(context), DONE_FILE);
        if (done.exists()) {
            // Lunimbo 219 (testing channel) copied the file but never read it: it is still there
            restoreLegacySettings(context);
            return;
        }
        String state = null;
        // Lunimbo 120 shares the device with the app it copies from. Without the marker (a restored
        // backup doesn't bring it) its own settings must not be replaced by the other app's.
        boolean keepOwn = isLunimbo120(context) &&
                hasSettings(new File(context.getApplicationInfo().dataDir), context.getPackageName());
        if (!keepOwn && isInstalled(context, importSource(context))) {
            state = importBundle(context) ? STATE_IMPORTED : STATE_NOT_IMPORTED;
            restoreLegacySettings(context);
        }
        try {
            //noinspection ResultOfMethodCallIgnored
            done.createNewFile();
        } catch (Exception e) {
            LimeLog.warning("PackageMigration: can't write marker: " + e);
        }
        // Lunimbo 120 doesn't replace the normal app: no notice offering to uninstall it
        if (state != null && !isLunimbo120(context)) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_STATE, state).commit();
        }
    }

    /** True once the app has saved any setting; false on its very first start. */
    static boolean hasSettings(File dataDir, String pkg) {
        return new File(new File(dataDir, "shared_prefs"), defaultPrefsName(pkg) + ".xml").exists();
    }

    /** Name Android gives to the file behind PreferenceManager.getDefaultSharedPreferences(). */
    static String defaultPrefsName(String pkg) {
        return pkg + "_preferences";
    }

    /**
     * File a settings group must be written to in this app: the main settings file is named after
     * the package, so one that comes from Diana (or from a debug build) goes to our own.
     */
    public static String ownPrefsName(Context context, String name) {
        return (name.startsWith("com.limelight") || name.startsWith(PACKAGE_120)) && name.endsWith("_preferences") ?
                defaultPrefsName(context.getPackageName()) : name;
    }

    /**
     * Moves the settings in the old app's main file, copied by importBundle, to ours. Must run
     * before anything opens the default settings. The old file is deleted only once they are saved.
     */
    private static void restoreLegacySettings(Context context) {
        try {
            File file = new File(new File(context.getApplicationInfo().dataDir, "shared_prefs"),
                    defaultPrefsName(importSource(context)) + ".xml");
            if (!file.exists()) {
                return;
            }
            SharedPreferences ours = context.getSharedPreferences(
                    defaultPrefsName(context.getPackageName()), Context.MODE_PRIVATE);
            // Only needed when this app has already been used without the old settings
            Map<String, Set<String>> automatic = ours.getAll().isEmpty() ?
                    new HashMap<>() : automaticValues(context);
            if (moveSettings(context.getSharedPreferences(defaultPrefsName(importSource(context)),
                    Context.MODE_PRIVATE), ours, automatic)) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        } catch (Exception e) {
            LimeLog.warning("PackageMigration: settings not restored: " + e);
        }
    }

    static boolean moveSettings(SharedPreferences old, SharedPreferences ours,
                                Map<String, Set<String>> automatic) {
        Map<String, Object> restore = settingsToRestore(old.getAll(), ours.getAll(), automatic);
        SharedPreferences.Editor ed = ours.edit();
        for (Map.Entry<String, Object> e : restore.entrySet()) {
            put(ed, e.getKey(), e.getValue());
        }
        boolean saved = ed.commit();
        LimeLog.info("PackageMigration: " + restore.size() + " settings restored, saved=" + saved);
        return saved;
    }

    /**
     * Old settings to bring back: those missing here, and those whose value here is only the one
     * the app sets by itself. A value the user changed by hand in this app stays.
     */
    static Map<String, Object> settingsToRestore(Map<String, ?> old, Map<String, ?> ours,
                                                 Map<String, Set<String>> automatic) {
        Map<String, Object> restore = new HashMap<>();
        for (Map.Entry<String, ?> e : old.entrySet()) {
            Object now = ours.get(e.getKey());
            Set<String> auto = automatic.get(e.getKey());
            if (now == null || (!now.equals(e.getValue()) && auto != null && auto.contains(now.toString()))) {
                restore.put(e.getKey(), e.getValue());
            }
        }
        return restore;
    }

    @SuppressWarnings("unchecked")
    private static void put(SharedPreferences.Editor ed, String key, Object value) {
        if (value instanceof Boolean) ed.putBoolean(key, (Boolean) value);
        else if (value instanceof Integer) ed.putInt(key, (Integer) value);
        else if (value instanceof Long) ed.putLong(key, (Long) value);
        else if (value instanceof Float) ed.putFloat(key, (Float) value);
        else if (value instanceof String) ed.putString(key, (String) value);
        else if (value instanceof Set) ed.putStringSet(key, new HashSet<>((Set<String>) value));
    }

    /**
     * Values the app stores without the user choosing them: the ones picked for this device, and
     * the defaults in preferences.xml, which opening Settings writes for every entry.
     */
    private static Map<String, Set<String>> automaticValues(Context context) throws Exception {
        Map<String, Set<String>> values = new HashMap<>();
        for (Map.Entry<String, String> e : PreferenceConfiguration.deviceDefaults(context).entrySet()) {
            addValue(values, e.getKey(), e.getValue());
        }
        String ns = "http://schemas.android.com/apk/res/android";
        try (XmlResourceParser xml = context.getResources().getXml(R.xml.preferences)) {
            int event;
            while ((event = xml.next()) != XmlResourceParser.END_DOCUMENT) {
                if (event != XmlResourceParser.START_TAG) {
                    continue;
                }
                String key = xml.getAttributeValue(ns, "key");
                String value = xml.getAttributeValue(ns, "defaultValue");
                if (key != null && value != null) {
                    addValue(values, key, value);
                }
            }
        }
        return values;
    }

    private static void addValue(Map<String, Set<String>> values, String key, String value) {
        Set<String> set = values.get(key);
        if (set == null) {
            set = new HashSet<>();
            values.put(key, set);
        }
        set.add(value);
    }

    private static boolean importBundle(Context context) {
        String source = importSource(context);
        Uri uri = Uri.parse("content://" + source + MigrationProvider.AUTHORITY_SUFFIX + "/" +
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
            LimeLog.info("PackageMigration: imported " + count + " files from " + source);
            return count > 0;
        } catch (Exception e) {
            // Old app without the exporter, or signed with another key
            LimeLog.info("PackageMigration: nothing imported: " + e);
            return false;
        }
    }

    /** True if Diana was installed when this app started for the first time. */
    public static boolean hadOldApp(Context context) {
        return !isLunimbo120(context) &&
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).contains(KEY_STATE);
    }

    /** PcView: once, after the import, say what happened and offer to remove the old app. */
    public static void showNoticeIfNeeded(final Activity activity) {
        if (isLunimbo120(activity)) {
            // The pending notice is the normal app's, copied with its data: it is about Diana
            return;
        }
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

    public static void launchNewApp(Context context, String pkg) {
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
