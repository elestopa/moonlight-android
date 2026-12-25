package com.limelight.lunimbo.session;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.net.ConnectivityManager;
import android.os.Build;
import android.util.DisplayMetrics;
import android.view.Display;

import com.limelight.LimeLog;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.utils.ServerHelper;

import java.util.Locale;

/**
 * On a metered network, asks the PC for the resolution the eye can use on this screen instead of
 * the one in the settings: a phone packs more pixels than can be told apart at arm's length, and
 * they all cost data. It never raises the resolution and never touches the frame rate.
 *
 * What the eye resolves is measured in pixels per degree. 20/20 vision is 60; the average limit for
 * still, high contrast patterns is 94 (Ashraf et al., Nature Communications 2025). 66 is a compromise
 * for a moving, compressed picture: small sharp text can look slightly softer. The distances are on
 * the short side on purpose (phones are held at about 36 cm on average), which asks for more pixels.
 */
public final class ScreenFit {
    static final double PIXELS_PER_DEGREE = 66;
    private static final double PHONE_INCHES = 7, PHONE_CM = 30;
    private static final double TABLET_INCHES = 10, TABLET_CM = 40;
    static final int LOWEST_LINES = 720;
    /** Saving less than this many lines isn't worth a scaled picture. */
    private static final double WORTH_IT = 0.93;
    private static final double SAME_SHAPE = 0.01;

    private ScreenFit() {}

    /** The screen of a phone or tablet: its real pixels and its pixels per inch. */
    static final class Screen {
        final int width, height;
        final double ppi;

        Screen(int width, int height, double ppi) {
            this.width = width;
            this.height = height;
            this.ppi = ppi;
        }

        double inches() {
            return Math.hypot(width, height) / ppi;
        }
    }

    /** Pixels per inch from what Android reports, or 0 if it can't be trusted. */
    static double trustedPpi(double xdpi, double ydpi, int densityDpi) {
        if (!(xdpi > 0) || !(ydpi > 0) || Math.max(xdpi, ydpi) / Math.min(xdpi, ydpi) > 1.1) {
            return 0;
        }
        double ppi = (xdpi + ydpi) / 2;
        // The density bucket is only approximate, but a screen isn't twice as dense as it says
        if (densityDpi > 0 && (ppi / densityDpi > 1.7 || ppi / densityDpi < 0.6)) {
            return 0;
        }
        return ppi;
    }

    /** Pixels per inch beyond which the eye gains little, at the usual distance for that size. */
    static double usefulPpi(double inches) {
        double t = Math.max(0, Math.min(1, (inches - PHONE_INCHES) / (TABLET_INCHES - PHONE_INCHES)));
        double cm = PHONE_CM + t * (TABLET_CM - PHONE_CM);
        return PIXELS_PER_DEGREE * Math.toDegrees(1) / (cm / 2.54);
    }

    /** {width, height} to ask for, or null to leave the stream as it is. */
    static int[] fit(int width, int height, Screen screen, boolean wholeScreen) {
        if (width <= 0 || height <= 0 || screen == null || !(screen.ppi > 0)
                || screen.width <= 0 || screen.height <= 0) {
            return null;
        }
        double inches = screen.inches();
        if (inches < 3.5 || inches > 16) {
            return null;
        }
        int longSide = Math.max(width, height);
        int shortSide = Math.min(width, height);
        // The stream may not be drawn 1:1: count its own pixels per inch once on the screen
        double alongLong = (double) Math.max(screen.width, screen.height) / longSide;
        double alongShort = (double) Math.min(screen.width, screen.height) / shortSide;
        double scale = wholeScreen ? Math.max(alongLong, alongShort) : Math.min(alongLong, alongShort);
        double streamPpi = screen.ppi / scale;

        int lines = (int) Math.ceil(Math.max(LOWEST_LINES, shortSide * usefulPpi(inches) / streamPpi));
        if (lines > shortSide * WORTH_IT) {
            return null;
        }

        // Sizes decoders like (multiples of 16 and 8), with the shape of the original
        double shape = (double) longSide / shortSide;
        int bestLong = 0, bestShort = 0;
        double bestError = Double.MAX_VALUE;
        int first = (lines + 7) / 8 * 8;
        for (int s = first; s <= first + 48 && s < shortSide; s += 8) {
            int l = (int) Math.round(s * shape / 16) * 16;
            double error = Math.abs((double) l / s / shape - 1);
            if (error < bestError) {
                bestError = error;
                bestLong = l;
                bestShort = s;
            }
            if (error < 0.003) {
                break;
            }
        }
        if (bestError >= SAME_SHAPE || bestLong >= longSide) {
            return null;
        }
        return width >= height ? new int[] {bestLong, bestShort} : new int[] {bestShort, bestLong};
    }

    /** Whether one is the same picture as the other with fewer pixels, as {@link #fit} leaves it. */
    public static boolean isSmallerCopy(int width, int height, int originalWidth, int originalHeight) {
        return width > 0 && height > 0 && width < originalWidth && height < originalHeight
                && Math.abs((double) width * originalHeight / ((double) height * originalWidth) - 1) < SAME_SHAPE;
    }

    /**
     * Automatic bitrate on a metered network for a stream with fewer pixels than the settings say.
     * In between keeping it (better picture, no saving) and lowering it with the pixels (same
     * picture, all of it saved): each pixel still gets more than it would at full resolution.
     */
    public static int bitrate(int kbps, int width, int height, int originalWidth, int originalHeight) {
        double pixels = (double) width * height / ((double) originalWidth * originalHeight);
        return pixels < 1 ? Math.max(500, (int) Math.round(kbps * Math.sqrt(pixels))) : kbps;
    }

    /** Most data an hour of that bitrate takes, in GB. */
    public static double gigabytesPerHour(int kbps) {
        return kbps * 3600.0 / 8 / 1_000_000;
    }

    /** {width, height} for a stream that starts now, or null to use the one in the settings. */
    static int[] forNow(Context context, PreferenceConfiguration config) {
        try {
            if (!config.meteredFitScreen || DeviceClass.isTv(context) || !isMetered(context) ||
                    (config.enableFullExDisplay && ServerHelper.getSecondaryDisplay(context) != null)) {
                return null;
            }
            return fit(config.width, config.height, screenOf(context),
                    config.videoScaleMode != PreferenceConfiguration.ScaleMode.FIT);
        } catch (Throwable t) {
            LimeLog.warning("ScreenFit: " + t);
            return null;
        }
    }

    private static boolean isMetered(Context context) {
        ConnectivityManager cm = (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
        return cm != null && cm.isActiveNetworkMetered();
    }

    private static Screen screenOf(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return null;
        }
        Display display = context.getSystemService(DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY);
        DisplayMetrics metrics = new DisplayMetrics();
        display.getRealMetrics(metrics);
        // Not densityDpi, which follows the text and display size chosen by the user
        int density = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N ?
                DisplayMetrics.DENSITY_DEVICE_STABLE : metrics.densityDpi;
        // The mode has the panel's pixels even if the system draws at a lower resolution
        Display.Mode mode = display.getMode();
        return new Screen(mode.getPhysicalWidth(), mode.getPhysicalHeight(),
                trustedPpi(metrics.xdpi, metrics.ydpi, density));
    }

    /** One line for the report: what was read from the screen and what it leads to. */
    public static String describe(Context context, PreferenceConfiguration config) {
        if (DeviceClass.isTv(context)) {
            return "not on TVs";
        }
        Screen screen = screenOf(context);
        if (screen == null || !(screen.ppi > 0)) {
            return "unknown screen size";
        }
        int[] size = fit(config.width, config.height, screen,
                config.videoScaleMode != PreferenceConfiguration.ScaleMode.FIT);
        return String.format(Locale.US, "%s, %.1f in, %.0f ppi, ", config.meteredFitScreen ? "on" : "off",
                screen.inches(), screen.ppi) + (size != null ? size[0] + "x" + size[1] : "no change");
    }
}
