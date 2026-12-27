package com.limelight.binding.audio;

import static org.junit.Assert.assertEquals;

import android.media.AudioDeviceInfo;

import org.junit.Test;

public class AudioOutputCapabilitiesTest {
    /** A TCL says that its own speakers take 10 channels. */
    @Test
    public void ownSpeakersAreStereoWhateverTheyReport() {
        assertEquals(0, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, 10));
        assertEquals(0, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE, 8));
    }

    @Test
    public void soundbarsAndReceiversKeepTheirChannels() {
        assertEquals(8, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_HDMI, 8));
        assertEquals(6, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_HDMI_ARC, 6));
        assertEquals(6, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_HDMI_EARC, 6));
        assertEquals(6, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_LINE_DIGITAL, 6));
        assertEquals(2, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, 2));
    }
}
