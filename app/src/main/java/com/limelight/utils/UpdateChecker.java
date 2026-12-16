package com.limelight.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import com.limelight.BuildConfig;
import com.limelight.LimeLog;
import com.limelight.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/**
 * "New version available" notice for Diana builds published by CI.
 *
 * CI publishes every build of the main branch as a GitHub release tagged "diana-N", where N is
 * the build number that is also compiled into BuildConfig.DIANA_BUILD. When the newest release
 * has a higher N than the running app, we offer to update: SelfUpdater downloads the right APK
 * (each release holds only diana-tv.apk, universal: armeabi-v7a + arm64-v8a, and diana-movil.apk,
 * arm64-v8a) and hands it to Android's installer, with no browser and no APK left behind.
 *
 * All Diana builds are signed with the same key (kept in GitHub secrets), so the
 * downloaded APK installs over the current one and keeps the settings.
 */
public class UpdateChecker {
    private static final String PREFS = "diana_update_checker";
    private static final String KEY_LAST_CHECK_MS = "last_check_ms";
    private static final String KEY_SKIPPED_BUILD = "skipped_build";
    private static final long CHECK_INTERVAL_MS = 6L * 60 * 60 * 1000; // at most every 6 hours
    private static final String TAG_PREFIX = "diana-";

    private static boolean checkedThisProcess = false;

    public static void checkInBackground(final Activity activity) {
        if (BuildConfig.UPDATE_REPO == null || BuildConfig.UPDATE_REPO.isEmpty()) {
            return;
        }

        final SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        // Check on every app start, and otherwise at most every CHECK_INTERVAL_MS
        if (checkedThisProcess && now - prefs.getLong(KEY_LAST_CHECK_MS, 0) < CHECK_INTERVAL_MS) {
            return;
        }
        checkedThisProcess = true;
        prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply();

        // Once per app start: drop what an unfinished update may have left on the device
        SelfUpdater.cleanUp(activity);

        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    final Release release = fetchLatestRelease(activity);
                    if (release == null || release.build <= BuildConfig.DIANA_BUILD ||
                            release.build == prefs.getInt(KEY_SKIPPED_BUILD, -1)) {
                        return;
                    }
                    new Handler(Looper.getMainLooper()).post(new Runnable() {
                        @Override
                        public void run() {
                            showDialog(activity, prefs, release);
                        }
                    });
                } catch (Exception e) {
                    LimeLog.info("UpdateChecker: check failed: " + e);
                }
            }
        }, "UpdateChecker").start();
    }

    /** "Check for updates" in Settings: checks now and says so when Diana is up to date. */
    public static void checkNow(final Activity activity) {
        if (BuildConfig.UPDATE_REPO == null || BuildConfig.UPDATE_REPO.isEmpty()) {
            return;
        }
        final SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Toast.makeText(activity, R.string.updater_checking, Toast.LENGTH_SHORT).show();
        new Thread(() -> {
            Release release = null;
            boolean failed = false;
            try {
                release = fetchLatestRelease(activity);
            } catch (Exception e) {
                LimeLog.info("UpdateChecker: check failed: " + e);
                failed = true;
            }
            final Release finalRelease = release;
            final boolean finalFailed = failed;
            new Handler(Looper.getMainLooper()).post(() -> {
                if (finalRelease != null && finalRelease.build > BuildConfig.DIANA_BUILD) {
                    // Asked by hand: offer it even if this version was skipped before
                    showDialog(activity, prefs, finalRelease);
                } else {
                    Toast.makeText(activity, finalFailed ? R.string.updater_check_failed : R.string.updater_up_to_date,
                            Toast.LENGTH_LONG).show();
                }
            });
        }, "UpdateChecker").start();
    }

    static class Release {
        int build;
        String name;
        String pageUrl;
        String apkUrl;
        long apkSize;
        // Lower-case hex, or null when GitHub doesn't give it
        String apkSha256;
        // Package from the "<!-- diana-package: X -->" marker in the notes, or null
        String packageName;
    }

    private static Release fetchLatestRelease(Context context) throws Exception {
        URL url = new URL("https://api.github.com/repos/" + BuildConfig.UPDATE_REPO + "/releases/latest");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        try {
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "Diana-UpdateChecker");
            if (conn.getResponseCode() != 200) {
                // 404: no release published yet
                return null;
            }

            InputStream in = conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            JSONObject json = new JSONObject(out.toString("UTF-8"));

            String tag = json.optString("tag_name", "");
            if (!tag.startsWith(TAG_PREFIX)) {
                return null;
            }

            Release release = new Release();
            release.build = Integer.parseInt(tag.substring(TAG_PREFIX.length()));
            release.name = json.optString("name", tag);
            release.pageUrl = json.optString("html_url", null);
            release.packageName = PackageMigration.packageFromNotes(json.optString("body", null));
            pickApkForThisDevice(context, json.optJSONArray("assets"), release);
            return release;
        } finally {
            conn.disconnect();
        }
    }

    static final String APK_TV = "diana-tv.apk";
    static final String APK_MOBILE = "diana-movil.apk";

    // TVs (Android TV, Google TV, Fire TV) and 32-bit-only devices get the universal TV build;
    // everything else gets the arm64 one.
    static String apkNameForThisDevice(Context context) {
        boolean has64BitArm = false;
        if (Build.VERSION.SDK_INT >= 21) {
            for (String abi : Build.SUPPORTED_64_BIT_ABIS) {
                if ("arm64-v8a".equals(abi)) {
                    has64BitArm = true;
                    break;
                }
            }
        }
        return (DeviceClass.isTv(context) || !has64BitArm) ? APK_TV : APK_MOBILE;
    }

    private static void pickApkForThisDevice(Context context, JSONArray assets, Release release) {
        if (assets == null) {
            return;
        }
        String wanted = apkNameForThisDevice(context);
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset != null && wanted.equals(asset.optString("name", ""))) {
                release.apkUrl = asset.optString("browser_download_url", null);
                release.apkSize = asset.optLong("size", 0);
                // GitHub gives "sha256:<hex>" for release assets
                String digest = asset.optString("digest", "");
                if (digest.startsWith("sha256:")) {
                    release.apkSha256 = digest.substring("sha256:".length()).toLowerCase(java.util.Locale.ROOT);
                }
                return;
            }
        }
    }

    private static void showDialog(final Activity activity, final SharedPreferences prefs, final Release release) {
        if (activity.isFinishing() || (Build.VERSION.SDK_INT >= 17 && activity.isDestroyed())) {
            return;
        }

        // Diana now lives under its new package name and it is already installed: point there
        if (!activity.getPackageName().equals(PackageMigration.installTarget(activity, release.packageName)) &&
                PackageMigration.isInstalled(activity, PackageMigration.NEW_PACKAGE)) {
            PackageMigration.showMovedDialog(activity);
            return;
        }

        // A Diana signed with another key can't be updated in place: say so from the start,
        // instead of promising that settings are kept
        if (Boolean.FALSE.equals(SelfUpdater.signedWithReleaseKey(activity))) {
            SelfUpdater.showReinstallDialog(activity, release, () ->
                    prefs.edit().putInt(KEY_SKIPPED_BUILD, release.build).apply());
            return;
        }

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.update_available_title)
                .setMessage(activity.getString(R.string.updater_available_message,
                        release.name, BuildConfig.DIANA_BUILD) +
                        (activity.getPackageName().equals(PackageMigration.installTarget(activity, release.packageName)) ?
                                "" : "\n\n" + activity.getString(R.string.migration_update_message)))
                .setPositiveButton(R.string.updater_update_now, (d, which) ->
                        SelfUpdater.start(activity, release))
                .setNeutralButton(R.string.update_available_skip, (d, which) ->
                        prefs.edit().putInt(KEY_SKIPPED_BUILD, release.build).apply())
                .setNegativeButton(R.string.update_available_later, null)
                .create();
        // TV remotes: start on "Update" so a single OK press updates
        SelfUpdater.focusPositiveOnShow(dialog);
        dialog.show();
    }
}
