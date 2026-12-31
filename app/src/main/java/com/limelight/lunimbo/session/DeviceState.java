package com.limelight.lunimbo.session;

import android.annotation.TargetApi;
import android.content.Context;
import android.os.Build;
import android.os.PowerManager;

import com.limelight.LimeLog;

/** Battery saver and heat during a stream, for the report: both make a phone slow down. */
public final class DeviceState {
    private final PowerManager power;
    private boolean saverAtStart;
    private volatile int worstHeat = -1;
    private Object heatListener; // PowerManager.OnThermalStatusChangedListener: not a type before Android 10

    public DeviceState(Context context) {
        power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
    }

    public void start() {
        if (power == null) {
            return;
        }
        saverAtStart = power.isPowerSaveMode();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && heatListener == null) {
            try {
                startHeat();
            } catch (Throwable t) {
                LimeLog.warning("Device state: no thermal status: " + t);
            }
        }
    }

    public void stop() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && heatListener != null) {
            stopHeat();
        }
    }

    @TargetApi(Build.VERSION_CODES.Q)
    private void startHeat() {
        PowerManager.OnThermalStatusChangedListener listener = this::onHeat;
        onHeat(power.getCurrentThermalStatus());
        power.addThermalStatusListener(listener);
        heatListener = listener;
    }

    @TargetApi(Build.VERSION_CODES.Q)
    private void stopHeat() {
        try {
            power.removeThermalStatusListener((PowerManager.OnThermalStatusChangedListener) heatListener);
        } catch (Throwable ignored) {}
        heatListener = null;
    }

    private void onHeat(int status) {
        worstHeat = Math.max(worstHeat, status);
    }

    /** To ask when the stream ends. */
    public String text() {
        return power != null ? text(saverAtStart || power.isPowerSaveMode(), worstHeat) : "";
    }

    /** @param heat PowerManager.THERMAL_STATUS_*, or -1 if unknown */
    static String text(boolean saver, int heat) {
        return "battery saver: " + (saver ? "on" : "off") + ", worst thermal status: " + heatName(heat);
    }

    private static String heatName(int heat) {
        switch (heat) {
            case 0: return "none";
            case 1: return "light";
            case 2: return "moderate (slows down)";
            case 3: return "severe (slows down a lot)";
            case 4: return "critical";
            case 5: return "emergency";
            case 6: return "shutdown";
            default: return "unknown";
        }
    }
}
