package com.limelight.utils;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.preference.PreferenceManager;

import com.limelight.BuildConfig;
import com.limelight.LimeLog;
import com.limelight.PcView;
import com.limelight.R;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.lunimbo.update.UpdateChecker;

/**
 * Phones only: once a day, Android runs this job to look for a new Diana build and, if there is
 * one, posts a notification, so the user hears about it without opening Diana.
 *
 * Battery: one small HTTPS request a day (the same GitHub call as the in-app check), batched by
 * JobScheduler with other apps' work, only with a network and (Android 8+) not on low battery.
 * No service stays running and nothing wakes the phone up on its own.
 *
 * TVs don't get it: the PC list and the game list check every time they come back (UpdateChecker).
 */
public class UpdateCheckJob extends JobService {
    // Unique in the app: no other code here uses JobScheduler
    private static final int JOB_ID = 0x0D1A0A;
    private static final long PERIOD_MS = 24L * 60 * 60 * 1000;

    /** CheckBoxPreference in Settings > Others (phones only) */
    public static final String PREF_NOTIFY = "checkbox_update_notifications";

    private static final String CHANNEL_ID = "diana_updates";
    private static final int NOTIFICATION_ID = 0x0D1A0B;

    public static boolean isSupported(Context context) {
        return BuildConfig.UPDATE_REPO != null && !BuildConfig.UPDATE_REPO.isEmpty() &&
                !DeviceClass.isTv(context);
    }

    public static boolean isEnabled(Context context) {
        return isSupported(context) &&
                PreferenceManager.getDefaultSharedPreferences(context).getBoolean(PREF_NOTIFY, true);
    }

    /** Schedules or cancels the daily check to match the setting. Cheap: call it on every start. */
    public static void sync(Context context) {
        try {
            JobScheduler js = (JobScheduler) context.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) {
                return;
            }
            if (!isEnabled(context)) {
                js.cancel(JOB_ID);
                return;
            }
            // Scheduling again would restart the 24 h count: leave a scheduled job alone
            if (isScheduled(js)) {
                return;
            }
            JobInfo.Builder builder = new JobInfo.Builder(JOB_ID,
                    new ComponentName(context, UpdateCheckJob.class))
                    .setPeriodic(PERIOD_MS)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    // Survives reboots (RECEIVE_BOOT_COMPLETED is in the manifest)
                    .setPersisted(true);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                builder.setRequiresBatteryNotLow(true);
            }
            int result = js.schedule(builder.build());
            LimeLog.info("UpdateCheckJob: scheduled, result " + result);
        } catch (Exception e) {
            // Some OEM builds limit jobs per app: the in-app check still works
            LimeLog.warning("UpdateCheckJob: can't schedule: " + e);
        }
    }

    private static boolean isScheduled(JobScheduler js) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            return js.getPendingJob(JOB_ID) != null;
        }
        for (JobInfo job : js.getAllPendingJobs()) {
            if (job.getId() == JOB_ID) {
                return true;
            }
        }
        return false;
    }

    /** Android 13+: notifications need the user's OK. */
    public static boolean canNotify(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        final Context context = getApplicationContext();
        new Thread(() -> {
            try {
                if (isEnabled(context)) {
                    UpdateChecker.Release release = UpdateChecker.checkForNotification(context);
                    if (release != null) {
                        notify(context, release);
                    }
                }
            } catch (Exception e) {
                // No internet right now, GitHub down...: the next daily run tries again
                LimeLog.info("UpdateCheckJob: check failed: " + e);
            } finally {
                jobFinished(params, false);
            }
        }, "UpdateCheckJob").start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        // Stopped by Android (network lost...): run again later
        return true;
    }

    private static void notify(Context context, UpdateChecker.Release release) {
        if (!canNotify(context)) {
            // The in-app button on the PC list still shows the new version
            return;
        }
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            // Low importance: in the status bar and the shade, with no sound and no pop-up,
            // so it never gets in the way of a game
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    context.getString(R.string.updater_notification_channel),
                    NotificationManager.IMPORTANCE_LOW);
            channel.setShowBadge(true);
            nm.createNotificationChannel(channel);
        }

        Intent open = new Intent(context, PcView.class)
                .putExtra(UpdateChecker.EXTRA_SHOW_UPDATE, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent pi = PendingIntent.getActivity(context, 0, open, piFlags);

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O ?
                new Notification.Builder(context, CHANNEL_ID) : new Notification.Builder(context);
        String text = context.getString(R.string.updater_notification_text, release.name, BuildConfig.DIANA_BUILD);
        builder.setSmallIcon(R.drawable.ic_system_update)
                .setContentTitle(context.getString(release.prerelease ?
                        R.string.updater_testing_title : R.string.update_available_title))
                .setContentText(text)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true);
        if (release.notes != null) {
            builder.setStyle(new Notification.BigTextStyle()
                    .bigText(text + "\n\n" + release.notes));
        }
        try {
            nm.notify(NOTIFICATION_ID, builder.build());
            UpdateChecker.markNotified(context, release);
        } catch (SecurityException e) {
            LimeLog.warning("UpdateCheckJob: can't notify: " + e);
        }
    }

    /** The user has the notice in front of them (or updated): drop the notification. */
    public static void cancelNotification(Context context) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(NOTIFICATION_ID);
        }
    }
}
