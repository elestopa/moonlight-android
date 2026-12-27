package com.limelight.preferences;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.ContextThemeWrapper;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceManager;
import androidx.preference.PreferenceScreen;
import androidx.test.core.app.ApplicationProvider;

import com.limelight.R;
import com.limelight.TestLogSuppressor;
import com.limelight.lunimbo.stats.AnonymousStats;
import com.limelight.profiles.ProfilesManager;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLooper;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class SettingsOrderTest {
    private static final String LFR = "pref_low_latency_frame_balance";

    private Context context;
    private SharedPreferences prefs;

    @BeforeClass
    public static void suppressLogs() {
        TestLogSuppressor.install();
    }

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        prefs = PreferenceManager.getDefaultSharedPreferences(context);
        prefs.edit().clear().commit();
        for (com.limelight.profiles.SettingsProfile profile : ProfilesManager.getInstance().getProfiles()) {
            ProfilesManager.getInstance().delete(profile.getUuid());
        }
    }

    private static PreferenceScreen inflate() {
        Activity activity = Robolectric.buildActivity(Activity.class).get();
        ContextThemeWrapper themed = new ContextThemeWrapper(activity, androidx.appcompat.R.style.Theme_AppCompat);
        return new PreferenceManager(themed).inflateFromResource(themed, R.xml.preferences, null);
    }

    private static List<String> keysOf(PreferenceScreen screen, String category) {
        PreferenceCategory group = screen.findPreference(category);
        assertNotNull(category, group);
        List<String> keys = new ArrayList<>();
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            keys.add(group.getPreference(i).getKey());
        }
        return keys;
    }

    @Test
    public void videoOnlyHasWhatPeopleChange() {
        assertEquals(Arrays.asList("pref_optimized_presets", "list_resolution", "list_fps",
                "seekbar_bitrate_kbps", "seekbar_metered_bitrate_kbps", "checkbox_metered_fit_screen",
                "frame_pacing", "video_format", "checkbox_enable_hdr"),
                keysOf(inflate(), "category_video_settings"));
    }

    @Test
    public void movedOptionsAreStillThere() {
        PreferenceScreen screen = inflate();
        assertEquals(Arrays.asList("list_video_scale_mode", "checkbox_auto_orientation",
                "checkbox_auto_invert_video_resolution", "checkbox_enable_view_top_center",
                "checkbox_enable_fullexdisplay"), keysOf(screen, "category_picture_settings"));
        assertEquals(Arrays.asList("checkbox_use_virtual_display", "checkbox_protect_running_game",
                "seekbar_resolution_scale_factor", "checkbox_enable_sops", "checkbox_host_audio",
                "edit_wol_url"), keysOf(screen, "category_host_settings"));
        assertEquals(Arrays.asList("checkbox_ultra_low_latency", "checkbox_mtk_codec2_game_mode",
                "vsync_present", "checkbox_reduce_refresh_rate", "checkbox_unlock_fps", "edit_diy_w_h",
                "edit_diy_bitrate", "custom_refresh_rate", "checkbox_enforce_display_mode",
                "checkbox_full_range", "pref_full_range_test", "checkbox_prevent_packet_loss",
                "checkbox_even_motion", "checkbox_one_frame_per_refresh", "checkbox_enable_async_decoder",
                "checkbox_prefer_big_cores"), keysOf(screen, "category_advanced_settings"));
    }

    @Test
    public void removedOptionsAreGone() {
        PreferenceScreen screen = inflate();
        assertNull(screen.findPreference("checkbox_forceTightThresholds"));
        assertNull(screen.findPreference("checkbox_snappy_input"));
        assertNull(screen.findPreference(LFR));
    }

    @Test
    public void rememberMouseModeDoesNotDependOnTheGamepadMouse() {
        assertNull(inflate().findPreference("checkbox_remember_mouse_mode").getDependency());
    }

    @Test
    public void framePacingNamesMatchTheirValues() {
        assertArrayEquals(new String[] {"latency", "balanced", "cap-fps", "smoothness", "warp", "warp2"},
                context.getResources().getStringArray(R.array.video_frame_pacing_values));
        assertArrayEquals(new String[] {context.getString(R.string.pacing_latency),
                        context.getString(R.string.pacing_balanced), context.getString(R.string.pacing_balanced_alt),
                        context.getString(R.string.pacing_smoothness), context.getString(R.string.pacing_warp),
                        context.getString(R.string.pacing_warp2)},
                context.getResources().getStringArray(R.array.video_frame_pacing_names));
    }

    @Test
    public void joyConCheckboxIsRead() {
        assertFalse(PreferenceConfiguration.readPreferences(context).enableJoyConFix);
        prefs.edit().putBoolean("checkbox_enable_joyconfix", true).commit();
        assertTrue(PreferenceConfiguration.readPreferences(context).enableJoyConFix);
    }

    @Test
    public void whoUsedLfrKeepsItsPacing() {
        prefs.edit().putBoolean(LFR, true).putString("frame_pacing", "smoothness").commit();
        assertEquals(PreferenceConfiguration.FRAME_PACING_MIN_LATENCY,
                PreferenceConfiguration.readPreferences(context).framePacing);
        assertEquals("latency", prefs.getString("frame_pacing", null));
        assertFalse(prefs.contains(LFR));

        // Only once: a later choice is kept
        prefs.edit().putString("frame_pacing", "balanced").commit();
        assertEquals(PreferenceConfiguration.FRAME_PACING_BALANCED,
                PreferenceConfiguration.readPreferences(context).framePacing);
    }

    @Test
    public void lfrTurnedOffOrWithWarpChangesNothing() {
        prefs.edit().putBoolean(LFR, false).putString("frame_pacing", "balanced").commit();
        PreferenceConfiguration.readPreferences(context);
        assertEquals("balanced", prefs.getString("frame_pacing", null));

        prefs.edit().putBoolean(LFR, true).putString("frame_pacing", "warp").commit();
        PreferenceConfiguration.readPreferences(context);
        assertEquals("warp", prefs.getString("frame_pacing", null));
    }

    @Test
    public void lfrInAProfileIsMigratedToo() {
        Map<String, Object> options = new HashMap<>();
        options.put(LFR, true);
        options.put("frame_pacing", "balanced");
        PreferenceConfiguration.migrateLfr(options);
        assertEquals("latency", options.get("frame_pacing"));
        assertFalse(options.containsKey(LFR));

        PreferenceConfiguration.migrateLfr((Map<String, Object>) null);
    }

    @Test
    public void oneFramePerRefreshIsOffByDefaultAndWorksForEverybody() {
        assertFalse(PreferenceConfiguration.readPreferences(context).oneFramePerRefresh);
        prefs.edit().putBoolean("checkbox_one_frame_per_refresh", true).commit();
        assertTrue(PreferenceConfiguration.readPreferences(context).oneFramePerRefresh);
    }

    @Test
    public void oneFramePerRefreshDoesNotComeBackByItselfWhereItWasHidden() {
        prefs.edit().putBoolean("checkbox_one_frame_per_refresh", true).commit();
        assertFalse(PreferenceConfiguration.readPreferences(context).oneFramePerRefresh);

        // Only once: a later choice is kept
        prefs.edit().putBoolean("checkbox_one_frame_per_refresh", true).commit();
        assertTrue(PreferenceConfiguration.readPreferences(context).oneFramePerRefresh);
    }

    @Test
    public void oneFramePerRefreshIsRecommendedOnlyWhereItCanActAndResemblesWhatWasMeasured() {
        assertTrue(PreferenceConfiguration.recommendOneFramePerRefresh(34, false, true, "latency", 120));
        assertFalse(PreferenceConfiguration.recommendOneFramePerRefresh(32, false, true, "latency", 120));
        assertFalse(PreferenceConfiguration.recommendOneFramePerRefresh(34, true, true, "latency", 120));
        assertFalse(PreferenceConfiguration.recommendOneFramePerRefresh(34, false, false, "latency", 120));
        assertFalse(PreferenceConfiguration.recommendOneFramePerRefresh(34, false, true, "balanced", 120));
        assertFalse(PreferenceConfiguration.recommendOneFramePerRefresh(34, false, true, "latency", 60));
    }

    @Test
    public void recommendedOneFramePerRefreshIsNotForgotten() {
        SharedPreferences.Editor ed = prefs.edit();
        PreferenceConfiguration.putOneFramePerRefresh(ed, true);
        ed.commit();
        assertTrue(PreferenceConfiguration.readPreferences(context).oneFramePerRefresh);
    }

    @Test
    public void oneFramePerRefreshStaysOnForTestersWhoWereUsingIt() {
        AnonymousStats.unlockTesterOption(context);
        prefs.edit().putBoolean("checkbox_one_frame_per_refresh", true).commit();
        assertTrue(PreferenceConfiguration.readPreferences(context).oneFramePerRefresh);
        assertTrue(PreferenceConfiguration.readPreferences(context).oneFramePerRefresh);
    }

    @Test
    public void optionsThatCannotActAreHidden() {
        prefs.edit().putString("frame_pacing", "balanced").putBoolean("frame_pacing_effective_v1", true).commit();
        StreamSettings activity = Robolectric.buildActivity(StreamSettings.class).setup().get();
        ShadowLooper.idleMainLooper();
        activity.getSupportFragmentManager().executePendingTransactions();
        PreferenceFragmentCompat fragment = (PreferenceFragmentCompat)
                activity.getSupportFragmentManager().findFragmentById(R.id.stream_settings);
        assertNotNull(fragment);

        Preference sync = fragment.findPreference("vsync_present");
        ListPreference pacing = fragment.findPreference("frame_pacing");
        Preference onePerRefresh = fragment.findPreference("checkbox_one_frame_per_refresh");
        assertTrue(sync.isVisible());
        assertFalse(onePerRefresh.isVisible());
        pacing.getOnPreferenceChangeListener().onPreferenceChange(pacing, "latency");
        assertFalse(sync.isVisible());
        assertTrue(onePerRefresh.isVisible());
        pacing.getOnPreferenceChangeListener().onPreferenceChange(pacing, "balanced");
        assertTrue(sync.isVisible());
        assertFalse(onePerRefresh.isVisible());

        // The simulated screen is 60 Hz
        assertFalse(fragment.findPreference("checkbox_reduce_refresh_rate").isVisible());
        assertTrue(fragment.findPreference("checkbox_even_motion").isVisible());
    }
}
