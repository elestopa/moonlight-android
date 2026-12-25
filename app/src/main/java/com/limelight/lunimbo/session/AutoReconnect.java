package com.limelight.lunimbo.session;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.os.Build;
import android.os.SystemClock;

import com.limelight.LimeLog;

/**
 * Connects again by itself after a stream drops. {@link ReconnectPolicy} decides whether it is worth
 * trying; this class waits for the network and starts the stream screen again.
 */
public final class AutoReconnect {
    /**
     * When the first drop happened (elapsedRealtime). It travels in the intent of the new stream
     * screen, so that all attempts after one drop share the same minute.
     */
    public static final String EXTRA_FIRST_DROP_AT = "AutoReconnectAt";
    private static final long SETTLE_MS = 1000;
    private static final long NETWORK_CHECK_MS = 250;

    private final Activity activity;

    public AutoReconnect(Activity activity) {
        this.activity = activity;
    }

    /** This stream screen was opened by an automatic reconnection. */
    public boolean isReconnection() {
        return activity.getIntent().hasExtra(EXTRA_FIRST_DROP_AT);
    }

    /** It was, and there is still time for more attempts. */
    public boolean isInsideWindow() {
        return ReconnectPolicy.insideWindow(firstDropAt(), SystemClock.elapsedRealtime());
    }

    /** The reconnection failed for good, and not because the host said no. */
    public boolean gaveUp(int errorCode) {
        return firstDropAt() >= 0 && !ReconnectPolicy.isRefusal(errorCode);
    }

    public boolean shouldRetryAfterFailedAttempt(int errorCode, boolean externalDisplay) {
        return ReconnectPolicy.afterFailedAttempt(firstDropAt(), SystemClock.elapsedRealtime(), errorCode) &&
                canRestartStream(externalDisplay);
    }

    public boolean shouldRetryAfterDrop(int errorCode, int portTestResult, long streamedMs, boolean externalDisplay) {
        return ReconnectPolicy.canHelp(errorCode, portTestResult) &&
                ReconnectPolicy.afterDrop(firstDropAt(), SystemClock.elapsedRealtime(), streamedMs) &&
                canRestartStream(externalDisplay);
    }

    /** Waits for the network in the background and then replaces the stream screen with a new one. */
    public void start() {
        LimeLog.info("Stream dropped, reconnecting automatically");

        final long now = SystemClock.elapsedRealtime();
        final long dropAt = ReconnectPolicy.insideWindow(firstDropAt(), now) ? firstDropAt() : now;
        final Intent reconnectIntent = new Intent(activity.getIntent());
        new Thread() {
            @Override
            public void run() {
                long windowStart = dropAt;
                try {
                    // Give conn.stop() a moment and wait for the network to come back.
                    // Time without any network doesn't use up the minute of attempts: a Wi-Fi
                    // that came back after 70 s used to end in an error 1-2 s before it returned.
                    sleep(SETTLE_MS);
                    boolean waited = false;
                    while (!isNetworkConnected() &&
                            ReconnectPolicy.keepWaitingForNetwork(dropAt, SystemClock.elapsedRealtime())) {
                        waited = true;
                        sleep(NETWORK_CHECK_MS);
                    }
                    long back = SystemClock.elapsedRealtime();
                    if (waited && isNetworkConnected() && !ReconnectPolicy.insideWindow(windowStart, back)) {
                        LimeLog.info("Network back after the reconnect window, trying again");
                        windowStart = back;
                    }
                } catch (InterruptedException e) {
                    return;
                }
                reconnectIntent.putExtra(EXTRA_FIRST_DROP_AT, windowStart);

                activity.runOnUiThread(() -> {
                    if (activity.isFinishing()) {
                        // Cancelled with Back
                        return;
                    }

                    // Game is singleTask: finish first so a fresh instance is created
                    // instead of delivering onNewIntent() to this one
                    activity.finish();
                    activity.startActivity(reconnectIntent);
                    activity.overridePendingTransition(0, 0);
                });
            }
        }.start();
    }

    private long firstDropAt() {
        return activity.getIntent().getLongExtra(EXTRA_FIRST_DROP_AT, -1);
    }

    private boolean canRestartStream(boolean externalDisplay) {
        // Keep it simple with external displays and picture-in-picture
        if (externalDisplay) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity.isInPictureInPictureMode()) {
            return false;
        }

        return !activity.isFinishing();
    }

    @SuppressWarnings("deprecation")
    private boolean isNetworkConnected() {
        ConnectivityManager cm = (ConnectivityManager) activity.getSystemService(Context.CONNECTIVITY_SERVICE);
        if (cm == null) {
            return true;
        }
        android.net.NetworkInfo info = cm.getActiveNetworkInfo();
        return info != null && info.isConnected();
    }
}
