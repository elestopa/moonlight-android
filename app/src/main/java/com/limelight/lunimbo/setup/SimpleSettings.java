package com.limelight.lunimbo.setup;

import android.content.Context;
import android.content.pm.PackageManager;

import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceScreen;

import com.limelight.R;
import com.limelight.lunimbo.stats.AnonymousStats;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Settings with only the essentials, for whoever installs Lunimbo for the first time. One entry
 * at the top switches between the essentials and everything. It only hides entries: no value
 * changes, and what is hidden keeps working as it was set.
 */
public final class SimpleSettings {
    private SimpleSettings() {}

    /** The entry that switches from one view to the other. */
    public static final String PREF_SWITCH = "pref_settings_view";

    // In a file of its own: it is not a setting to compare, report or put in a profile
    private static final String FILE = "settings_view";
    private static final String KEY_SIMPLE = "simple";

    static final Set<String> ESSENTIAL = new HashSet<>(Arrays.asList(
            PREF_SWITCH, "pref_shortcuts_help",
            "pref_optimized_presets", "list_resolution", "list_fps", "seekbar_bitrate_kbps",
            "checkbox_enable_rumble", "mouse_mode_list", "checkbox_show_onscreen_controls",
            "pref_last_session", "pref_device_report", "checkbox_anonymous_stats",
            // Hidden by itself unless it was unlocked on purpose
            AnonymousStats.TESTER_PREF_STRING,
            "option_software_release", "list_languages", "pref_app_version", "pref_credits"));

    /** A new install begins with the essentials. Whoever updates keeps seeing everything. */
    static void startSimple(Context context) {
        if (!context.getSharedPreferences(FILE, Context.MODE_PRIVATE).contains(KEY_SIMPLE)) {
            setSimple(context, true);
        }
    }

    public static boolean isSimple(Context context) {
        return context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_SIMPLE, false);
    }

    static void setSimple(Context context, boolean simple) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_SIMPLE, simple).apply();
    }

    /** Call once the screen is complete. {@code reload} builds it again after switching. */
    public static void apply(Context context, PreferenceScreen screen, Runnable reload) {
        boolean simple = isSimple(context);
        Preference change = screen.findPreference(PREF_SWITCH);
        if (change == null) {
            return;
        }
        change.setTitle(simple ? R.string.settings_view_all : R.string.settings_view_simple);
        change.setSummary(simple ? R.string.settings_view_all_summary : R.string.settings_view_simple_summary);
        change.setOnPreferenceClickListener(preference -> {
            setSimple(context, !simple);
            reload.run();
            return true;
        });
        if (simple) {
            hideTheRest(screen, context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN));
        }
    }

    private static boolean isEssential(Preference pref, boolean touch) {
        return pref.getKey() != null && ESSENTIAL.contains(pref.getKey()) &&
                (touch || !"mouse_mode_list".equals(pref.getKey()));
    }

    /**
     * A category with nothing essential is hidden whole. Its entries are left alone: some come and
     * go with the frame pacing, and must not show up here when they do.
     */
    private static void hideTheRest(PreferenceScreen screen, boolean touch) {
        for (int i = 0; i < screen.getPreferenceCount(); i++) {
            Preference pref = screen.getPreference(i);
            if (!(pref instanceof PreferenceGroup)) {
                if (!isEssential(pref, touch)) {
                    pref.setVisible(false);
                }
                continue;
            }
            PreferenceGroup group = (PreferenceGroup) pref;
            boolean any = false;
            for (int j = 0; j < group.getPreferenceCount(); j++) {
                any |= isEssential(group.getPreference(j), touch);
            }
            if (!any) {
                group.setVisible(false);
                continue;
            }
            // So few are left that "Advanced" would only hide them
            group.setInitialExpandedChildrenCount(Integer.MAX_VALUE);
            for (int j = 0; j < group.getPreferenceCount(); j++) {
                if (!isEssential(group.getPreference(j), touch)) {
                    group.getPreference(j).setVisible(false);
                }
            }
        }
    }
}
