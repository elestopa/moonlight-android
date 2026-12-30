package com.limelight.lunimbo.session;

import android.content.res.Resources;

import com.limelight.R;
import com.limelight.nvstream.jni.MoonBridge;

/**
 * Turns the technical parts of a connection error (the stage that failed and the
 * ports involved) into plain words, keeping the original names so they can still
 * be looked up.
 */
public final class ConnectionErrorText {
    private ConnectionErrorText() {}

    // Same order as the ports listed by moonlight-common-c
    private static final int[] PORT_FLAGS = {
            MoonBridge.ML_PORT_FLAG_TCP_47984,
            MoonBridge.ML_PORT_FLAG_TCP_47989,
            MoonBridge.ML_PORT_FLAG_TCP_48010,
            MoonBridge.ML_PORT_FLAG_UDP_47998,
            MoonBridge.ML_PORT_FLAG_UDP_47999,
            MoonBridge.ML_PORT_FLAG_UDP_48000,
            MoonBridge.ML_PORT_FLAG_UDP_48010,
    };
    private static final String[] PORT_NAMES = {
            "TCP 47984", "TCP 47989", "TCP 48010",
            "UDP 47998", "UDP 47999", "UDP 48000", "UDP 48010",
    };
    private static final int[] PORT_USES = {
            R.string.conn_port_use_pairing,
            R.string.conn_port_use_discovery,
            R.string.conn_port_use_session,
            R.string.conn_port_use_video,
            R.string.conn_port_use_control,
            R.string.conn_port_use_audio,
            R.string.conn_port_use_session,
    };

    /** Plain words for a stage name from moonlight-common-c, or 0 if it is unknown. */
    static int stageDescription(String stage) {
        if (stage == null) {
            return 0;
        }
        switch (stage) {
            case "platform initialization":
                return R.string.conn_stage_platform;
            case "name resolution":
                return R.string.conn_stage_name_resolution;
            case "RTSP handshake":
                return R.string.conn_stage_rtsp;
            case "audio stream initialization":
            case "audio stream establishment":
                return R.string.conn_stage_audio;
            case "video stream initialization":
            case "video stream establishment":
                return R.string.conn_stage_video;
            case "control stream initialization":
            case "control stream establishment":
                return R.string.conn_stage_control;
            case "input stream initialization":
            case "input stream establishment":
                return R.string.conn_stage_input;
            default:
                return 0;
        }
    }

    public static boolean isKnownStage(String stage) {
        return stageDescription(stage) != 0;
    }

    /** "the PC didn't answer when setting up the session (RTSP handshake)" or just the raw name. */
    public static String stage(Resources res, String stage) {
        int description = stageDescription(stage);
        if (description == 0) {
            return stage;
        }
        return res.getString(description) + " (" + stage + ")";
    }

    /** One port per line, each with what it is used for: "UDP 47998 (video)". */
    public static String ports(Resources res, int portFlags, String separator) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < PORT_FLAGS.length; i++) {
            if ((portFlags & PORT_FLAGS[i]) != 0) {
                if (text.length() > 0) {
                    text.append(separator);
                }
                text.append(PORT_NAMES[i]).append(" (").append(res.getString(PORT_USES[i])).append(')');
            }
        }
        return text.toString();
    }

    /** True when the connection test found some ports blocked by the device's network. */
    public static boolean testFoundBlockedPorts(int portTestResult) {
        return portTestResult != MoonBridge.ML_TEST_RESULT_INCONCLUSIVE && portTestResult != 0;
    }
}
