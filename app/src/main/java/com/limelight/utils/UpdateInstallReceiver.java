package com.limelight.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

import com.limelight.LimeLog;
import com.limelight.R;

/**
 * Gets the result of a Diana self-update session (see SelfUpdater) and shows Android's
 * "install this update?" screen when the system asks for the user's confirmation.
 */
public class UpdateInstallReceiver extends BroadcastReceiver {
    static final String EXTRA_TARGET = "diana_install_target";


    @Override
    public void onReceive(Context context, Intent intent) {
        if (!SelfUpdater.ACTION_INSTALL_STATUS.equals(intent.getAction())) {
            return;
        }
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        LimeLog.info("SelfUpdater: install status " + status + " " +
                intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
        switch (status) {
            case PackageInstaller.STATUS_PENDING_USER_ACTION: {
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    try {
                        context.startActivity(confirm);
                    } catch (Exception e) {
                        LimeLog.warning("UpdateInstallReceiver: can't show install prompt: " + e);
                        Toast.makeText(context, context.getString(R.string.updater_error_install,
                                String.valueOf(e.getMessage())), Toast.LENGTH_LONG).show();
                    }
                }
                break;
            }
            case PackageInstaller.STATUS_SUCCESS: {
                // Usually not reached: Android stops the old app as it replaces it. It is reached
                // when Diana was installed under its new package name: open it, so it brings over
                // the PCs and settings right away (PackageMigration)
                String target = intent.getStringExtra(EXTRA_TARGET);
                if (target != null && !target.equals(context.getPackageName())) {
                    PackageMigration.launchNewApp(context, target);
                }
                break;
            }
            case PackageInstaller.STATUS_FAILURE_ABORTED:
                // The user pressed Cancel on Android's prompt; the session data is discarded
                break;
            default: {
                String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
                LimeLog.warning("UpdateInstallReceiver: install failed: " + status + " " + msg);
                int text = status == PackageInstaller.STATUS_FAILURE_STORAGE ?
                        R.string.updater_error_storage :
                        status == PackageInstaller.STATUS_FAILURE_CONFLICT ||
                                status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ?
                        R.string.updater_error_signature : 0;
                Toast.makeText(context, text != 0 ? context.getString(text) :
                        context.getString(R.string.updater_error_install, String.valueOf(msg)),
                        Toast.LENGTH_LONG).show();
                break;
            }
        }
    }
}
