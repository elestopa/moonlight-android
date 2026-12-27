package com.limelight.binding.audio;

import android.media.AudioDeviceInfo;

import java.util.Locale;

/** The line of the report about how the sound of the last stream was played. */
final class SoundReport {
    private SoundReport() {}

    /**
     * @param type      AudioDeviceInfo.TYPE_*, or -1 if unknown
     * @param fast      1 if Android granted its low latency output, 0 if not, -1 if unknown
     * @param underruns times the output ran out of sound, or -1 if unknown
     * @param discarded packets thrown away because too much sound was waiting
     */
    static String text(int type, int channels, int fast, int bufferFrames, int sampleRate,
                       int underruns, int discarded) {
        StringBuilder sb = new StringBuilder();
        sb.append(outputName(type)).append(", ").append(channels).append(" channels");
        if (fast >= 0) {
            sb.append(", low latency output: ").append(fast == 1 ? "yes" : "no");
        }
        if (bufferFrames > 0 && sampleRate > 0) {
            sb.append(String.format(Locale.US, ", buffer: %.0f ms", bufferFrames * 1000f / sampleRate));
        }
        if (underruns >= 0) {
            sb.append(", underruns: ").append(underruns);
        }
        return sb.append(", packets discarded: ").append(discarded).toString();
    }

    private static String outputName(int type) {
        switch (type) {
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER:
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE: return "own speakers";
            case AudioDeviceInfo.TYPE_BLUETOOTH_A2DP:
            case AudioDeviceInfo.TYPE_BLUETOOTH_SCO:
            case AudioDeviceInfo.TYPE_BLE_HEADSET:
            case AudioDeviceInfo.TYPE_BLE_SPEAKER: return "Bluetooth";
            case AudioDeviceInfo.TYPE_USB_DEVICE:
            case AudioDeviceInfo.TYPE_USB_ACCESSORY:
            case AudioDeviceInfo.TYPE_USB_HEADSET: return "USB";
            case AudioDeviceInfo.TYPE_WIRED_HEADSET:
            case AudioDeviceInfo.TYPE_WIRED_HEADPHONES: return "wired headphones";
            case AudioDeviceInfo.TYPE_HDMI: return "HDMI";
            case AudioDeviceInfo.TYPE_HDMI_ARC: return "HDMI ARC";
            case AudioDeviceInfo.TYPE_HDMI_EARC: return "HDMI eARC";
            case AudioDeviceInfo.TYPE_LINE_ANALOG:
            case AudioDeviceInfo.TYPE_LINE_DIGITAL: return "line output";
            default: return type < 0 ? "output unknown" : "output type " + type;
        }
    }
}
