package com.limelight.lunimbo.update;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.View;
import android.widget.TextView;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.preference.PreferenceManager;
import android.widget.Toast;

import com.limelight.BuildConfig;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.utils.HelpLauncher;
import com.limelight.utils.UpdateCheckJob;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "New version available" notice for Diana builds published by CI.
 *
 * CI publishes every build of the main branch as a GitHub release tagged "diana-N", where N is
 * the build number that is also compiled into BuildConfig.DIANA_BUILD. When the newest release
 * has a higher N than the running app, we offer to update: SelfUpdater downloads diana.apk (one
 * APK for every device: armeabi-v7a + arm64-v8a) and hands it to Android's installer, with no
 * browser and no APK left behind. Releases also carry diana-tv.apk and diana-movil.apk, identical
 * copies for older Dianas; we fall back to them only if a release has no diana.apk.
 *
 * All Diana builds are signed with the same key (kept in GitHub secrets), so the
 * downloaded APK installs over the current one and keeps the settings.
 *
 * Two channels (Settings > Update channel), same diana-N numbering:
 *  - Stable: GitHub's "latest" release, which never is a prerelease.
 *  - Testing: the highest diana-N among all releases, prereleases included. CI publishes test
 *    builds as prereleases (manual run with canal=pruebas), so only devices on this channel
 *    get them. Going back to Stable keeps the installed test build until a stable one with a
 *    higher number comes out.
 *
 * Lunimbo 120 (honor120 flavor, another package) has no channels: it only looks at its own release,
 * whose fixed tag "lunimbo-120" the normal app ignores because it isn't a diana-N.
 *
 * The notice shows the "## Novedades" section of the release notes (Spanish, written by CI
 * from CHANGELOG.es.md).
 */
public class UpdateChecker {
    // Lunimbo 120 copies the normal app's data on its first start: its own file keeps the other
    // app's skipped and pending versions out
    private static final String PREFS = PackageMigration.PACKAGE_120.equals(BuildConfig.APPLICATION_ID) ?
            "diana_update_checker_120" : "diana_update_checker";
    private static final String KEY_SKIPPED_BUILD = "skipped_build";
    // Newest build seen by any check (in-app or the phones' daily job), for the PC list button
    private static final String KEY_AVAILABLE_BUILD = "available_build";
    private static final String KEY_AVAILABLE_NAME = "available_name";
    // Build the daily job already posted a notification for: one notification per build
    private static final String KEY_NOTIFIED_BUILD = "notified_build";

    /** PcView extra, set by the update notification: show the notice right away */
    public static final String EXTRA_SHOW_UPDATE = "diana_show_update";

    /** PcView implements it to show or hide its "new version" button. */
    public interface Listener {
        void onUpdateStateChanged();
    }
    // TVs keep the app alive for days, so its start can't be the only time we look: every return to
    // the PC list or the game list checks again, at most this often (GitHub allows 60 an hour)
    static final long CHECK_INTERVAL_MS = 30L * 60 * 1000;
    // A TV that has just woken up may not have a network yet
    static final long RETRY_MS = 20L * 1000;
    static final int MAX_QUICK_RETRIES = 3;
    static final long FAILED_INTERVAL_MS = 60L * 1000;
    // "Later" was pressed: don't bring the same version up again before this. The button stays.
    static final long SAME_BUILD_NOTICE_MS = 6L * 60 * 60 * 1000;
    private static final String TAG_PREFIX = "diana-";
    // Lunimbo 120: one release, replaced in place, with its build number in a marker in the notes
    private static final String TAG_120 = "lunimbo-120";
    private static final String APK_120 = "lunimbo-120.apk";
    private static final Pattern BUILD_120 = Pattern.compile("<!-- lunimbo-120-build: (\\d{1,9}) -->");

    /** ListPreference in Settings > Others; values from @array/update_channel_values */
    public static final String PREF_CHANNEL = "list_update_channel";
    public static final String CHANNEL_STABLE = "stable";
    public static final String CHANNEL_TESTING = "testing";
    // Releases fetched for the testing channel: CI keeps at most 3 stable + 3 test ones
    private static final int TESTING_PAGE_SIZE = 20;
    // The notice must fit on a TV screen, where the dialog text can't be scrolled with the remote
    private static final int MAX_NOTES_CHARS = 700;
    private static final int NOTES_PER_GROUP = 2;
    private static final Pattern SENTENCE_END = Pattern.compile("(?<=[.!?])\\s+(?=[«\"¿¡]?\\p{Lu})");

    // Main thread only. elapsedRealtime() counts standby and can't jump when a TV sets its clock.
    private static boolean checkedThisProcess = false;
    private static boolean checking = false;
    private static long nextCheckAt = 0;
    private static int failuresInARow = 0;
    private static int offeredBuild = -1;
    private static long offeredAt = 0;

    public static void checkInBackground(final Activity activity) {
        checkInBackground(activity, false);
    }

    /** @param force true when the update notification was tapped: check even if one ran just now */
    public static void checkInBackground(final Activity activity, boolean force) {
        failuresInARow = 0;
        check(activity, force);
    }

    private static void check(final Activity activity, final boolean force) {
        if (BuildConfig.UPDATE_REPO == null || BuildConfig.UPDATE_REPO.isEmpty()) {
            return;
        }

        final SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        // Check on every app start, and otherwise when nextCheckAt says so
        if (!force && (checking || (checkedThisProcess && SystemClock.elapsedRealtime() < nextCheckAt))) {
            return;
        }
        checking = true;
        boolean firstThisProcess = !checkedThisProcess;
        checkedThisProcess = true;

        if (firstThisProcess) {
            // Once per app start: drop what an unfinished update may have left on the device
            SelfUpdater.cleanUp(activity);
        }

        new Thread(() -> {
            Release found = null;
            boolean ok = false;
            try {
                found = fetchLatestRelease(activity);
                remember(activity, prefs, found);
                ok = true;
            } catch (Exception e) {
                LimeLog.info("UpdateChecker: check failed: " + e);
            }
            final Release release = found;
            final boolean finalOk = ok;
            new Handler(Looper.getMainLooper()).post(() ->
                    onChecked(activity, prefs, release, finalOk, force));
        }, "UpdateChecker").start();
    }

    private static void onChecked(Activity activity, SharedPreferences prefs, Release release,
                                  boolean ok, boolean force) {
        checking = false;
        long now = SystemClock.elapsedRealtime();
        if (!ok) {
            failuresInARow++;
            nextCheckAt = now + FAILED_INTERVAL_MS;
            if (failuresInARow <= MAX_QUICK_RETRIES) {
                nextCheckAt = now + RETRY_MS;
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (isInFront(activity)) {
                        check(activity, force);
                    }
                }, RETRY_MS);
            }
            return;
        }
        failuresInARow = 0;
        nextCheckAt = now + CHECK_INTERVAL_MS;
        if (release == null || release.build <= BuildConfig.DIANA_BUILD ||
                release.build == prefs.getInt(KEY_SKIPPED_BUILD, -1)) {
            return;
        }
        if (!force && !shouldOffer(release.build, offeredBuild, now - offeredAt)) {
            return;
        }
        if (!isInFront(activity)) {
            // A game or another screen was opened meanwhile: tell it when one of ours comes back
            nextCheckAt = 0;
            return;
        }
        showDialog(activity, prefs, release);
    }

    /** Whether to show the notice by itself, or leave it to the button until some hours go by. */
    static boolean shouldOffer(int build, int lastOfferedBuild, long sinceOfferedMs) {
        return build != lastOfferedBuild || sinceOfferedMs >= SAME_BUILD_NOTICE_MS;
    }

    private static boolean isInFront(Activity activity) {
        return !activity.isFinishing() && (!(activity instanceof LifecycleOwner) ||
                ((LifecycleOwner) activity).getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED));
    }

    /** "Check for updates" in Settings: checks now and says so when Diana is up to date. */
    public static void checkNow(final Activity activity) {
        checkNow(activity, false);
    }

    /**
     * Same, for the update notification and the PC list button: those already said there is a
     * new version, so no "Checking..." toast.
     */
    public static void checkNow(final Activity activity, boolean quiet) {
        if (BuildConfig.UPDATE_REPO == null || BuildConfig.UPDATE_REPO.isEmpty()) {
            return;
        }
        final SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (!quiet) {
            Toast.makeText(activity, R.string.updater_checking, Toast.LENGTH_SHORT).show();
        }
        new Thread(() -> {
            Release release = null;
            boolean failed = false;
            try {
                release = fetchLatestRelease(activity);
            } catch (Exception e) {
                LimeLog.info("UpdateChecker: check failed: " + e);
                failed = true;
            }
            if (!failed) {
                remember(activity, prefs, release);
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

    /**
     * For the phones' daily job (UpdateCheckJob): the newest release if it is newer than this
     * Diana, not skipped and not notified yet; otherwise null. The job calls
     * {@link #markNotified} once the notification is really out.
     */
    public static Release checkForNotification(Context context) throws Exception {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        Release release = fetchLatestRelease(context);
        remember(context, prefs, release);
        if (release == null || release.build <= BuildConfig.DIANA_BUILD ||
                release.build == prefs.getInt(KEY_SKIPPED_BUILD, -1) ||
                release.build == prefs.getInt(KEY_NOTIFIED_BUILD, -1)) {
            return null;
        }
        return release;
    }

    /** This version was notified: don't do it again tomorrow. */
    public static void markNotified(Context context, Release release) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putInt(KEY_NOTIFIED_BUILD, release.build).apply();
    }

    /** Saves what the last good check found; null means there is no release (or none newer). */
    private static void remember(Context context, SharedPreferences prefs, Release release) {
        SharedPreferences.Editor editor = prefs.edit();
        if (release != null && release.build > BuildConfig.DIANA_BUILD) {
            editor.putInt(KEY_AVAILABLE_BUILD, release.build)
                    .putString(KEY_AVAILABLE_NAME, release.name);
        } else {
            // Up to date, or the channel went back to Stable: no button
            editor.remove(KEY_AVAILABLE_BUILD).remove(KEY_AVAILABLE_NAME);
        }
        editor.apply();
        if (context instanceof Activity) {
            notifyListener((Activity) context);
        }
    }

    private static void notifyListener(final Activity activity) {
        if (activity instanceof Listener) {
            activity.runOnUiThread(() -> {
                if (!activity.isFinishing()) {
                    ((Listener) activity).onUpdateStateChanged();
                }
            });
        }
    }

    /**
     * Name of a newer build that the last check found and the user hasn't skipped ("Diana 91"),
     * or null. Read from storage only: no network.
     */
    public static String pendingUpdateName(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int build = prefs.getInt(KEY_AVAILABLE_BUILD, -1);
        if (build <= BuildConfig.DIANA_BUILD || build == prefs.getInt(KEY_SKIPPED_BUILD, -1)) {
            return null;
        }
        return prefs.getString(KEY_AVAILABLE_NAME, TAG_PREFIX + build);
    }

    public static boolean isTestingChannel(Context context) {
        return !PackageMigration.isLunimbo120(context) && CHANNEL_TESTING.equals(PreferenceManager.getDefaultSharedPreferences(context)
                .getString(PREF_CHANNEL, CHANNEL_STABLE));
    }

    public static class Release {
        int build;
        public String name;
        public boolean prerelease;
        // "What's new", already turned into plain text for the dialog; null if the release has none
        public String notes;
        String pageUrl;
        String apkUrl;
        long apkSize;
        // Lower-case hex, or null when GitHub doesn't give it
        String apkSha256;
        // Package from the "<!-- diana-package: X -->" marker in the notes, or null
        String packageName;
    }

    private static Release fetchLatestRelease(Context context) throws Exception {
        String api = "https://api.github.com/repos/" + BuildConfig.UPDATE_REPO + "/releases";
        if (PackageMigration.isLunimbo120(context)) {
            String body = httpGet(api + "/tags/" + TAG_120);
            if (body == null) {
                return null;
            }
            JSONObject json = new JSONObject(body);
            int build = build120Of(json.optString("body", ""));
            return build >= 0 ? parseRelease(context, json, build) : null;
        }
        if (!isTestingChannel(context)) {
            // "latest" never returns a prerelease or a draft
            String body = httpGet(api + "/latest");
            // null: no release published yet (404)
            return body != null ? parseRelease(context, new JSONObject(body)) : null;
        }

        // Testing channel: the newest diana-N of any kind
        String body = httpGet(api + "?per_page=" + TESTING_PAGE_SIZE);
        if (body == null) {
            return null;
        }
        JSONArray all = new JSONArray(body);
        JSONObject best = null;
        int bestBuild = -1;
        for (int i = 0; i < all.length(); i++) {
            JSONObject json = all.optJSONObject(i);
            if (json == null || json.optBoolean("draft", false)) {
                continue;
            }
            int build = buildOf(json.optString("tag_name", ""));
            if (build > bestBuild) {
                bestBuild = build;
                best = json;
            }
        }
        LimeLog.info("UpdateChecker: testing channel, newest build " + bestBuild);
        return best != null ? parseRelease(context, best) : null;
    }

    /** N for a "diana-N" tag, or -1 */
    private static int buildOf(String tag) {
        if (!tag.startsWith(TAG_PREFIX)) {
            return -1;
        }
        try {
            return Integer.parseInt(tag.substring(TAG_PREFIX.length()));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** N in "<!-- lunimbo-120-build: N -->" of the release notes, or -1 */
    static int build120Of(String body) {
        Matcher m = BUILD_120.matcher(body);
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    private static Release parseRelease(Context context, JSONObject json) {
        int build = buildOf(json.optString("tag_name", ""));
        return build >= 0 ? parseRelease(context, json, build) : null;
    }

    private static Release parseRelease(Context context, JSONObject json, int build) {
        Release release = new Release();
        release.build = build;
        // The name of the Lunimbo 120 release is always the same, without the build
        release.name = PackageMigration.isLunimbo120(context) ? "Lunimbo 120 " + build :
                json.optString("name", TAG_PREFIX + build);
        // Lunimbo 120 is always a prerelease on GitHub, but there is no testing channel to warn about
        release.prerelease = json.optBoolean("prerelease", false) && !PackageMigration.isLunimbo120(context);
        release.pageUrl = json.optString("html_url", null);
        release.notes = extractNotes(json.optString("body", ""));
        release.packageName = PackageMigration.packageFromNotes(json.optString("body", null));
        // Built from a branch older than the rename: its APK is the old package, not an update for us
        if (context.getPackageName().equals(PackageMigration.NEW_PACKAGE) &&
                !PackageMigration.NEW_PACKAGE.equals(release.packageName)) {
            LimeLog.info("UpdateChecker: build " + build + " still has the old package, ignored");
            return null;
        }
        pickApkForThisDevice(context, json.optJSONArray("assets"), release);
        return release;
    }

    /**
     * Body of a 200 answer, or null for a 404 (nothing published). Anything else is a failed check
     * (403 when GitHub limits the requests of this IP, 5xx): it says nothing about the versions.
     */
    private static String httpGet(String address) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(address).openConnection();
        try {
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(8000);
            conn.setRequestProperty("Accept", "application/vnd.github+json");
            conn.setRequestProperty("User-Agent", "Diana-UpdateChecker");
            int status = conn.getResponseCode();
            if (status == HttpURLConnection.HTTP_NOT_FOUND) {
                return null;
            }
            if (status != HttpURLConnection.HTTP_OK) {
                throw new IOException("GitHub answered HTTP " + status);
            }
            InputStream in = conn.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            return out.toString("UTF-8");
        } finally {
            conn.disconnect();
        }
    }

    /**
     * Plain text of the "## Novedades" section of a release body (markdown written by CI):
     * "### Group" lines become titles, bullets become "• ", markdown marks are dropped.
     * It is a summary: of each group, the first sentence of its first NOTES_PER_GROUP items and of the one
     * that says what is not tested. Without groups, every item. Cut to MAX_NOTES_CHARS at a line end. Null
     * when there is no such section.
     */
    static String extractNotes(String body) {
        if (body == null || body.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        boolean inside = false, grouped = false;
        int items = 0;
        for (String raw : body.split("\\r?\\n")) {
            String line = raw.trim();
            if (line.startsWith("## ")) {
                if (inside) {
                    break;
                }
                inside = line.substring(3).trim().equalsIgnoreCase("Novedades");
                continue;
            }
            if (!inside || line.isEmpty()) {
                continue;
            }
            if (line.startsWith("### ")) {
                if (sb.length() > 0) {
                    sb.append("\n\n");
                }
                sb.append(plain(line.substring(4)));
                grouped = true;
                items = 0;
            } else if (line.startsWith("- ") || line.startsWith("* ")) {
                String item = plain(line.substring(2));
                if (grouped && ++items > NOTES_PER_GROUP && !item.startsWith("Sin probar")) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append('\n');
                }
                sb.append("• ").append(grouped ? firstSentence(item) : item);
            } else if (sb.length() > 0 && !grouped) {
                // Wrapped continuation of the line above
                sb.append(' ').append(plain(line));
            }
        }
        if (sb.length() == 0) {
            return null;
        }
        if (sb.length() > MAX_NOTES_CHARS) {
            int cut = sb.lastIndexOf("\n", MAX_NOTES_CHARS);
            if (cut <= 0) {
                cut = MAX_NOTES_CHARS;
            }
            sb.setLength(cut);
            sb.append("\n…");
        }
        return sb.toString();
    }

    /** Up to a full stop followed by a capital letter: "8.000" and "p. ej." don't end it. */
    static String firstSentence(String text) {
        Matcher m = SENTENCE_END.matcher(text);
        return m.find() ? text.substring(0, m.start()) : text;
    }

    private static String plain(String markdown) {
        return markdown
                .replaceAll("\\[([^\\]]*)\\]\\([^)]*\\)", "$1") // [text](link) -> text
                .replace("**", "")
                .replace("`", "")
                .replace("*", "")
                .trim();
    }

    // One APK for every device since diana-N > 169. Older releases only have the two old names:
    // diana-tv.apk was universal (armeabi-v7a + arm64-v8a), so it is the safe fallback anywhere.
    // Releases since the rename also carry it as lunimbo.apk; diana.apk stays for the older apps.
    static final String APK_NAMED = "lunimbo.apk";
    static final String APK_UNIVERSAL = "diana.apk";
    static final String APK_TV = "diana-tv.apk";
    static final String APK_MOBILE = "diana-movil.apk";

    // Asset names to look for, best first. diana-movil.apk (arm64 only, in old releases) is last
    // and only for devices that can run arm64 code.
    static String[] apkNamesForThisDevice(Context context) {
        if (PackageMigration.isLunimbo120(context)) {
            return new String[] {APK_120};
        }
        boolean has64BitArm = false;
        if (Build.VERSION.SDK_INT >= 21) {
            for (String abi : Build.SUPPORTED_64_BIT_ABIS) {
                if ("arm64-v8a".equals(abi)) {
                    has64BitArm = true;
                    break;
                }
            }
        }
        return has64BitArm ? new String[] {APK_NAMED, APK_UNIVERSAL, APK_TV, APK_MOBILE}
                : new String[] {APK_NAMED, APK_UNIVERSAL, APK_TV};
    }

    private static void pickApkForThisDevice(Context context, JSONArray assets, Release release) {
        if (assets == null) {
            return;
        }
        for (String wanted : apkNamesForThisDevice(context)) {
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
    }

    private static void showDialog(final Activity activity, final SharedPreferences prefs, final Release release) {
        if (activity.isFinishing() || (Build.VERSION.SDK_INT >= 17 && activity.isDestroyed())) {
            return;
        }
        offeredBuild = release.build;
        offeredAt = SystemClock.elapsedRealtime();
        // The notice is on screen now: the phone notification for it is no longer needed
        UpdateCheckJob.cancelNotification(activity);

        // The app now lives under its new package name (Lunimbo) and it is already installed: point there
        if (!activity.getPackageName().equals(PackageMigration.installTarget(activity, release.packageName)) &&
                PackageMigration.isInstalled(activity, PackageMigration.NEW_PACKAGE)) {
            PackageMigration.showMovedDialog(activity);
            return;
        }

        // A Diana signed with another key can't be updated in place: say so from the start,
        // instead of promising that settings are kept
        if (Boolean.FALSE.equals(SelfUpdater.signedWithReleaseKey(activity))) {
            SelfUpdater.showReinstallDialog(activity, release, () -> {
                prefs.edit().putInt(KEY_SKIPPED_BUILD, release.build).apply();
                notifyListener(activity);
            });
            return;
        }

        SpannableStringBuilder message = new SpannableStringBuilder(activity.getString(
                R.string.updater_available_message, release.name, BuildConfig.DIANA_BUILD));
        if (!activity.getPackageName().equals(PackageMigration.installTarget(activity, release.packageName))) {
            message.append("\n\n").append(activity.getString(R.string.migration_update_message));
        }
        if (release.prerelease) {
            message.append("\n\n").append(activity.getString(R.string.updater_testing_warning));
        }
        if (release.notes != null) {
            message.append("\n\n").append(activity.getString(R.string.updater_whats_new)).append("\n").append(release.notes);
        }
        // Most TVs have no browser, and there a text with a link would take the focus from the buttons
        final boolean link = release.notes != null && release.pageUrl != null && !DeviceClass.isTv(activity);
        if (link) {
            message.append("\n\n");
            int start = message.length();
            message.append(activity.getString(R.string.updater_all_notes));
            message.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View widget) {
                    HelpLauncher.launchUrl(activity, release.pageUrl);
                }
            }, start, message.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(release.prerelease ? R.string.updater_testing_title : R.string.update_available_title)
                .setMessage(message)
                .setPositiveButton(R.string.updater_update_now, (d, which) ->
                        SelfUpdater.start(activity, release))
                .setNeutralButton(R.string.update_available_skip, (d, which) -> {
                    prefs.edit().putInt(KEY_SKIPPED_BUILD, release.build).apply();
                    // Hide the PC list button for this build
                    notifyListener(activity);
                })
                .setNegativeButton(R.string.update_available_later, null)
                .create();
        // TV remotes: start on "Update" so a single OK press updates
        SelfUpdater.focusPositiveOnShow(dialog);
        dialog.show();
        TextView text = dialog.findViewById(android.R.id.message);
        if (link && text != null) {
            text.setMovementMethod(LinkMovementMethod.getInstance());
        }
        TvFocus.style(dialog);
    }
}
