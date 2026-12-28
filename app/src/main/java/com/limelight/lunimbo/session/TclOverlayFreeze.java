package com.limelight.lunimbo.session;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TCL TVs with a MediaTek chip and Android 14 freeze the picture when something is drawn over a
 * video that was alone on screen: the volume bar, a menu, the exit. Keeping one invisible pixel
 * above the video avoids it, at the cost of about one frame of delay, so it is only for the
 * firmware that has the fault.
 *
 * Fixed by TCL in V655 (T653T01: C6K, C7K, C8K, X11K...) and in V339 (T653T02, North America:
 * QM6K, QM7K, QM8K...). Fault and workaround: moonlight-android issue 1602 and PR 1638
 * (werwolfby, Alexander Puzynia). Versions: Moonlight TCL, by Pavel Bragin.
 */
public final class TclOverlayFreeze {
    private TclOverlayFreeze() {}

    private static final int ANDROID_14 = 34;
    private static final Pattern VERSION = Pattern.compile("LF1V(\\d{1,6})");

    /** @param firmware {@link TclGameMode#firmware()}. A version that can't be read counts as old. */
    public static boolean affects(String firmware, int sdk) {
        if (firmware == null || sdk < ANDROID_14) {
            return false;
        }
        int fixedIn;
        if (firmware.contains("T653T02") || firmware.contains("0012T02")) {
            fixedIn = 339;
        } else if (firmware.contains("T653T01") || firmware.contains("0012T01")) {
            fixedIn = 655;
        } else {
            return false;
        }
        Matcher m = VERSION.matcher(firmware);
        return !m.find() || Integer.parseInt(m.group(1)) < fixedIn;
    }
}
