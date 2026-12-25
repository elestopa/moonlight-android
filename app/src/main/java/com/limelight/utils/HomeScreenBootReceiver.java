package com.limelight.utils;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.limelight.lunimbo.ui.HomeScreenGames;

/**
 * Fire TV forgets recommendations when it restarts: put the recent games back
 * on the home screen.
 */
public class HomeScreenBootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) &&
                !Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            return;
        }
        final PendingResult result = goAsync();
        final Context appContext = context.getApplicationContext();
        new Thread(() -> {
            try {
                HomeScreenGames.restoreAfterBoot(appContext);
            } finally {
                result.finish();
            }
        }, "HomeScreenBoot").start();
    }
}
