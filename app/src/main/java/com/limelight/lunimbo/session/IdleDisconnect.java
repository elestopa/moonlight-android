package com.limelight.lunimbo.session;

import android.app.Activity;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.limelight.R;

/**
 * Desconectar si no se usa: si durante el tiempo elegido no llega ninguna entrada
 * (mando, teclado, ratón o táctil), avisa con una cuenta atrás y luego cierra la
 * conexión con el PC. Cualquier botón durante la cuenta atrás la cancela.
 *
 * Al pasar a segundo plano (botón Home) la conexión ya se cerraba antes; esto cubre
 * el stream que se queda abierto en pantalla o en imagen en imagen sin que nadie lo use.
 */
public class IdleDisconnect {
    public interface Host {
        /** Last input actually sent to the PC (elapsedRealtime), or 0 if unknown. */
        long getLastStreamInputAtMs();
        boolean isInPip();
        void onIdleTimeout();
    }

    private static final long WARNING_MS = 60_000;
    private static final long CHECK_INTERVAL_MS = 1000;

    private final Activity activity;
    private final Host host;
    private final long timeoutMs;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private long lastLocalActivityAtMs = SystemClock.elapsedRealtime();
    private boolean running;
    private TextView warningView;

    public IdleDisconnect(Activity activity, Host host, int timeoutMinutes) {
        this.activity = activity;
        this.host = host;
        this.timeoutMs = timeoutMinutes * 60_000L;
    }

    public static boolean isEnabled(int timeoutMinutes) {
        return timeoutMinutes > 0;
    }

    public void start() {
        if (running || timeoutMs <= 0) {
            return;
        }
        running = true;
        lastLocalActivityAtMs = SystemClock.elapsedRealtime();
        handler.postDelayed(checkRunnable, CHECK_INTERVAL_MS);
    }

    public void stop() {
        running = false;
        handler.removeCallbacks(checkRunnable);
        hideWarning();
    }

    /** Any key, touch or motion seen by the activity (also menus that send nothing to the PC). */
    public void onUserActivity() {
        lastLocalActivityAtMs = SystemClock.elapsedRealtime();
        if (warningView != null) {
            hideWarning();
        }
    }

    /** @return true if the key only cancelled the countdown and must not reach the game */
    public boolean onKey(KeyEvent event) {
        boolean wasWarning = warningView != null;
        onUserActivity();
        return wasWarning && event.getAction() == KeyEvent.ACTION_DOWN;
    }

    public void onGenericMotion(MotionEvent event) {
        // Sticks are left to NvConnection, which only counts them after the deadzone: a resting
        // stick that drifts a little sends motion events nonstop and would never let it disconnect
        if (event.getActionMasked() != MotionEvent.ACTION_HOVER_MOVE &&
                !event.isFromSource(InputDevice.SOURCE_CLASS_JOYSTICK)) {
            onUserActivity();
        }
    }

    private final Runnable checkRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running) {
                return;
            }

            long now = SystemClock.elapsedRealtime();
            long lastActivity = Math.max(lastLocalActivityAtMs, host.getLastStreamInputAtMs());
            long idleMs = now - lastActivity;
            long leftMs = timeoutMs - idleMs;

            if (leftMs <= 0) {
                stop();
                host.onIdleTimeout();
                return;
            }

            if (leftMs <= WARNING_MS) {
                showWarning((int) ((leftMs + 999) / 1000));
            } else if (warningView != null) {
                // Input arrived through the stream (e.g. USB pad) since the warning appeared
                hideWarning();
            }

            handler.postDelayed(this, CHECK_INTERVAL_MS);
        }
    };

    private void showWarning(int secondsLeft) {
        if (host.isInPip()) {
            // Too small to read: just disconnect when the time is up
            hideWarning();
            return;
        }

        if (warningView == null) {
            ViewGroup root = activity.findViewById(android.R.id.content);
            if (root == null) {
                return;
            }

            // Same look as the connection warnings (semi-transparent black, large text)
            TextView view = new TextView(activity);
            view.setTextAppearance(activity, android.R.style.TextAppearance_Large);
            view.setTextColor(Color.WHITE);
            view.setBackgroundColor(0x80000000);
            view.setGravity(Gravity.CENTER);
            int pad = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 12,
                    activity.getResources().getDisplayMetrics());
            view.setPadding(pad * 2, pad, pad * 2, pad);
            view.setFocusable(false);
            view.setClickable(false);
            view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);

            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER);
            root.addView(view, params);
            warningView = view;
        }

        warningView.setText(activity.getString(R.string.idle_disconnect_warning, secondsLeft));
    }

    private void hideWarning() {
        if (warningView != null) {
            ViewGroup parent = (ViewGroup) warningView.getParent();
            if (parent != null) {
                parent.removeView(warningView);
            }
            warningView = null;
        }
    }
}
