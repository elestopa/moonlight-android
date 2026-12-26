package com.limelight.lunimbo.session;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TCL's G15 platform (Realtek RTD2881: C6K in Brazil and Asia-Pacific, P8K, P8L, A400M) shows any
 * video above 1080p corrupted while an app asks for the TV's game mode. TCL fixed it in firmware
 * V8-0016T01-LF1V048.000462.
 *
 * Only a TV that names that platform and an older version loses game mode, because it lowers the
 * delay everywhere else. Other Realtek TCLs with the same board play 1440p well with it.
 *
 * Found by the Moonlight TCL project (Pavel Bragin, github.com/pabragin/moonlight-tcl, issue 2).
 * No Android calls except {@link #firmware()}, so it can be unit tested.
 */
public final class TclGameMode {
    private TclGameMode() {}

    private static final int FIXED_VERSION = 48, FIXED_BUILD = 462;
    private static final Pattern VERSION = Pattern.compile("0016T01-LF1V(\\d{1,6})\\.(\\d{1,9})");

    /** True if game mode would corrupt a video of this size on this firmware. */
    public static boolean corrupts(String firmware, int width, int height) {
        if (firmware == null || Math.min(width, height) <= 1080) {
            return false;
        }
        Matcher m = VERSION.matcher(firmware);
        if (!m.find()) {
            return false;
        }
        int version = Integer.parseInt(m.group(1));
        return version < FIXED_VERSION ||
                (version == FIXED_VERSION && Integer.parseInt(m.group(2)) < FIXED_BUILD);
    }

    /** TCL's own firmware version, such as "V8-T653T01-LF1V667". Empty on any other device. */
    public static String firmware() {
        try {
            Object value = Class.forName("android.os.SystemProperties")
                    .getMethod("get", String.class).invoke(null, "persist.software.version_id");
            return value == null ? "" : value.toString().trim();
        } catch (Throwable t) {
            return "";
        }
    }
}
