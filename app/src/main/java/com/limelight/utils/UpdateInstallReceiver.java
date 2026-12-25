package com.limelight.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.stats.CrashLog;
import com.limelight.lunimbo.update.PackageMigration;
import com.limelight.lunimbo.update.SelfUpdater;

/**
 * Gets the result of a Diana self-update session (see SelfUpdater) and shows Android's
 * "install this update?" screen when the system asks for the user's confirmation.
 */
public class UpdateInstallReceiver extends BroadcastReceiver {
    public static final String EXTRA_TARGET = "diana_install_target";
    public static final String EXTRA_SESSION = "diana_install_session";


    @Override
    public void onReceive(Context context, Intent intent) {
        if (!SelfUpdater.ACTION_INSTALL_STATUS.equals(intent.getAction())) {
            return;
        }
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        int sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,
                intent.getIntExtra(EXTRA_SESSION, -1));
        LimeLog.info("SelfUpdater: install status " + status + " " +
                intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
        switch (status) {
            case PackageInstaller.STATUS_PENDING_USER_ACTION: {
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    // Shown from our activity in front (a start from here is often blocked)
                    SelfUpdater.onConfirmNeeded(context, sessionId, confirm);
                }
                return;
            }
            case PackageInstaller.STATUS_SUCCESS: {
                SelfUpdater.onSessionFinished(sessionId);
                // Usually not reached: Android stops the old app as it replaces it. It is reached
                // when Diana was installed under its new package name: open it, so it brings over
                // the PCs and settings right away (PackageMigration)
                String target = intent.getStringExtra(EXTRA_TARGET);
                if (target != null && !target.equals(context.getPackageName())) {
                    PackageMigration.launchNewApp(context, target);
                }
                break;
            }
            default: {
                // ABORTED is Cancel on Android's prompt, but also a phone's own security check
                // stopping it without any message, so it is told too
                String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                LimeLog.warning("UpdateInstallReceiver: install failed: " + status + " " + msg);
                boolean aborted = status == PackageInstaller.STATUS_FAILURE_ABORTED;
                if (aborted && SelfUpdater.retryIfRefused(context, sessionId, msg)) {
                    CrashLog.saveUpdateFailure(context, status, msg + " (tried again with prompt)");
                    return;
                }
                boolean signature = status == PackageInstaller.STATUS_FAILURE_CONFLICT ||
                        status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE;
                String text = aborted ? context.getString(R.string.updater_error_cancelled) :
                        status == PackageInstaller.STATUS_FAILURE_STORAGE ?
                                context.getString(R.string.updater_error_storage) :
                        signature ? context.getString(R.string.updater_error_signature) :
                        context.getString(R.string.updater_error_install, String.valueOf(msg));
                boolean told = SelfUpdater.onInstallFailed(sessionId, text, !signature);
                if (!told) {
                    SelfUpdater.onSessionFinished(sessionId);
                }
                // An aborted session we don't know is a leftover that cleanUp dropped
                if (told || !aborted) {
                    CrashLog.saveUpdateFailure(context, status, msg);
                }
                if (!told && !aborted) {
                    Toast.makeText(context, text, Toast.LENGTH_LONG).show();
                }
                break;
            }
        }
    }
}
