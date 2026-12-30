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
        assertTrue(SettingsBackup.belongsToDevice("lunimbo_game_list_intro_shown"));
        assertTrue(SettingsBackup.belongsToDevice("lunimbo_controls_asked"));
        assertTrue(SettingsBackup.belongsToDevice("lunimbo_permission_told_1234-abcd"));
        assertTrue(SettingsBackup.belongsToDevice("lunimbo_stats_one_refresh_use"));
    }

    @Test
    public void settingsTravel() {
        assertFalse(SettingsBackup.belongsToDevice("list_resolution"));
        assertFalse(SettingsBackup.belongsToDevice("checkbox_session_advice"));
        assertFalse(SettingsBackup.belongsToDevice("checkbox_anonymous_stats"));
    }
}
