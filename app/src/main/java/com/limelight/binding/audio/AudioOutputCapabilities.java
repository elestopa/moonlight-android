package com.limelight.binding.audio;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.Build;

import com.limelight.LimeLog;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.nvstream.jni.MoonBridge;

import java.util.ArrayList;
import java.util.List;

/**
 * Picks stereo or 5.1 for the "Automatic" surround setting by looking at what the
 * current audio output reports it can take (HDMI EDID on a TV box, ARC/eARC on a TV
 * with a soundbar). Anything we can't read or that says fewer than 6 channels stays
 * stereo, which is what every output can play.
 *
 * The device's own speakers are always stereo, whatever they report: a TCL (Realtek, Android 14)
 * says 10 channels. Android only lets a 5.1 track into its fast output if that output is not
 * stereo, so there it went through the deep buffer: about 99 ms of sound queued, against 60 in
 * the stereo output. A TV with a soundbar that Android still sees as its own speakers gets stereo
 * too; 5.1 can be forced in Settings.
 *
 * Phones and tablets only get 5.1 through HDMI: over USB or Bluetooth it's nearly always headphones,
 * whatever the adapter says. TVs and boxes keep the other outputs, where a soundbar may be.
 */
public final class AudioOutputCapabilities {
    private AudioOutputCapabilities() {}

    public static MoonBridge.AudioConfiguration detect(Context context) {
        try {
            int channels = maxOutputChannels(context);
            if (channels >= 6) {
                LimeLog.info("Audio auto: output reports " + channels + " channels, using 5.1");
                return MoonBridge.AUDIO_CONFIGURATION_51_SURROUND;
            }
            LimeLog.info("Audio auto: output reports " + channels + " channels, using stereo");
        } catch (Exception e) {
            LimeLog.warning("Audio auto: detection failed, using stereo: " + e);
        }
        return MoonBridge.AUDIO_CONFIGURATION_STEREO;
    }

    /** Highest channel count the output that media will play on can take, or 0 if unknown. */
    static int maxOutputChannels(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return 0;
        }
        AudioManager am = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        if (am == null) {
            return 0;
        }

        List<AudioDeviceInfo> candidates = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // Android 13+: ask where game audio is actually routed right now
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build();
            candidates.addAll(am.getAudioDevicesForAttributes(attrs));
        }
        if (candidates.isEmpty()) {
            // Older Android: only trust HDMI-type outputs. On a phone this list is
            // empty, so it stays stereo; on a TV box it's the HDMI port the TV is on.
            for (AudioDeviceInfo dev : am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) {
                if (isHdmi(dev.getType())) {
                    candidates.add(dev);
                }
            }
        }

        boolean tv = DeviceClass.isTv(context);
        int best = 0;
        for (AudioDeviceInfo dev : candidates) {
            int ch = usableChannels(dev.getType(), maxChannels(dev), tv);
            LimeLog.info("Audio auto: output type " + dev.getType() + " '" + dev.getProductName()
                    + "' max channels " + maxChannels(dev) + ", using up to " + ch);
            best = Math.max(best, ch);
        }
        return best;
    }

    /** What to count on from an output: 0, that is stereo, where more channels bring nothing. */
    static int usableChannels(int type, int reported, boolean tv) {
        switch (type) {
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER:
            case AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE:
            case AudioDeviceInfo.TYPE_BUILTIN_EARPIECE:
                return 0;
            default:
                return tv || isHdmi(type) ? reported : 0;
        }
    }

    private static boolean isHdmi(int type) {
        return type == AudioDeviceInfo.TYPE_HDMI || type == AudioDeviceInfo.TYPE_HDMI_ARC ||
                type == AudioDeviceInfo.TYPE_HDMI_EARC; // Only seen on Android 12+
    }

    private static int maxChannels(AudioDeviceInfo dev) {
        int best = 0;
        // An empty list means "not reported", which we treat as unknown (stereo)
        for (int c : dev.getChannelCounts()) {
            best = Math.max(best, c);
        }
        for (int mask : dev.getChannelMasks()) {
            best = Math.max(best, Integer.bitCount(mask));
        }
        return best;
    }
}
