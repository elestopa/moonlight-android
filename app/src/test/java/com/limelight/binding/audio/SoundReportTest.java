package com.limelight.binding.audio;

import static org.junit.Assert.assertEquals;

import android.media.AudioDeviceInfo;

import org.junit.Test;

public class SoundReportTest {
    @Test
    public void saysHowTheSoundPlayed() {
        assertEquals("own speakers, 2 channels, low latency output: yes, buffer: 10 ms, underruns: 3, packets discarded: 1",
                SoundReport.text(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, 2, 1, 480, 48000, 3, 1));
        assertEquals("Bluetooth, 2 channels, low latency output: no, buffer: 40 ms, underruns: 0, packets discarded: 0",
                SoundReport.text(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, 2, 0, 1920, 48000, 0, 0));
    }

    @Test
    public void leavesOutWhatOldAndroidsDontTell() {
        assertEquals("output unknown, 6 channels, packets discarded: 0",
                SoundReport.text(-1, 6, -1, -1, 48000, -1, 0));
    }
}
