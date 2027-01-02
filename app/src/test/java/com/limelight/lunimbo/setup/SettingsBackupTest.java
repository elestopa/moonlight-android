package com.limelight.lunimbo.setup;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SettingsBackupTest {
    @Test
    public void whatWasMeasuredOnADeviceStaysThere() {
        assertTrue(SettingsBackup.belongsToDevice("diana_session_history_v1"));
        assertTrue(SettingsBackup.belongsToDevice("diana_anonymous_stats_queue"));
        assertTrue(SettingsBackup.belongsToDevice("diana_session_advice_snooze:pcfps:120"));
        assertTrue(SettingsBackup.belongsToDevice("lunimbo_notice_last"));
        assertTrue(SettingsBackup.belongsToDevice("lunimbo_stats_one_refresh_use"));
    }

    /** With another device's half of a comparison, "Prepare this device" would mix both. */
    @Test
    public void soDoesWhatWasPreparedAndOffered() {
        for (String key : new String[]{"lunimbo_prepare_partial", "lunimbo_prepare_waiting", "lunimbo_120_offered",
                "lunimbo_120_output_offered", "lunimbo_4k_offered", "lunimbo_codec_offered"}) {
            assertTrue(key, SettingsBackup.belongsToDevice(key));
        }
    }

    @Test
    public void settingsTravel() {
        assertFalse(SettingsBackup.belongsToDevice("list_resolution"));
        assertFalse(SettingsBackup.belongsToDevice("checkbox_session_advice"));
        assertFalse(SettingsBackup.belongsToDevice("checkbox_anonymous_stats"));
    }
}
