package com.limelight.lunimbo.setup;

import android.app.ActivityManager;
import android.app.UiModeManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.os.Build;

import com.limelight.LimeLog;

import java.util.Locale;

/**
 * Classifies the device we run on so TV boxes, TVs and Fire TV sticks can get
 * their own defaults and decoder/display handling.
 *
 * Fire TV model codes come from Amazon's "Identify Fire TV devices" page:
 * https://developer.amazon.com/docs/device-specs/identify-fire-tv-devices.html
 */
public final class DeviceClass {
    private DeviceClass() {}

    public enum FireTvTier {
        NONE,
        // 1-1.5 GB RAM, MT8695/MT8695D, PowerVR GE8300: Stick 4K (2018), Stick Lite, Stick 3rd gen, Stick HD
        LOW,
        // MT8696/MT8696D, 2 GB RAM: Stick 4K Max (2021), Stick 4K (2023), Stick 4K Plus (2025)
        MID,
        // MT8696T or Amlogic Cubes: Stick 4K Max (2023), Fire TV Cube 2nd/3rd gen
        HIGH,
        // An Amazon TV device we don't know (Fire TV Edition TVs, future sticks)
        UNKNOWN
    }

    private static Boolean cachedIsTv;
    private static Boolean cachedIsFireTv;
    private static Boolean cachedIsLowEnd;

    public static boolean isTv(Context context) {
        if (cachedIsTv != null) {
            return cachedIsTv;
        }
        boolean tv = false;
        try {
            PackageManager pm = context.getPackageManager();
            tv = pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION) ||
                    pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
                    pm.hasSystemFeature("amazon.hardware.fire_tv");
            if (!tv) {
                UiModeManager ui = (UiModeManager) context.getSystemService(Context.UI_MODE_SERVICE);
                tv = ui != null && ui.getCurrentModeType() == Configuration.UI_MODE_TYPE_TELEVISION;
            }
        } catch (Throwable ignored) {}
        cachedIsTv = tv;
        return tv;
    }

    public static boolean isFireTv(Context context) {
        if (cachedIsFireTv != null) {
            return cachedIsFireTv;
        }
        boolean fire = false;
        try {
            fire = context.getPackageManager().hasSystemFeature("amazon.hardware.fire_tv") ||
                    (Build.MANUFACTURER.equalsIgnoreCase("Amazon") && Build.MODEL.startsWith("AFT"));
        } catch (Throwable ignored) {}
        cachedIsFireTv = fire;
        return fire;
    }

    public static FireTvTier getFireTvTier(Context context) {
        if (!isFireTv(context)) {
            return FireTvTier.NONE;
        }
        String model = Build.MODEL == null ? "" : Build.MODEL.toUpperCase(Locale.US);
        switch (model) {
            case "AFTMM":   // Fire TV Stick 4K (2018)
            case "AFTSS":   // Fire TV Stick Lite (2020) / Stick HD (2024)
            case "AFTSSS":  // Fire TV Stick 3rd gen (2020)
            case "AFTT":    // Fire TV Stick 2nd gen
            case "AFTM":    // Fire TV Stick 1st gen
                return FireTvTier.LOW;
            case "AFTKA":       // Fire TV Stick 4K Max (2021)
            case "AFTKM":       // Fire TV Stick 4K (2023)
            case "AFTMA08C15":  // Fire TV Stick 4K Plus (2025)
                return FireTvTier.MID;
            case "AFTKRT":  // Fire TV Stick 4K Max (2023)
            case "AFTR":    // Fire TV Cube 2nd gen
            case "AFTGAZL": // Fire TV Cube 3rd gen
            case "AFTA":    // Fire TV Cube 1st gen
                return FireTvTier.HIGH;
            default:
                return FireTvTier.UNKNOWN;
        }
    }

    /**
     * Low-end streaming hardware: 2 GB of RAM or less, or the OS says it's a low RAM device.
     * Most TV sticks, Google TV boxes and TVs from Xiaomi, TCL, Hisense etc. fall here.
     */
    public static boolean isLowEnd(Context context) {
        if (cachedIsLowEnd != null) {
            return cachedIsLowEnd;
        }
        boolean low = false;
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                // totalMem reports a bit less than the physical size, so 2.5 GB catches "2 GB" devices
                low = am.isLowRamDevice() || (mi.totalMem > 0 && mi.totalMem <= 2560L * 1024 * 1024);
            }
        } catch (Throwable ignored) {}
        FireTvTier tier = getFireTvTier(context);
        if (tier == FireTvTier.LOW) {
            low = true;
        }
        cachedIsLowEnd = low;
        return low;
    }

    /**
     * True on MediaTek SoCs (Dimensity phones, Fire TV Stick 4K / 4K Max, MediaTek TVs).
     */
    public static boolean isMediaTek() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    Build.SOC_MANUFACTURER != null &&
                    Build.SOC_MANUFACTURER.toLowerCase(Locale.US).contains("mediatek")) {
                return true;
            }
        } catch (Throwable ignored) {}
        String hw = Build.HARDWARE != null ? Build.HARDWARE.toLowerCase(Locale.US) : "";
        String board = Build.BOARD != null ? Build.BOARD.toLowerCase(Locale.US) : "";
        return hw.startsWith("mt") || board.startsWith("mt") || hw.contains("mediatek");
    }

    /**
     * MediaTek Dimensity phone or tablet (MT68xx / MT69xx, e.g. Dimensity 8300 = MT6897).
     * Helio chips (MT67xx) and TV chips (MT86xx, MT96xx) don't count.
     */
    public static boolean isDimensity(Context context) {
        if (isTv(context) || !isMediaTek()) {
            return false;
        }
        String soc = "";
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && Build.SOC_MODEL != null) {
                soc = Build.SOC_MODEL.toUpperCase(Locale.US);
            }
        } catch (Throwable ignored) {}
        if (soc.isEmpty() || soc.equals("UNKNOWN")) {
            soc = (Build.HARDWARE != null ? Build.HARDWARE : "").toUpperCase(Locale.US);
        }
        return soc.startsWith("MT68") || soc.startsWith("MT69");
    }

    /**
     * A hardware (not software) decoder for this MIME type exists, e.g. "video/av01".
     */
    public static boolean hasHardwareDecoder(String mime) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
            return false;
        }
        try {
            for (MediaCodecInfo info : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                if (info.isEncoder()) {
                    continue;
                }
                // isHardwareAccelerated() only exists from Android 10. Before that (Fire TV on
                // Android 9, older TVs) go by the name: OMX.MTK.*, OMX.realtek.* are hardware.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                        (!info.isHardwareAccelerated() || info.isSoftwareOnly())) {
                    continue;
                }
                if (isSoftwareDecoderName(info.getName())) {
                    continue;
                }
                for (String type : info.getSupportedTypes()) {
                    if (type.equalsIgnoreCase(mime)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static boolean isSoftwareDecoderName(String decoderName) {
        String name = decoderName.toLowerCase(Locale.US);
        return name.contains("sw") || name.contains("ffmpeg") || name.contains("software") ||
                name.startsWith("c2.android") || name.startsWith("omx.google");
    }

    /**
     * Whether some hardware decoder for this MIME type says it handles this size and frame rate.
     * Returns true when the decoder doesn't report it, so it only rules out what it clearly can't do.
     */
    public static boolean hardwareDecoderHandles(String mime, int width, int height, double fps) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return true;
        }
        boolean found = false;
        try {
            for (MediaCodecInfo info : new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos()) {
                if (info.isEncoder() || !info.isHardwareAccelerated() || info.isSoftwareOnly()) {
                    continue;
                }
                for (String type : info.getSupportedTypes()) {
                    if (!type.equalsIgnoreCase(mime)) {
                        continue;
                    }
                    found = true;
                    MediaCodecInfo.VideoCapabilities caps = info.getCapabilitiesForType(type).getVideoCapabilities();
                    if (caps == null || caps.areSizeAndRateSupported(width, height, fps) ||
                            caps.areSizeAndRateSupported(height, width, fps)) {
                        return true;
                    }
                }
            }
        } catch (Throwable ignored) {
            return true;
        }
        return !found;
    }

    public static String getSocDescription() {
        StringBuilder sb = new StringBuilder();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            sb.append(Build.SOC_MANUFACTURER).append(' ').append(Build.SOC_MODEL).append(" / ");
        }
        sb.append(Build.HARDWARE).append(" / ").append(Build.BOARD);
        return sb.toString();
    }

    public static void log(Context context) {
        try {
            LimeLog.info("DeviceClass: model=" + Build.MANUFACTURER + " " + Build.MODEL +
                    " api=" + Build.VERSION.SDK_INT +
                    " soc=" + getSocDescription() +
                    " tv=" + isTv(context) +
                    " fireTv=" + isFireTv(context) +
                    " fireTvTier=" + getFireTvTier(context) +
                    " dimensity=" + isDimensity(context) +
                    " lowEnd=" + isLowEnd(context));
        } catch (Throwable ignored) {}
    }
}
