package com.limelight.lunimbo.update;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;

import org.junit.Test;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** The updater must install the renamed app (Lunimbo) from the old package, and nothing else. */
public class PackageMigrationTest {
    private static final String LUNIMBO = "com.limelight.lunimbo";

    private static Context app(String pkg) {
        Context context = mock(Context.class);
        when(context.getPackageName()).thenReturn(pkg);
        return context;
    }

    @Test
    public void readsPackageFromReleaseNotes() {
        assertEquals(LUNIMBO, PackageMigration.packageFromNotes(
                "## Novedades\n- x\n\n<!-- diana-package: com.limelight.lunimbo -->\n"));
        assertNull(PackageMigration.packageFromNotes("## Novedades\n- x"));
        assertNull(PackageMigration.packageFromNotes(null));
    }

    @Test
    public void oldAppInstallsOnlyTheNewPackage() {
        Context old = app("com.limelight.noirdebug");
        assertEquals(LUNIMBO, PackageMigration.installTarget(old, LUNIMBO));
        assertEquals("com.limelight.noirdebug", PackageMigration.installTarget(old, null));
        assertEquals("com.limelight.noirdebug", PackageMigration.installTarget(old, "com.example.other"));
    }

    @Test
    public void newAppUpdatesItself() {
        assertEquals(LUNIMBO, PackageMigration.installTarget(app(LUNIMBO), LUNIMBO));
        assertEquals(LUNIMBO, PackageMigration.installTarget(app(LUNIMBO), null));
    }

    /** Lunimbo 120 lives next to the normal app: own updates, and settings files that go both ways. */
    @Test
    public void lunimbo120StaysApart() {
        String pkg = "com.example.android.apis";
        assertEquals(pkg, PackageMigration.installTarget(app(pkg), LUNIMBO));
        assertEquals(LUNIMBO, PackageMigration.importSource(app(pkg)));
        assertEquals("com.limelight.noirdebug", PackageMigration.importSource(app(LUNIMBO)));
        assertEquals(pkg + "_preferences",
                PackageMigration.ownPrefsName(app(pkg), "com.limelight.lunimbo_preferences"));
        assertEquals("com.limelight.lunimbo_preferences",
                PackageMigration.ownPrefsName(app(LUNIMBO), pkg + "_preferences"));
        assertEquals(300, UpdateChecker.build120Of("x\n<!-- lunimbo-120-build: 300 -->\n"));
        assertEquals(-1, UpdateChecker.build120Of("<!-- diana-package: com.limelight.lunimbo -->"));
    }

    @Test
    public void lunimbo120NeverShowsTheDianaNotice() {
        Activity activity = mock(Activity.class);
        when(activity.getPackageName()).thenReturn("com.example.android.apis");
        PackageMigration.showNoticeIfNeeded(activity);
        verify(activity, never()).getSharedPreferences(anyString(), anyInt());
    }

    @Test
    public void knowsWhetherTheAppHasItsOwnSettings() throws Exception {
        File dataDir = Files.createTempDirectory("lunimbo").toFile();
        File prefs = new File(dataDir, "shared_prefs");
        assertTrue(prefs.mkdir());
        // Settings just copied from the normal app don't count as own ones
        assertTrue(new File(prefs, "com.limelight.lunimbo_preferences.xml").createNewFile());
        assertFalse(PackageMigration.hasSettings(dataDir, "com.example.android.apis"));
        assertTrue(new File(prefs, "com.example.android.apis_preferences.xml").createNewFile());
        assertTrue(PackageMigration.hasSettings(dataDir, "com.example.android.apis"));
    }

    // Settings of a TCL TV in Diana: bitrate raised by hand, test box unlocked and ticked
    private static Map<String, Object> dianaSettings() {
        Map<String, Object> old = new HashMap<>();
        old.put("list_resolution", "2560x1440");
        old.put("seekbar_bitrate_kbps", 51000);
        old.put("frame_pacing", "latency");
        old.put("checkbox_stats_tester", true);
        old.put("stats_tester_unlocked", true);
        return old;
    }

    private static Map<String, Set<String>> automatic() {
        Map<String, Set<String>> auto = new HashMap<>();
        auto.put("list_resolution", new HashSet<>(Arrays.asList("1280x720", "2560x1440")));
        auto.put("seekbar_bitrate_kbps", Collections.singleton("30000"));
        auto.put("frame_pacing", Collections.singleton("balanced"));
        auto.put("checkbox_stats_tester", Collections.singleton("false"));
        return auto;
    }

    @Test
    public void mainSettingsFileFollowsThePackage() {
        assertEquals("com.limelight.lunimbo_preferences",
                PackageMigration.ownPrefsName(app(LUNIMBO), "com.limelight.noirdebug_preferences"));
        assertEquals("com.limelight.lunimbo_preferences",
                PackageMigration.ownPrefsName(app(LUNIMBO), "com.limelight.lunimbo_preferences"));
        assertEquals("diana_game_profiles",
                PackageMigration.ownPrefsName(app(LUNIMBO), "diana_game_profiles"));
    }

    @Test
    public void firstStartBringsEverySetting() {
        assertEquals(dianaSettings(), PackageMigration.settingsToRestore(dianaSettings(),
                new HashMap<>(), new HashMap<>()));
    }

    @Test
    public void afterBuild219AutomaticValuesGiveWayToTheOldOnes() {
        Map<String, Object> now = new HashMap<>();
        now.put("list_resolution", "2560x1440");
        now.put("frame_pacing", "balanced");
        now.put("checkbox_stats_tester", false);
        now.put("seekbar_bitrate_kbps", 30000);
        Map<String, Object> restore = PackageMigration.settingsToRestore(dianaSettings(), now, automatic());
        assertEquals(51000, restore.get("seekbar_bitrate_kbps"));
        assertEquals("latency", restore.get("frame_pacing"));
        assertEquals(true, restore.get("checkbox_stats_tester"));
        assertEquals(true, restore.get("stats_tester_unlocked"));
        assertFalse(restore.containsKey("list_resolution"));
    }

    @Test
    public void afterBuild219ValuesChangedByHandStay() {
        Map<String, Object> now = new HashMap<>();
        now.put("list_resolution", "1920x1080");
        now.put("seekbar_bitrate_kbps", 40000);
        Map<String, Object> restore = PackageMigration.settingsToRestore(dianaSettings(), now, automatic());
        assertFalse(restore.containsKey("list_resolution"));
        assertFalse(restore.containsKey("seekbar_bitrate_kbps"));
        assertTrue(restore.containsKey("frame_pacing"));
    }

    @Test
    public void savingKeepsTheTypeOfEachSetting() {
        Map<String, Object> old = new HashMap<>();
        old.put("b", true);
        old.put("i", 51000);
        old.put("l", 5L);
        old.put("f", 1.5f);
        old.put("s", "x");
        old.put("set", Collections.singleton("y"));
        SharedPreferences from = mock(SharedPreferences.class);
        doReturn(old).when(from).getAll();
        SharedPreferences to = mock(SharedPreferences.class);
        SharedPreferences.Editor ed = mock(SharedPreferences.Editor.class);
        when(to.edit()).thenReturn(ed);
        when(ed.commit()).thenReturn(true);

        assertTrue(PackageMigration.moveSettings(from, to, new HashMap<>()));
        verify(ed).putBoolean("b", true);
        verify(ed).putInt("i", 51000);
        verify(ed).putLong("l", 5L);
        verify(ed).putFloat("f", 1.5f);
        verify(ed).putString("s", "x");
        verify(ed).putStringSet("set", Collections.singleton("y"));
        verify(ed).commit();
    }
}
