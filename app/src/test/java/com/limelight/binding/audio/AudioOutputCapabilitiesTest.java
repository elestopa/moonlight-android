package com.limelight.binding.audio;

import static org.junit.Assert.assertEquals;

import android.media.AudioDeviceInfo;

import org.junit.Test;

public class AudioOutputCapabilitiesTest {
    /** A TCL says that its own speakers take 10 channels. */
    @Test
    public void ownSpeakersAreStereoWhateverTheyReport() {
        assertEquals(0, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, 10, true));
        assertEquals(0, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE, 8, true));
    }

    @Test
    public void soundbarsAndReceiversKeepTheirChannels() {
        assertEquals(8, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_HDMI, 8, true));
        assertEquals(6, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_HDMI_ARC, 6, true));
        assertEquals(6, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_HDMI_EARC, 6, true));
        assertEquals(6, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_LINE_DIGITAL, 6, true));
        assertEquals(2, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, 2, true));
        assertEquals(6, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_USB_DEVICE, 6, true));
    }

    @Test
    public void phonesOnlyGoBeyondStereoThroughHdmi() {
        assertEquals(6, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_HDMI, 6, false));
        assertEquals(0, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_USB_HEADSET, 8, false));
        assertEquals(0, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_USB_DEVICE, 8, false));
        assertEquals(0, AudioOutputCapabilities.usableChannels(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, 6, false));
    }
}
