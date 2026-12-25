package com.limelight.lunimbo.update;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Application;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.utils.UpdateInstallReceiver;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Downloads a Diana release APK and installs it over the running app, without a browser.
 *
 * The APK is streamed straight into a PackageInstaller session, so no APK file is ever stored
 * where the user can see it, and the device needs room for only one copy (Fire TV sticks and
 * cheap TVs are often almost full). Android discards the session data once the install ends or
 * the session is abandoned, which is the "delete the APK after installing" step.
 *
 * Safety: the session is locked to our own package name (setAppPackageName), so Android refuses
 * any APK that is not Diana; as an update, Android also refuses an APK signed with another key.
 * When GitHub gives the asset's SHA-256 we check it before committing, so a broken download
 * is never offered for install.
 *
 * Android may show its own "install this update?" screen. Since Android 12 we ask to skip it, as
 * the app updates itself; some systems refuse that outright, and then we ask again with the screen
 * (retryIfRefused). The first time, the app also needs the "install unknown apps" permission. Both screens work with a TV remote.
 */
public final class SelfUpdater {
    private SelfUpdater() {}

    public static final String ACTION_INSTALL_STATUS = "com.limelight.DIANA_UPDATE_STATUS";

    // SHA-256 of the certificate that signs the published Diana releases (CI key "CN=Diana",
    // the same since at least diana-36). An installed Diana signed with another key, such as
    // an old build signed with a debug key, can't be updated in place: Android refuses it.
    static final String RELEASE_CERT_SHA256 =
            "1c3a5d17e4bfcb94a7dd549dd244e3770be0313abfca806913fb51b05703bec1";

    /**
     * True when this Diana is signed with the release key, false when it isn't, null when we
     * can't tell (then we try the update and let Android decide).
     */
    static Boolean signedWithReleaseKey(Context context) {
        try {
            android.content.pm.PackageManager pm = context.getPackageManager();
            android.content.pm.Signature[] sigs;
            if (Build.VERSION.SDK_INT >= 28) {
                android.content.pm.SigningInfo info = pm.getPackageInfo(context.getPackageName(),
                        android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES).signingInfo;
                sigs = info == null ? null : info.getApkContentsSigners();
            } else {
                //noinspection deprecation
                sigs = pm.getPackageInfo(context.getPackageName(),
                        android.content.pm.PackageManager.GET_SIGNATURES).signatures;
            }
            if (sigs == null || sigs.length == 0) {
                return null;
            }
            for (android.content.pm.Signature sig : sigs) {
                String sha = toHex(MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()));
                if (RELEASE_CERT_SHA256.equals(sha)) {
                    return true;
                }
                LimeLog.info("SelfUpdater: installed with certificate " + sha);
            }
            return false;
        } catch (Exception e) {
            LimeLog.info("SelfUpdater: can't read own signature: " + e);
            return null;
        }
    }

    /**
     * This Diana was signed with another key, so the update can't go on top of it. Explain that
     * it has to be uninstalled and installed again once, and offer to uninstall it.
     */
    static void showReinstallDialog(final Activity activity, UpdateChecker.Release release, final Runnable onSkip) {
        int how = DeviceClass.isTv(activity) ? R.string.updater_reinstall_how_tv : R.string.updater_reinstall_how_phone;
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(R.string.updater_reinstall_title)
                .setMessage(activity.getString(R.string.updater_reinstall_message, release.name) +
                        "\n\n" + activity.getString(how))
                .setPositiveButton(R.string.updater_reinstall_uninstall, (d, w) -> {
                    try {
                        //noinspection deprecation
                        activity.startActivity(new Intent(Intent.ACTION_UNINSTALL_PACKAGE,
                                Uri.parse("package:" + activity.getPackageName())));
                    } catch (Exception e) {
                        LimeLog.info("SelfUpdater: can't open uninstall: " + e);
                        try {
                            activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + activity.getPackageName())));
                        } catch (Exception ignored) {
                        }
                    }
                })
                .setNegativeButton(R.string.update_available_later, null);
        if (onSkip != null) {
            builder.setNeutralButton(R.string.update_available_skip, (d, w) -> onSkip.run());
        }
        final AlertDialog dialog = builder.create();
        // "Later" first: uninstalling loses the paired PCs, so it must be a deliberate choice
        dialog.setOnShowListener(d -> {
            Button b = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            if (b != null) {
                b.setFocusable(true);
                b.requestFocus();
            }
        });
        dialog.show();
        TvFocus.style(dialog);
    }

    // Release waiting for the user to grant "install unknown apps" in Settings
    private static UpdateChecker.Release pendingRelease;
    private static volatile boolean busy;

    // Android's "install this update?" screen for a committed session, kept until the session
    // ends. Launching it from the broadcast receiver is a background activity start, which
    // HyperOS/MIUI (and Android 10+ in some timings) block without any error: the download
    // finished but no screen appeared, and the user had to download it all again. So we
    // launch it from our resumed activity instead, and keep it so "Update" can show it again.
    private static Intent pendingConfirm;
    private static int pendingSessionId = -1;
    private static boolean confirmShownSinceResume;
    private static WeakReference<Activity> resumedActivity = new WeakReference<>(null);
    private static boolean lifecycleRegistered;
    // Android's screen covered us after we launched it, so it did appear
    private static boolean confirmCoveredUs;

    // Session handed to Android and not answered yet. Android can take a while to check the APK,
    // and since Android 12 it may install the update without any screen: until it answers,
    // "Update" must not download everything again. If it never answers, allow a new try.
    private static final long COMMIT_ANSWER_TIMEOUT_MS = 3 * 60 * 1000;
    private static volatile int committedSessionId = -1;
    private static volatile long committedAtMs;
    private static UpdateChecker.Release committedRelease;
    private static AlertDialog installingDialog;
    // True when the session handed to Android asked to update without a prompt
    private static volatile boolean committedSilent;
    // Copy of the last downloaded APK, so trying again doesn't download it again. Only kept while
    // this process lives: cleanUp() deletes it the next time the app starts.
    private static volatile File keptApk;
    private static volatile int keptApkBuild = -1;

    // Phones that refuse to update without a prompt (seen on HyperOS). Holds Build.FINGERPRINT, so
    // it is tried again after a system update.
    private static final String PREFS = "diana_self_updater";
    private static final String KEY_NO_SILENT = "no_silent_update";
    // Install that failed or was cancelled, to be told as soon as one of our screens is in front
    private static UpdateChecker.Release failedRelease;
    private static String failedMessage;
    private static boolean failedCanRetry;

    private static void trackActivities(Activity activity) {
        if (!activity.isFinishing()) {
            resumedActivity = new WeakReference<>(activity);
        }
        if (lifecycleRegistered) {
            return;
        }
        lifecycleRegistered = true;
        activity.getApplication().registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityStarted(Activity a) {}
            @Override public void onActivityResumed(Activity a) {
                resumedActivity = new WeakReference<>(a);
                showFailureIfAny(a);
                // The prompt was blocked while we were in the background: show it now, once
                if (pendingConfirm != null && !confirmShownSinceResume) {
                    showConfirm(a);
                }
            }
            @Override public void onActivityPaused(Activity a) {
                if (resumedActivity.get() == a) {
                    resumedActivity = new WeakReference<>(null);
                }
                if (pendingConfirm != null && confirmShownSinceResume) {
                    confirmCoveredUs = true;
                }
            }
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) {
                if (installingDialog != null && installingDialog.getOwnerActivity() == a) {
                    dismissInstalling();
                }
            }
        });
    }

    /** Called by UpdateInstallReceiver when Android wants the user to confirm the install. */
    public static void onConfirmNeeded(Context context, int sessionId, Intent confirm) {
        pendingConfirm = confirm;
        pendingSessionId = sessionId;
        confirmShownSinceResume = false;
        dismissInstalling();
        Activity activity = resumedActivity.get();
        if (activity != null && !activity.isFinishing()) {
            showConfirm(activity);
            return;
        }
        // Not in the foreground: try anyway (allowed on stock Android with a visible window);
        // if it's blocked, onActivityResumed shows it when the user comes back to Diana
        try {
            Intent i = new Intent(confirm).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            context.startActivity(i);
            // Not marked as shown: a blocked start throws nothing, so onActivityResumed
            // shows it again when the user comes back to Diana
            LimeLog.info("SelfUpdater: install prompt started from the receiver");
        } catch (Exception e) {
            LimeLog.info("SelfUpdater: install prompt deferred until Diana is in front: " + e);
        }
    }

    private static void showConfirm(Activity activity) {
        Intent confirm = pendingConfirm;
        if (confirm == null) {
            return;
        }
        confirmShownSinceResume = true;
        confirmCoveredUs = false;
        try {
            // From an activity in front: never a "background start", so no OEM blocks it
            activity.startActivity(new Intent(confirm));
            LimeLog.info("SelfUpdater: install prompt shown for session " + pendingSessionId);
            // If Android's screen still hasn't covered us after a moment, something swallowed
            // it: ask the user to press Install, a start from a click is never blocked
            final int session = pendingSessionId;
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                // (if it did cover us, the user may have answered already: don't ask again)
                if (!confirmCoveredUs && pendingConfirm != null && pendingSessionId == session &&
                        resumedActivity.get() == activity && !activity.isFinishing()) {
                    LimeLog.warning("SelfUpdater: install prompt didn't appear, asking the user");
                    showInstallButton(activity);
                }
            }, 2500);
        } catch (Exception e) {
            LimeLog.warning("SelfUpdater: can't show install prompt: " + e);
            Toast.makeText(activity.getApplicationContext(), activity.getString(R.string.updater_error_install,
                    String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show();
        }
    }

    private static AlertDialog installButtonDialog;

    private static void showInstallButton(final Activity activity) {
        if (installButtonDialog != null && installButtonDialog.isShowing()) {
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.updater_confirm_title)
                .setMessage(R.string.updater_confirm_message)
                .setPositiveButton(R.string.updater_confirm_install, (d, w) -> {
                    Intent confirm = pendingConfirm;
                    if (confirm == null) {
                        return;
                    }
                    try {
                        activity.startActivity(new Intent(confirm));
                    } catch (Exception e) {
                        LimeLog.warning("SelfUpdater: can't show install prompt: " + e);
                        showError(activity, activity.getString(R.string.updater_error_install,
                                String.valueOf(e.getMessage())));
                    }
                })
                .setNegativeButton(R.string.update_available_later, null)
                .create();
        focusPositiveOnShow(dialog);
        installButtonDialog = dialog;
        dialog.show();
        TvFocus.style(dialog);
    }

    /** The session ended (installed, cancelled or failed): forget its prompt. */
    public static void onSessionFinished(int sessionId) {
        if (sessionId < 0 || sessionId == pendingSessionId) {
            pendingConfirm = null;
            pendingSessionId = -1;
        }
        if (sessionId < 0 || sessionId == committedSessionId) {
            committedSessionId = -1;
            dismissInstalling();
        }
    }

    /**
     * The install was cancelled or failed: tell the user, and offer to try again. Returns false
     * when the session isn't one started since the app opened (such as a leftover dropped by
     * cleanUp), so there is nothing to tell.
     */
    public static boolean onInstallFailed(int sessionId, String message, boolean canRetry) {
        if (sessionId < 0 || sessionId != committedSessionId) {
            return false;
        }
        failedRelease = committedRelease;
        failedMessage = message;
        failedCanRetry = canRetry;
        onSessionFinished(sessionId);
        Activity activity = resumedActivity.get();
        if (activity != null) {
            showFailureIfAny(activity);
        }
        return true;
    }

    /**
     * The system refused the update by itself, before asking anything: HyperOS answers ABORTED
     * "Permission denied" to a session that asks to install without a prompt (the user pressing
     * Cancel says "User rejected permissions"). Install the same APK again, this time with
     * Android's confirmation screen. Returns false when it can't: then the failure is told.
     */
    public static boolean retryIfRefused(Context context, int sessionId, String message) {
        if (sessionId < 0 || sessionId != committedSessionId || !committedSilent ||
                message == null || !message.contains("Permission denied")) {
            return false;
        }
        final Context app = context.getApplicationContext();
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(KEY_NO_SILENT, Build.FINGERPRINT).apply();
        final UpdateChecker.Release release = committedRelease;
        if (busy || release == null || keptApkFor(release) == null) {
            return false;
        }
        LimeLog.info("SelfUpdater: update without a prompt refused, trying with Android's prompt");
        // "Installing..." stays on screen until Android answers again
        committedSessionId = -1;
        busy = true;
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            final String error = install(app, release, new boolean[1], null);
            main.post(() -> {
                if (error != null) {
                    dismissInstalling();
                    failedRelease = release;
                    failedMessage = error;
                    failedCanRetry = true;
                    Activity activity = resumedActivity.get();
                    if (activity != null) {
                        showFailureIfAny(activity);
                    }
                }
            });
        }, "SelfUpdater").start();
        return true;
    }

    private static boolean silentAllowed(Context context) {
        return !Build.FINGERPRINT.equals(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_NO_SILENT, null));
    }

    /** The APK of this release if it was already downloaded and checked, or null. */
    private static File keptApkFor(UpdateChecker.Release release) {
        File file = keptApk;
        return file != null && keptApkBuild == release.build && file.length() > 0 ? file : null;
    }

    private static void showFailureIfAny(final Activity activity) {
        final UpdateChecker.Release release = failedRelease;
        if (release == null || activity.isFinishing()) {
            return;
        }
        failedRelease = null;
        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(R.string.updater_error_title)
                .setMessage(failedMessage);
        if (failedCanRetry) {
            builder.setPositiveButton(R.string.updater_retry, (d, w) -> start(activity, release))
                    .setNegativeButton(R.string.update_available_later, null);
        } else {
            builder.setPositiveButton(android.R.string.ok, null);
        }
        AlertDialog dialog = builder.create();
        focusPositiveOnShow(dialog);
        dialog.show();
        TvFocus.style(dialog);
    }

    /** True while Android has the downloaded update and hasn't answered yet. */
    private static boolean waitingForAndroid(Context context) {
        int session = committedSessionId;
        if (session < 0) {
            return false;
        }
        if (SystemClock.elapsedRealtime() - committedAtMs < COMMIT_ANSWER_TIMEOUT_MS) {
            try {
                if (context.getPackageManager().getPackageInstaller().getSessionInfo(session) != null) {
                    return true;
                }
            } catch (Exception ignored) {
            }
        }
        LimeLog.warning("SelfUpdater: no answer from Android for session " + session);
        onSessionFinished(session);
        return false;
    }

    private static void showInstalling(Activity activity) {
        if (activity.isFinishing() || activity.isDestroyed() ||
                (installingDialog != null && installingDialog.isShowing())) {
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.updater_installing_title)
                .setMessage(R.string.updater_installing)
                .setPositiveButton(R.string.updater_installing_hide, null)
                .create();
        dialog.setOwnerActivity(activity);
        focusPositiveOnShow(dialog);
        installingDialog = dialog;
        dialog.show();
        TvFocus.style(dialog);
    }

    private static void dismissInstalling() {
        AlertDialog dialog = installingDialog;
        installingDialog = null;
        if (dialog != null) {
            try {
                dialog.dismiss();
            } catch (Exception ignored) {
                // Activity already gone
            }
        }
    }

    /** True when a downloaded update is still waiting for the user's OK on Android's screen. */
    private static boolean pendingSessionAlive(Context context) {
        if (pendingConfirm == null || pendingSessionId < 0) {
            return false;
        }
        try {
            if (context.getPackageManager().getPackageInstaller().getSessionInfo(pendingSessionId) != null) {
                return true;
            }
        } catch (Exception ignored) {
        }
        onSessionFinished(pendingSessionId);
        return false;
    }

    /** Called from the "Update" button of the new-version dialog. */
    static void start(Activity activity, UpdateChecker.Release release) {
        trackActivities(activity);
        if (busy) {
            return;
        }
        if (pendingSessionAlive(activity)) {
            // Already downloaded and waiting for the OK: show Android's screen again, don't
            // download it all a second time
            showConfirm(activity);
            return;
        }
        if (waitingForAndroid(activity)) {
            // Android is still checking or installing it: say so, don't download it again
            showInstalling(activity);
            return;
        }
        if (release.apkUrl == null) {
            // No APK for this device in the release: fall back to the release page
            openInBrowser(activity, release.pageUrl);
            return;
        }
        if (Boolean.FALSE.equals(signedWithReleaseKey(activity))) {
            // Android would refuse it after the download: say so now
            showReinstallDialog(activity, release, null);
            return;
        }
        if (!canInstall(activity)) {
            pendingRelease = release;
            showPermissionDialog(activity);
            return;
        }
        download(activity, release);
    }

    /**
     * Called from PcView.onResume: when the user comes back from Settings after allowing
     * "install unknown apps", go on with the update they asked for.
     */
    public static void onResume(Activity activity) {
        UpdateChecker.Release release = pendingRelease;
        if (release != null && canInstall(activity)) {
            pendingRelease = null;
            download(activity, release);
        }
    }

    /** Drops install sessions and APK files left by an update that never finished. */
    static void cleanUp(Context context) {
        try {
            PackageInstaller installer = context.getPackageManager().getPackageInstaller();
            for (PackageInstaller.SessionInfo info : installer.getMySessions()) {
                if (!busy && info.getSessionId() != pendingSessionId &&
                        info.getSessionId() != committedSessionId) {
                    LimeLog.info("SelfUpdater: abandoning leftover session " + info.getSessionId());
                    installer.abandonSession(info.getSessionId());
                }
            }
        } catch (Exception e) {
            LimeLog.info("SelfUpdater: cleanup failed: " + e);
        }
        // Leftovers of an older Diana that downloaded to cache
        File[] old = context.getCacheDir().listFiles((dir, name) ->
                name.endsWith(".apk") && !busy && keptApk == null);
        if (old != null) {
            for (File f : old) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }

    private static boolean canInstall(Context context) {
        return Build.VERSION.SDK_INT < 26 || context.getPackageManager().canRequestPackageInstalls();
    }

    private static void showPermissionDialog(final Activity activity) {
        int steps;
        if (DeviceClass.isFireTv(activity)) {
            steps = R.string.updater_permission_steps_firetv;
        } else if (DeviceClass.isTv(activity)) {
            steps = R.string.updater_permission_steps_tv;
        } else {
            steps = R.string.updater_permission_steps_phone;
        }

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.updater_permission_title)
                .setMessage(activity.getString(R.string.updater_permission_message) + "\n\n" +
                        activity.getString(steps))
                .setPositiveButton(R.string.updater_permission_open, (d, w) -> openInstallSettings(activity))
                .setNegativeButton(R.string.update_available_later, (d, w) -> pendingRelease = null)
                .setOnCancelListener(d -> pendingRelease = null)
                .create();
        focusPositiveOnShow(dialog);
        dialog.show();
        TvFocus.style(dialog);
    }

    private static void openInstallSettings(Activity activity) {
        // The per-app screen exists on phones and most TVs (Android 8+); some TV and Fire TV
        // builds lack it, so fall back to the security screen, then to Settings itself.
        Intent[] candidates = new Intent[] {
                Build.VERSION.SDK_INT >= 26 ?
                        new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + activity.getPackageName())) : null,
                new Intent(Settings.ACTION_SECURITY_SETTINGS),
                new Intent(Settings.ACTION_SETTINGS),
        };
        for (Intent intent : candidates) {
            if (intent == null) {
                continue;
            }
            try {
                activity.startActivity(intent);
                return;
            } catch (ActivityNotFoundException | SecurityException e) {
                LimeLog.info("SelfUpdater: no settings screen for " + intent.getAction());
            }
        }
        Toast.makeText(activity, R.string.updater_permission_manual, Toast.LENGTH_LONG).show();
    }

    private static final class ProgressUi {
        final AlertDialog dialog;
        final ProgressBar bar;
        final TextView text;

        ProgressUi(Activity activity, Runnable onCancel) {
            int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
            LinearLayout layout = new LinearLayout(activity);
            layout.setOrientation(LinearLayout.VERTICAL);
            layout.setPadding(pad, pad / 2, pad, 0);

            bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setIndeterminate(true);
            layout.addView(bar, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

            text = new TextView(activity);
            text.setGravity(Gravity.END);
            layout.addView(text);

            dialog = new AlertDialog.Builder(activity)
                    .setTitle(R.string.updater_downloading)
                    .setView(layout)
                    .setCancelable(false)
                    .setNegativeButton(android.R.string.cancel, (d, w) -> onCancel.run())
                    .create();
            dialog.setOnShowListener(d -> {
                // The only button: give it focus so the remote's OK/Back act on it
                Button cancel = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
                if (cancel != null) {
                    cancel.setFocusable(true);
                    cancel.requestFocus();
                }
            });
        }

        void update(long done, long total) {
            if (total > 0) {
                bar.setIndeterminate(false);
                bar.setProgress((int) (done * 100 / total));
                text.setText(String.format(Locale.ROOT, "%.1f / %.1f MB", done / 1048576.0, total / 1048576.0));
            } else {
                text.setText(String.format(Locale.ROOT, "%.1f MB", done / 1048576.0));
            }
        }

        void dismiss() {
            try {
                dialog.dismiss();
            } catch (Exception ignored) {
                // Activity already gone
            }
        }
    }

    private static void download(final Activity activity, final UpdateChecker.Release release) {
        if (busy || activity.isFinishing()) {
            return;
        }

        // Room for one copy of the APK plus a margin for the install itself
        if (release.apkSize > 0 && keptApkFor(release) == null) {
            long free = Environment.getDataDirectory().getUsableSpace();
            long needed = release.apkSize * 2 + 20L * 1024 * 1024;
            if (free < needed) {
                showError(activity, activity.getString(R.string.updater_no_space,
                        (needed - free) / 1048576 + 1));
                return;
            }
        }

        busy = true;
        LimeLog.info("SelfUpdater: downloading build " + release.build + " from " + release.apkUrl);
        final Context app = activity.getApplicationContext();
        final Handler main = new Handler(Looper.getMainLooper());
        final boolean[] cancelled = {false};
        final ProgressUi ui = new ProgressUi(activity, () -> cancelled[0] = true);
        ui.dialog.show();
        TvFocus.style(ui.dialog);

        new Thread(() -> {
            final int before = committedSessionId;
            final String error = install(app, release, cancelled,
                    (done, total) -> main.post(() -> ui.update(done, total)));
            main.post(() -> {
                ui.dismiss();
                if (error != null) {
                    showError(activity, error);
                } else if (committedSessionId >= 0 && committedSessionId != before &&
                        committedSessionId != pendingSessionId) {
                    // Not answered yet (it may already have asked to confirm, or failed)
                    showInstalling(activity);
                }
            });
        }, "SelfUpdater").start();
    }

    /**
     * Fills an install session with the APK (downloading it unless it is already here) and hands
     * it to Android. Runs on a background thread with "busy" set, and clears it. Returns the error
     * to show, or null when Android has it or the user cancelled.
     */
    private static String install(Context app, UpdateChecker.Release release, boolean[] cancelled,
                                  ProgressListener listener) {
        PackageInstaller installer = app.getPackageManager().getPackageInstaller();
        int sessionId = -1;
        PackageInstaller.Session session = null;
        String error = null;
        boolean committed = false;
        try {
            PackageInstaller.SessionParams params =
                    new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            // Locked to our package, or to Diana's new name when this is the old app
            // (PackageMigration): Android refuses any other APK
            final String target = PackageMigration.installTarget(app, release.packageName);
            final boolean selfUpdate = target.equals(app.getPackageName());
            params.setAppPackageName(target);
            if (release.apkSize > 0) {
                params.setSize(release.apkSize);
            }
            final boolean silent = Build.VERSION.SDK_INT >= 31 && selfUpdate && silentAllowed(app);
            if (silent) {
                // Updating ourselves: Android 12+ can skip its prompt when it allows it
                params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED);
            }
            sessionId = installer.createSession(params);
            session = installer.openSession(sessionId);

            File kept = keptApkFor(release);
            if (kept != null) {
                copyApk(kept, session);
            } else {
                streamApk(app, release, session, cancelled, listener);
            }

            if (cancelled[0]) {
                throw new InterruptedException();
            }

            Intent status = new Intent(app, UpdateInstallReceiver.class).setAction(ACTION_INSTALL_STATUS)
                    .putExtra(UpdateInstallReceiver.EXTRA_TARGET, target)
                    .putExtra(UpdateInstallReceiver.EXTRA_SESSION, sessionId);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) {
                // The installer fills in the status extras
                flags |= PendingIntent.FLAG_MUTABLE;
            }
            PendingIntent pi = PendingIntent.getBroadcast(app, sessionId, status, flags);
            // Before commit(): Android's answer can arrive right away
            busy = false;
            committedRelease = release;
            committedSilent = silent;
            committedAtMs = SystemClock.elapsedRealtime();
            committedSessionId = sessionId;
            session.commit(pi.getIntentSender());
            committed = true;
            LimeLog.info("SelfUpdater: session " + sessionId + " committed for build " + release.build +
                    (silent ? "" : " (with prompt)"));
        } catch (InterruptedException e) {
            LimeLog.info("SelfUpdater: cancelled");
        } catch (ChecksumException e) {
            error = app.getString(R.string.updater_error_corrupt);
        } catch (Exception e) {
            LimeLog.warning("SelfUpdater: download failed: " + e);
            error = app.getString(R.string.updater_error_download, String.valueOf(e.getMessage()));
        } finally {
            if (session != null) {
                session.close();
            }
            if (!committed) {
                if (sessionId >= 0) {
                    if (committedSessionId == sessionId) {
                        committedSessionId = -1;
                    }
                    // Discards the partial APK
                    try {
                        installer.abandonSession(sessionId);
                    } catch (Exception ignored) {
                    }
                }
                busy = false;
            }
        }
        return error;
    }

    private static void copyApk(File from, PackageInstaller.Session session) throws IOException {
        try (InputStream in = new FileInputStream(from);
             OutputStream out = session.openWrite("diana.apk", 0, from.length())) {
            byte[] buf = new byte[64 * 1024];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
            }
            session.fsync(out);
        }
        LimeLog.info("SelfUpdater: using the APK already downloaded");
    }

    private interface ProgressListener {
        void onProgress(long done, long total);
    }

    private static final class ChecksumException extends IOException {
        ChecksumException() {
            super("SHA-256 mismatch");
        }
    }

    private static void streamApk(Context app, UpdateChecker.Release release, PackageInstaller.Session session,
                                  boolean[] cancelled, ProgressListener listener) throws Exception {
        // Keep a copy to try again without downloading, only where there is room to spare
        File copy = null;
        OutputStream copyOut = null;
        if (release.apkSize > 0 && release.apkSha256 != null &&
                app.getCacheDir().getUsableSpace() > release.apkSize * 3 + 50L * 1024 * 1024) {
            try {
                copy = new File(app.getCacheDir(), "update.apk");
                keptApk = null;
                copyOut = new FileOutputStream(copy);
            } catch (IOException e) {
                copyOut = null;
            }
        }
        boolean copyOk = false;
        HttpURLConnection conn = (HttpURLConnection) new URL(release.apkUrl).openConnection();
        try {
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "Diana-Updater");
            if (conn.getResponseCode() != 200) {
                throw new IOException("HTTP " + conn.getResponseCode());
            }
            long total = conn.getContentLength() > 0 ? conn.getContentLength() : release.apkSize;

            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            try (InputStream in = conn.getInputStream();
                 OutputStream out = session.openWrite("diana.apk", 0, total > 0 ? total : -1)) {
                byte[] buf = new byte[64 * 1024];
                long done = 0, lastReport = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    if (cancelled[0]) {
                        return;
                    }
                    out.write(buf, 0, n);
                    if (copyOut != null) {
                        try {
                            copyOut.write(buf, 0, n);
                        } catch (IOException e) {
                            // Only the copy failed: go on without it
                            closeQuietly(copyOut);
                            copyOut = null;
                        }
                    }
                    sha.update(buf, 0, n);
                    done += n;
                    if (done - lastReport >= 256 * 1024) {
                        lastReport = done;
                        listener.onProgress(done, total);
                    }
                }
                session.fsync(out);
                listener.onProgress(done, total);
                if (total > 0 && done != total) {
                    throw new IOException("incomplete download (" + done + "/" + total + ")");
                }
            }

            String got = toHex(sha.digest());
            if (release.apkSha256 != null && !release.apkSha256.equalsIgnoreCase(got)) {
                LimeLog.warning("SelfUpdater: SHA-256 mismatch, expected " + release.apkSha256 + " got " + got);
                throw new ChecksumException();
            }
            LimeLog.info("SelfUpdater: downloaded " + release.apkUrl + " sha256=" + got +
                    (release.apkSha256 != null ? " (verified)" : " (no digest from GitHub)"));
            if (copyOut != null) {
                copyOut.close();
                copyOk = true;
                keptApkBuild = release.build;
                keptApk = copy;
            }
        } finally {
            conn.disconnect();
            if (!copyOk) {
                closeQuietly(copyOut);
                if (copy != null) {
                    //noinspection ResultOfMethodCallIgnored
                    copy.delete();
                }
            }
        }
    }

    private static void closeQuietly(OutputStream out) {
        if (out != null) {
            try {
                out.close();
            } catch (IOException ignored) {
            }
        }
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format(Locale.ROOT, "%02x", b));
        }
        return sb.toString();
    }

    static void showError(Activity activity, String message) {
        if (activity.isFinishing() || (Build.VERSION.SDK_INT >= 17 && activity.isDestroyed())) {
            Toast.makeText(activity.getApplicationContext(), message, Toast.LENGTH_LONG).show();
            return;
        }
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.updater_error_title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .create();
        focusPositiveOnShow(dialog);
        dialog.show();
        TvFocus.style(dialog);
    }

    static void focusPositiveOnShow(final AlertDialog dialog) {
        dialog.setOnShowListener(d -> {
            Button b = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (b != null) {
                b.setFocusable(true);
                b.requestFocus();
            }
        });
    }

    static void openInBrowser(Activity activity, String url) {
        if (url == null) {
            return;
        }
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            LimeLog.info("SelfUpdater: no app to open " + url);
        }
    }
}
