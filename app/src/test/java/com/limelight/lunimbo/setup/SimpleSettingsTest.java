package com.limelight.lunimbo.setup;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.test.core.app.ApplicationProvider;

import com.limelight.R;
import com.limelight.TestLogSuppressor;
import com.limelight.preferences.StreamSettings;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadow.api.Shadow;
import org.robolectric.shadows.ShadowLooper;
import org.robolectric.shadows.ShadowPackageManager;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

@Config(sdk = {33}, shadows = {com.limelight.shadows.ShadowMoonBridge.class, com.limelight.shadows.ShadowGameManager.class})
@RunWith(RobolectricTestRunner.class)
public class SimpleSettingsTest {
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
        context.getSharedPreferences("settings_view", Context.MODE_PRIVATE).edit().clear().commit();
        touchscreen(true);
    }

    private void touchscreen(boolean present) {
        // Shadows.shadowOf() doesn't compile with this SDK: it needs FingerprintManager
        ShadowPackageManager packages = Shadow.extract(context.getPackageManager());
        packages.setSystemFeature(PackageManager.FEATURE_TOUCHSCREEN, present);
    }

    private static StreamSettings open() {
        return Robolectric.buildActivity(StreamSettings.class).setup().get();
    }

    private static PreferenceFragmentCompat fragmentOf(StreamSettings activity) {
        ShadowLooper.idleMainLooper();
        activity.getSupportFragmentManager().executePendingTransactions();
        PreferenceFragmentCompat fragment = (PreferenceFragmentCompat)
                activity.getSupportFragmentManager().findFragmentById(R.id.stream_settings);
        assertNotNull(fragment);
        return fragment;
    }

    /** Keys of the entries a person can see: visible, inside a visible category. */
    private static Set<String> seen(PreferenceGroup group) {
        Set<String> keys = new HashSet<>();
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            Preference pref = group.getPreference(i);
            if (!pref.isVisible()) {
                continue;
            }
            if (pref instanceof PreferenceGroup) {
                Set<String> inside = seen((PreferenceGroup) pref);
                assertFalse("empty: " + pref.getTitle(), inside.isEmpty());
                keys.addAll(inside);
            } else {
                keys.add(pref.getKey());
            }
        }
        return keys;
    }

    private static Set<String> essentials() {
        Set<String> keys = new HashSet<>(SimpleSettings.ESSENTIAL);
        keys.remove("checkbox_stats_tester");
        return keys;
    }

    @Test
    public void everyEssentialExistsAndNothingElseIsSeen() {
        SimpleSettings.startSimple(context);
        PreferenceFragmentCompat fragment = fragmentOf(open());
        PreferenceGroup others = fragment.findPreference("category_settings_misc");
        assertEquals(Integer.MAX_VALUE, others.getInitialExpandedChildrenCount());
        Set<String> seen = seen(fragment.getPreferenceScreen());
        // The statistics entry is only there in builds with a server to send them to
        Set<String> expected = essentials();
        if (!com.limelight.lunimbo.stats.AnonymousStats.isAvailable()) {
            expected.remove("checkbox_anonymous_stats");
        }
        assertEquals(expected, seen);
    }

    @Test
    public void aTvDoesNotSeeTouchOptions() {
        touchscreen(false);
        SimpleSettings.startSimple(context);
        Set<String> seen = seen(fragmentOf(open()).getPreferenceScreen());
        assertFalse(seen.contains("mouse_mode_list"));
        assertFalse(seen.contains("checkbox_show_onscreen_controls"));
        assertTrue(seen.contains("list_resolution"));
        assertTrue(seen.contains(SimpleSettings.PREF_SWITCH));
    }

    @Test
    public void whoeverUpdatesSeesEverything() {
        assertFalse(SimpleSettings.isSimple(context));
        Set<String> seen = seen(fragmentOf(open()).getPreferenceScreen());
        assertTrue(seen.contains("video_format"));
        assertTrue(seen.contains("frame_pacing"));
        assertTrue(seen.contains("checkbox_ultra_low_latency"));
        assertTrue(seen.contains(SimpleSettings.PREF_SWITCH));
    }

    @Test
    public void goesAndComesBackWithoutChangingAnyValue() {
        SimpleSettings.startSimple(context);
        StreamSettings activity = open();
        PreferenceFragmentCompat fragment = fragmentOf(activity);
        Map<String, Object> before = new HashMap<>(prefs.getAll());

        fragment.findPreference(SimpleSettings.PREF_SWITCH).performClick();
        fragment = fragmentOf(activity);
        assertTrue(seen(fragment.getPreferenceScreen()).contains("video_format"));
        // The choice stays, also if the first start is seen again
        SimpleSettings.startSimple(context);
        assertFalse(SimpleSettings.isSimple(context));

        fragment.findPreference(SimpleSettings.PREF_SWITCH).performClick();
        fragment = fragmentOf(activity);
        assertFalse(seen(fragment.getPreferenceScreen()).contains("video_format"));
        assertEquals(before, new HashMap<>(prefs.getAll()));
    }

    @Test
    public void framePacingDoesNotBringHiddenOptionsBack() {
        SimpleSettings.startSimple(context);
        PreferenceFragmentCompat fragment = fragmentOf(open());
        Set<String> before = seen(fragment.getPreferenceScreen());
        ListPreference pacing = fragment.findPreference("frame_pacing");
        pacing.getOnPreferenceChangeListener().onPreferenceChange(pacing, "latency");
        pacing.getOnPreferenceChangeListener().onPreferenceChange(pacing, "balanced");
        assertEquals(before, seen(fragment.getPreferenceScreen()));
    }
}
