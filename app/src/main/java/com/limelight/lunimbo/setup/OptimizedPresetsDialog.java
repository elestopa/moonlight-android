package com.limelight.lunimbo.setup;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.preference.PreferenceManager;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.preferences.PreferenceConfiguration;

import java.util.List;
import java.util.Locale;

/** Settings > Recommend settings: prepare or measure the device, or pick a ready-made one, see what it changes and confirm. */
public final class OptimizedPresetsDialog {
    private OptimizedPresetsDialog() {}

    public static void show(final Activity activity, final Runnable onApplied, final Runnable onMeasure) {
        if (activity == null || activity.isFinishing()) {
            return;
        }
        final SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(activity);
        final List<OptimizedPresets.Preset> presets = OptimizedPresets.forDevice(describe(activity));
        presets.add(0, null); // "Prepare this device"
        presets.add(1, null); // "Measure this device"

        int inUse = -1;
        for (int i = 2; i < presets.size() && inUse < 0; i++) {
            if (isInUse(activity, prefs, presets.get(i))) {
                inUse = i;
            }
        }
        final int current = inUse;

        ArrayAdapter<OptimizedPresets.Preset> adapter = new ArrayAdapter<OptimizedPresets.Preset>(
                activity, android.R.layout.simple_list_item_2, android.R.id.text1, presets) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = convertView != null ? convertView : LayoutInflater.from(activity)
                        .inflate(android.R.layout.simple_list_item_2, parent, false);
                if (position < 2) {
                    ((TextView) view.findViewById(android.R.id.text1)).setText(position == 0 ?
                            R.string.prepare_title : R.string.presets_measure);
                    ((TextView) view.findViewById(android.R.id.text2)).setText(position == 0 ?
                            (Build.VERSION.SDK_INT >= 33 ? R.string.prepare_info : R.string.prepare_info_no_game) : R.string.presets_measure_info);
                    return view;
                }
                String title = title(activity, getItem(position));
                ((TextView) view.findViewById(android.R.id.text1)).setText(position == current ?
                        activity.getString(R.string.presets_in_use, title) : title);
                ((TextView) view.findViewById(android.R.id.text2)).setText(values(activity, getItem(position)));
                return view;
            }
        };

        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.title_optimized_presets)
                .setAdapter(adapter, (d, which) -> {
                    if (which == 0) {
                        PrepareDialog.show(activity, onApplied, onMeasure);
                    } else if (which == 1) {
                        onMeasure.run();
                    } else {
                        confirm(activity, prefs, presets.get(which), onApplied, onMeasure);
                    }
                })
                .setNegativeButton(R.string.presets_close, null)
                .create();
        dialog.show();
        TvFocus.style(dialog);
        if (DeviceClass.isTv(activity)) {
            // Same as DeviceSetup: some TVs open the dialog with nothing focused
            dialog.getListView().post(() -> {
                dialog.getListView().requestFocus();
                dialog.getListView().setSelection(Math.max(0, current));
            });
        }
    }

    private static void confirm(Activity activity, SharedPreferences prefs, OptimizedPresets.Preset p,
                                Runnable onApplied, Runnable onMeasure) {
        StringBuilder msg = new StringBuilder(activity.getString(description(p)));
        msg.append("\n\n").append(values(activity, p));
        if (!OptimizedPresets.RES_1080P.equals(p.resolution)) {
            msg.append("\n\n").append(activity.getString(R.string.presets_note_game_resolution));
        }
        if (DeviceClass.isTv(activity) && "TCL".equalsIgnoreCase(Build.MANUFACTURER)) {
            msg.append("\n\n").append(activity.getString(R.string.presets_note_tcl_sound));
        }
        if (DeviceClass.isFireTv(activity)) {
            if (p.kind == OptimizedPresets.Kind.SMOOTHER) {
                msg.append("\n\n").append(activity.getString(R.string.presets_note_firetv_smoother));
            }
            if (p.kind == OptimizedPresets.Kind.HIGH_FPS) {
                msg.append("\n\n").append(activity.getString(R.string.presets_note_firetv_high_fps));
            }
            // ALLM (asking the TV for its game mode) needs Android 11: Fire OS 8. The 4K Max (2021)
            // is on Fire OS 7, so the TV has to be put in game mode by hand there.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                msg.append("\n\n").append(activity.getString(R.string.presets_note_firetv_game_mode));
            }
            msg.append("\n\n").append(activity.getString(R.string.presets_note_firetv_tv));
        }

        final AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(title(activity, p))
                .setMessage(msg)
                .setPositiveButton(R.string.presets_use, (d, w) -> {
                    apply(prefs, p);
                    if (onApplied != null) {
                        onApplied.run();
                    }
                })
                .setNegativeButton(R.string.presets_back, (d, w) -> show(activity, onApplied, onMeasure))
                .create();
        dialog.setOnShowListener(d -> DeviceSetup.focusPositive(dialog));
        dialog.show();
        TvFocus.style(dialog);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).post(() -> DeviceSetup.focusPositive(dialog));
    }

    private static void apply(SharedPreferences prefs, OptimizedPresets.Preset p) {
        SharedPreferences.Editor ed = prefs.edit()
                .putString(PreferenceConfiguration.RESOLUTION_PREF_STRING, p.resolution)
                .putString(PreferenceConfiguration.FPS_PREF_STRING, p.fps)
                .putString(PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING, p.codec)
                .putInt(PreferenceConfiguration.BITRATE_PREF_STRING, p.bitrateKbps)
                .putString(PreferenceConfiguration.VSYNC_PRESENT_PREF_STRING, PreferenceConfiguration.VSYNC_PRESENT_AUTO);
        PreferenceConfiguration.putFramePacing(ed, p.pacing);
        if (p.onePerRefresh != null) {
            PreferenceConfiguration.putOneFramePerRefresh(ed, p.onePerRefresh);
        }
        // commit(): Settings reloads right after and must read the new values
        ed.commit();
        LimeLog.info("Optimized preset applied: " + p.kind);
    }

    private static boolean isInUse(Context context, SharedPreferences prefs, OptimizedPresets.Preset p) {
        String res = prefs.getString(PreferenceConfiguration.RESOLUTION_PREF_STRING, PreferenceConfiguration.DEFAULT_RESOLUTION);
        String fps = prefs.getString(PreferenceConfiguration.FPS_PREF_STRING, PreferenceConfiguration.DEFAULT_FPS);
        int bitrate = prefs.getInt(PreferenceConfiguration.BITRATE_PREF_STRING,
                PreferenceConfiguration.capDefaultBitrateForDevice(context, PreferenceConfiguration.getDefaultBitrate(res, fps)));
        return p.resolution.equals(res) && p.fps.equals(fps) && p.bitrateKbps == bitrate &&
                p.codec.equals(prefs.getString(PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING, PreferenceConfiguration.DEFAULT_VIDEO_FORMAT)) &&
                p.pacing.equals(prefs.getString(PreferenceConfiguration.FRAME_PACING_PREF_STRING, PreferenceConfiguration.DEFAULT_FRAME_PACING)) &&
                (p.onePerRefresh == null || p.onePerRefresh ==
                        prefs.getBoolean(PreferenceConfiguration.ONE_FRAME_PER_REFRESH_PREF_STRING, false));
    }

    private static OptimizedPresets.Device describe(Context context) {
        OptimizedPresets.Device d = new OptimizedPresets.Device();
        boolean tv = DeviceClass.isTv(context);
        String[] video = PreferenceConfiguration.pickDeviceVideoDefaults(context);
        d.resolution = video != null ? video[0] : PreferenceConfiguration.DEFAULT_RESOLUTION;
        d.fps = video != null ? video[1] : PreferenceConfiguration.DEFAULT_FPS;
        d.codec = video != null && video[2] != null ? video[2] : PreferenceConfiguration.DEFAULT_VIDEO_FORMAT;
        d.pacing = PreferenceConfiguration.recommendedFramePacing(context);
        d.onePerRefresh = PreferenceConfiguration.canUseOneFramePerRefresh(Build.VERSION.SDK_INT, d.pacing,
                Integer.parseInt(d.fps), PreferenceConfiguration.getMaxDisplayRefreshRate(context));
        d.bitrateKbps = PreferenceConfiguration.capDefaultBitrateForDevice(context,
                PreferenceConfiguration.getDefaultBitrate(d.resolution, d.fps));
        d.realtekTv = tv && PreferenceConfiguration.isRealtekSoc();
        d.maxBitrateKbps = DeviceClass.isFireTv(context) ? 35000 : 40000;
        d.plays4k = tv && decoderMayPlay4k(context) && PreferenceConfiguration.hasDisplayMode(context, 2160) &&
                DeviceClass.hasHardwareDecoder("video/hevc") &&
                DeviceClass.hardwareDecoderHandles("video/hevc", 3840, 2160, 60);
        // Any TV, box or stick, if the TV or monitor really offers 1080p at ~120 Hz
        d.plays1080p120 = PreferenceConfiguration.outputTakes1080p120(context);
        d.highFpsBitrateKbps = PreferenceConfiguration.capDefaultBitrateForDevice(context,
                PreferenceConfiguration.getDefaultBitrate(OptimizedPresets.RES_1080P, "120"));
        return d;
    }

    /**
     * Fire TV sticks from the 4K Max (2021) on have 2 GB of RAM, so they count as low-end, but Amazon
     * specifies their decoder for HEVC 4K60 at 35 Mbps and it was measured at 4-8 ms there
     * (moonlight-android#1276). Go by the model on Fire TV: the 2018 4K stick, Lite and older are
     * left out (15 Mbps cap), and so is an Amazon device we don't know.
     */
    private static boolean decoderMayPlay4k(Context context) {
        if (DeviceClass.isFireTv(context)) {
            DeviceClass.FireTvTier tier = DeviceClass.getFireTvTier(context);
            return tier == DeviceClass.FireTvTier.MID || tier == DeviceClass.FireTvTier.HIGH;
        }
        // Android 10+ answers from the decoder's measured performance (checked by the caller): a TCL
        // with 1.8 GB of RAM plays 4K60 HEVC fine, so low RAM alone doesn't hide 4K there.
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q || !DeviceClass.isLowEnd(context);
    }

    private static String title(Context context, OptimizedPresets.Preset p) {
        switch (p.kind) {
            case ONE_PER_REFRESH: return context.getString(R.string.preset_one_per_refresh);
            case LESS_DELAY: return context.getString(R.string.preset_less_delay);
            case SMOOTHER: return context.getString(R.string.preset_smoother);
            case SHARPER: return context.getString(R.string.preset_sharper);
            case HIGH_FPS: return context.getString(R.string.preset_high_fps);
            case WEAK_NETWORK: return context.getString(R.string.preset_weak_network);
            default: return context.getString(R.string.preset_recommended);
        }
    }

    private static int description(OptimizedPresets.Preset p) {
        switch (p.kind) {
            case ONE_PER_REFRESH: return R.string.preset_one_per_refresh_info;
            case LESS_DELAY: return R.string.preset_less_delay_info;
            case SMOOTHER: return R.string.preset_smoother_info;
            case SHARPER: return R.string.preset_sharper_info;
            case HIGH_FPS: return R.string.preset_high_fps_info;
            case WEAK_NETWORK: return R.string.preset_weak_network_info;
            default: return R.string.preset_recommended_info;
        }
    }

    private static String values(Context context, OptimizedPresets.Preset p) {
        return String.format(Locale.getDefault(), "%s · %s fps · %s · %s · %s",
                DeviceSetup.resolutionLabel(p.resolution), p.fps,
                DeviceSetup.codecLabel(context, p.codec), DeviceSetup.mbps(p.bitrateKbps),
                context.getString(OptimizedPresets.PACING_LATENCY.equals(p.pacing) ?
                        R.string.presets_pacing_latency : R.string.presets_pacing_balanced));
    }
}
