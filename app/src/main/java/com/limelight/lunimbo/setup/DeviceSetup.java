package com.limelight.lunimbo.setup;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import androidx.preference.PreferenceManager;
import android.util.TypedValue;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.limelight.lunimbo.stats.AnonymousStats;
import com.limelight.lunimbo.stats.SessionStats;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.stats.DeviceReport;
import com.limelight.preferences.CodecTestActivity;
import com.limelight.preferences.PreferenceConfiguration;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * One screen that says what Diana detected on this device and which settings it uses for it.
 *
 * It is shown once after updating from a version without it, and from the "More help" button of
 * {@link FirstSteps}, the guide that new installs get instead.
 * The settings themselves are written before that by
 * {@link PreferenceConfiguration#applyDeviceSpecificDefaults}, so the user never has to answer
 * anything: "OK" closes it, "Measure" opens {@link CodecTestActivity}. When the current settings differ from the
 * recommended ones (an older install the user tuned), it offers to switch to the recommended ones
 * instead of changing anything on its own.
 *
 * It's a plain AlertDialog: its buttons take D-pad and gamepad focus, and the first button gets
 * focus as soon as it opens so a TV remote can confirm right away.
 */
public final class DeviceSetup {
    private DeviceSetup() {}

    private static final String SUMMARY_SHOWN_PREF_STRING = "device_setup_summary_shown_v1";

    /** One setting Diana recommends for this device. */
    private static final class Item {
        final String label;
        final String recommended;
        final String current;
        final boolean matches;
        final Apply apply;

        Item(String label, String recommended, String current, boolean matches, Apply apply) {
            this.label = label;
            this.recommended = recommended;
            this.current = current;
            this.matches = matches;
            this.apply = apply;
        }
    }

    private interface Apply {
        void to(SharedPreferences.Editor ed);
    }

    /**
     * First start: the guide on a new install, otherwise the summary, once. Call from the main
     * screen, after the settings for this device have been written. True if something was shown.
     */
    public static boolean maybeShowFirstRun(Activity activity) {
        try {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
            if (prefs.getBoolean(SUMMARY_SHOWN_PREF_STRING, false)) {
                return false;
            }
            prefs.edit().putBoolean(SUMMARY_SHOWN_PREF_STRING, true).apply();
            if (FirstSteps.isNewInstall(activity)) {
                FirstSteps.show(activity, true);
            } else {
                show(activity);
            }
            return true;
        } catch (Throwable t) {
            LimeLog.warning("DeviceSetup: " + t);
            return false;
        }
    }

    /** Resolution, frame rate and codec set right now, such as "1080p, 60 fps, HEVC (H.265)". */
    static String videoInUse(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        String codec = codecLabel(context, prefs.getString(PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING,
                PreferenceConfiguration.DEFAULT_VIDEO_FORMAT));
        return resolutionLabel(prefs.getString(PreferenceConfiguration.RESOLUTION_PREF_STRING,
                PreferenceConfiguration.DEFAULT_RESOLUTION)) + ", " +
                prefs.getString(PreferenceConfiguration.FPS_PREF_STRING, PreferenceConfiguration.DEFAULT_FPS) + " fps" +
                // "Automatic" says nothing without the name of the setting
                (codec.equals(context.getString(R.string.device_setup_auto)) ? "" : ", " + codec);
    }

    static void show(final Activity activity) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        final List<Item> items = buildItems(activity, prefs);

        boolean allMatch = true;
        for (Item item : items) {
            allMatch &= item.matches;
        }

        StringBuilder msg = new StringBuilder();
        msg.append(activity.getString(R.string.device_setup_detected)).append('\n')
                .append(describeDevice(activity)).append("\n\n");
        msg.append(activity.getString(allMatch ? R.string.device_setup_applied : R.string.device_setup_recommended))
                .append('\n');
        for (Item item : items) {
            msg.append("• ").append(item.label).append(": ").append(item.recommended);
            if (!item.matches) {
                msg.append("  (").append(activity.getString(R.string.device_setup_now, item.current)).append(')');
            }
            msg.append('\n');
        }
        for (String note : notes(activity)) {
            msg.append('\n').append(note);
        }

        // Own scrolling text instead of setMessage(): on a Fire TV the message is taller than the
        // dialog, and the D-pad can only scroll it if the ScrollView itself takes focus.
        int pad = Math.round(20 * activity.getResources().getDisplayMetrics().density);
        TextView text = new TextView(activity);
        text.setText(msg.toString().trim());
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        text.setPadding(pad, pad / 2, pad, pad / 2);
        text.setFocusable(false);
        ScrollView scroll = new ScrollView(activity);
        scroll.setFocusable(true);
        if (AnonymousStats.isAvailable()) {
            // Opt-in, unticked by default. Inside the scrolling area so the D-pad reaches it
            // after the text; it takes effect as soon as it's ticked.
            LinearLayout content = new LinearLayout(activity);
            content.setOrientation(LinearLayout.VERTICAL);
            content.addView(text);
            CheckBox stats = new CheckBox(activity);
            stats.setText(R.string.title_anonymous_stats);
            stats.setChecked(AnonymousStats.isEnabled(activity));
            stats.setOnCheckedChangeListener((v, checked) -> AnonymousStats.setEnabled(activity, checked));
            stats.setPadding(pad / 4, 0, pad / 2, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMargins(pad - pad / 4, pad / 4, pad, 0);
            content.addView(stats, lp);
            TextView what = new TextView(activity);
            what.setText(R.string.summary_anonymous_stats);
            what.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            what.setPadding(pad, 0, pad, pad / 2);
            what.setFocusable(false);
            content.addView(what);
            scroll.addView(content);
        } else {
            scroll.addView(text);
        }

        AlertDialog.Builder b = new AlertDialog.Builder(activity)
                .setTitle(allMatch ? R.string.device_setup_title_applied : R.string.device_setup_title_recommended)
                .setView(scroll)
                .setNeutralButton(R.string.device_setup_measure, (d, w) ->
                        activity.startActivity(new Intent(activity, CodecTestActivity.class)));
        if (allMatch) {
            b.setPositiveButton(R.string.device_setup_ok, null);
        } else {
            b.setPositiveButton(R.string.device_setup_use, (d, w) -> {
                SharedPreferences.Editor ed = prefs.edit();
                for (Item item : items) {
                    if (!item.matches) {
                        item.apply.to(ed);
                    }
                }
                ed.apply();
                LimeLog.info("DeviceSetup: recommended settings applied");
            });
            b.setNegativeButton(R.string.device_setup_keep, null);
        }

        AlertDialog dialog = b.create();
        dialog.setOnShowListener(d -> focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
        // Some TVs (TCL, Realtek) leave nothing focused after onShow: ask again once laid out
        Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (ok != null) {
            ok.post(() -> focusPositive(dialog));
        }
    }

    public static void focusPositive(AlertDialog dialog) {
        Button ok = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if (ok != null && !ok.hasFocus()) {
            ok.setFocusable(true);
            // In touch mode (e.g. after starting from ADB) requestFocus() is ignored. Only on TVs:
            // on a phone this would make the first tap just focus the button.
            if (DeviceClass.isTv(dialog.getContext())) {
                ok.setFocusableInTouchMode(true);
            }
            ok.requestFocus();
        }
    }

    private static List<Item> buildItems(Context context, SharedPreferences prefs) {
        List<Item> items = new ArrayList<>();

        String[] d = PreferenceConfiguration.pickDeviceVideoDefaults(context);
        final String res = d != null ? d[0] : PreferenceConfiguration.DEFAULT_RESOLUTION;
        final String fps = d != null ? d[1] : PreferenceConfiguration.DEFAULT_FPS;
        final String codec = d != null && d[2] != null ? d[2] : PreferenceConfiguration.DEFAULT_VIDEO_FORMAT;

        String curRes = prefs.getString(PreferenceConfiguration.RESOLUTION_PREF_STRING, PreferenceConfiguration.DEFAULT_RESOLUTION);
        String curFps = prefs.getString(PreferenceConfiguration.FPS_PREF_STRING, PreferenceConfiguration.DEFAULT_FPS);
        items.add(new Item(context.getString(R.string.device_setup_video),
                resolutionLabel(res) + " " + fps + " fps",
                resolutionLabel(curRes) + " " + curFps + " fps",
                res.equals(curRes) && fps.equals(curFps),
                ed -> ed.putString(PreferenceConfiguration.RESOLUTION_PREF_STRING, res)
                        .putString(PreferenceConfiguration.FPS_PREF_STRING, fps)));

        String curCodec = prefs.getString(PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING, PreferenceConfiguration.DEFAULT_VIDEO_FORMAT);
        items.add(new Item(context.getString(R.string.title_video_format),
                codecLabel(context, codec), codecLabel(context, curCodec), codec.equals(curCodec),
                ed -> ed.putString(PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING, codec)));

        // The bitrate isn't stored: while untouched it follows resolution and frame rate
        int recBitrate = PreferenceConfiguration.capDefaultBitrateForDevice(context,
                PreferenceConfiguration.getDefaultBitrate(res, fps));
        boolean bitrateStored = prefs.contains(PreferenceConfiguration.BITRATE_PREF_STRING);
        int curBitrate = bitrateStored ? prefs.getInt(PreferenceConfiguration.BITRATE_PREF_STRING, recBitrate) :
                PreferenceConfiguration.capDefaultBitrateForDevice(context,
                        PreferenceConfiguration.getDefaultBitrate(curRes, curFps));
        items.add(new Item(context.getString(R.string.title_seekbar_bitrate),
                mbps(recBitrate), mbps(curBitrate), curBitrate == recBitrate,
                ed -> ed.remove(PreferenceConfiguration.BITRATE_PREF_STRING)));

        final String pacing = PreferenceConfiguration.recommendedFramePacing(context);
        String curPacing = prefs.getString(PreferenceConfiguration.FRAME_PACING_PREF_STRING, PreferenceConfiguration.DEFAULT_FRAME_PACING);
        items.add(new Item(context.getString(R.string.title_frame_pacing),
                pacingLabel(context, pacing), pacingLabel(context, curPacing), pacing.equals(curPacing),
                ed -> PreferenceConfiguration.putFramePacing(ed, pacing)));

        if (PreferenceConfiguration.recommendOneFramePerRefresh(context)) {
            boolean cur = prefs.getBoolean(PreferenceConfiguration.ONE_FRAME_PER_REFRESH_PREF_STRING, false);
            items.add(new Item(context.getString(R.string.presets_one_per_refresh),
                    onOff(context, true), onOff(context, cur), cur,
                    ed -> PreferenceConfiguration.putOneFramePerRefresh(ed, true)));
        }

        boolean tv = DeviceClass.isTv(context);

        // Realtek TVs (TCL): frames tied to their own refresh (PR 15). "Automatic" turns it on there.
        if (tv && PreferenceConfiguration.isRealtekSoc() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            String cur = prefs.getString(PreferenceConfiguration.VSYNC_PRESENT_PREF_STRING, PreferenceConfiguration.VSYNC_PRESENT_AUTO);
            items.add(new Item(context.getString(R.string.device_setup_vsync),
                    vsyncLabel(context, PreferenceConfiguration.VSYNC_PRESENT_AUTO), vsyncLabel(context, cur),
                    !PreferenceConfiguration.VSYNC_PRESENT_OFF.equals(cur),
                    ed -> ed.putString(PreferenceConfiguration.VSYNC_PRESENT_PREF_STRING, PreferenceConfiguration.VSYNC_PRESENT_AUTO)));
        }

        // Vendor low latency keys wherever they change something (see recommendUltraLowLatency)
        if (PreferenceConfiguration.recommendUltraLowLatency(context)) {
            boolean cur = prefs.getBoolean(PreferenceConfiguration.ULTRA_LOW_LATENCY_KEY, true);
            items.add(new Item(context.getString(R.string.title_checkbox_ultra_low_latency),
                    onOff(context, true), onOff(context, cur), cur,
                    ed -> ed.putBoolean(PreferenceConfiguration.ULTRA_LOW_LATENCY_KEY, true)));
        }

        // MediaTek TVs: HDR still untested, so it stays off unless the user turns it on
        if (tv && DeviceClass.isMediaTek()) {
            boolean cur = prefs.getBoolean(PreferenceConfiguration.ENABLE_HDR_PREF_STRING, false);
            items.add(new Item("HDR", onOff(context, false), onOff(context, cur), !cur,
                    ed -> ed.putBoolean(PreferenceConfiguration.ENABLE_HDR_PREF_STRING, false)));
        }

        return items;
    }

    private static List<String> notes(Context context) {
        List<String> notes = new ArrayList<>();
        boolean tv = DeviceClass.isTv(context);
        if (tv) {
            // Seen on a TV over the Internet: 4K stuttered, 1080p was fine
            notes.add(context.getString(R.string.device_setup_note_tv_4k));
        }
        if (tv && DeviceClass.isMediaTek()) {
            notes.add(context.getString(R.string.device_setup_note_mtk_hdr));
        }
        if (SessionStats.isFirstTry(context)) {
            notes.add(context.getString(R.string.first_try_hint));
        }
        notes.add(context.getString(R.string.device_setup_note_report));
        return notes;
    }

    static String describeDevice(Context context) {
        String type;
        if (DeviceClass.isFireTv(context)) {
            type = "Fire TV";
        } else if (DeviceClass.isTv(context)) {
            type = context.getString(R.string.device_setup_type_tv);
        } else if (context.getResources().getConfiguration().smallestScreenWidthDp >= 600) {
            type = context.getString(R.string.device_setup_type_tablet);
        } else {
            type = context.getString(R.string.device_setup_type_phone);
        }

        String chip = DeviceReport.getSoc();
        if (DeviceClass.isDimensity(context)) {
            chip = "MediaTek Dimensity (" + chip + ")";
        } else if (PreferenceConfiguration.isRealtekSoc() && !chip.toLowerCase(Locale.US).contains("realtek")) {
            chip = "Realtek (" + chip + ")";
        } else if (DeviceClass.isMediaTek() && !chip.toLowerCase(Locale.US).contains("mediatek")) {
            chip = "MediaTek (" + chip + ")";
        }

        StringBuilder decoders = new StringBuilder("H.264");
        if (DeviceClass.hasHardwareDecoder("video/hevc")) {
            decoders.append(", HEVC");
        }
        if (DeviceClass.hasHardwareDecoder("video/av01")) {
            decoders.append(", AV1");
        }

        return DeviceReport.getDeviceName() + " (" + type + ")\n" +
                context.getString(R.string.device_setup_chip) + ": " + chip + "\n" +
                context.getString(R.string.device_setup_decoders) + ": " + decoders + "\n" +
                DeviceReport.getAndroidVersion() +
                (DeviceClass.isLowEnd(context) ? "\n" + context.getString(R.string.device_setup_low_end) : "");
    }

    public static String resolutionLabel(String res) {
        switch (res) {
            case "1280x720": return "720p";
            case "1920x1080": return "1080p";
            case "2560x1440": return "1440p";
            case "3840x2160": return "4K";
            default: return res;
        }
    }

    static String codecLabel(Context context, String codec) {
        switch (codec) {
            case "forceh265": return "HEVC (H.265)";
            case "forceav1": return "AV1";
            case "neverh265": return "H.264";
            default: return context.getString(R.string.device_setup_auto);
        }
    }

    private static String pacingLabel(Context context, String value) {
        String[] values = context.getResources().getStringArray(R.array.video_frame_pacing_values);
        String[] names = context.getResources().getStringArray(R.array.video_frame_pacing_names);
        for (int i = 0; i < values.length && i < names.length; i++) {
            if (values[i].equals(value)) {
                return names[i];
            }
        }
        return value;
    }

    private static String vsyncLabel(Context context, String value) {
        if (PreferenceConfiguration.VSYNC_PRESENT_ON.equals(value)) {
            return context.getString(R.string.vsync_present_on);
        } else if (PreferenceConfiguration.VSYNC_PRESENT_FAST.equals(value)) {
            return context.getString(R.string.vsync_present_fast);
        } else if (PreferenceConfiguration.VSYNC_PRESENT_OFF.equals(value)) {
            return context.getString(R.string.vsync_present_off);
        }
        return context.getString(R.string.vsync_present_auto);
    }

    private static String onOff(Context context, boolean on) {
        return context.getString(on ? R.string.device_setup_on : R.string.device_setup_off);
    }

    static String mbps(int kbps) {
        return (kbps % 1000 == 0 ? Integer.toString(kbps / 1000) :
                String.format(Locale.US, "%.1f", kbps / 1000f)) + " Mbps";
    }
}
