package com.limelight.utils;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.net.Uri;
import android.os.Build;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Display;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.limelight.BuildConfig;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.nvstream.jni.MoonBridge;
import com.limelight.preferences.PreferenceConfiguration;

import org.json.JSONObject;

import java.util.Locale;

/**
 * Builds a plain-text device report that people can read and then send to the GitHub
 * issue forms (.github/ISSUE_TEMPLATE/device_report.yml and bug_report.yml).
 *
 * Privacy: the report only holds the device model, SoC, Android version, Diana version,
 * the video decoders, a whitelist of stream settings and the numbers of the last stream.
 * It never holds host names, IP or DDNS addresses, PC UUIDs, pairing certificates,
 * session keys or device identifiers (serial, Android ID, Build.FINGERPRINT). Nothing is
 * sent by the app: the person sees the text and decides to open GitHub, copy or share it.
 */
public final class DeviceReport {
    private DeviceReport() {}

    private static final String ISSUES_URL = "https://github.com/elestopa/moonlight-android/issues/new";
    public static final String TEMPLATE_DEVICE = "device_report.yml";
    public static final String TEMPLATE_BUG = "bug_report.yml";

    // GitHub answers long URLs with an error page, so the full report only goes in the URL below this size
    private static final int MAX_URL_LENGTH = 7000;

    private static final String PREFS_NAME = "device_report";
    private static final String LAST_SESSION_KEY = "last_session";

    /** Numbers of the stream that just ended. Only numbers and codec names: nothing about the host. */
    public static void saveLastSession(Context context, String codec, String decoderName,
                                       int width, int height, float fps, int bitrateKbps,
                                       boolean remote, int avgDecoderMs, int avgEndToEndMs,
                                       float framesLostPercent, long durationSec, String framePacing) {
        try {
            JSONObject o = new JSONObject();
            o.put("codec", codec);
            o.put("decoder", decoderName != null ? decoderName : "");
            o.put("width", width);
            o.put("height", height);
            o.put("fps", fps);
            o.put("bitrateKbps", bitrateKbps);
            o.put("remote", remote);
            o.put("avgDecoderMs", avgDecoderMs);
            o.put("avgEndToEndMs", avgEndToEndMs);
            o.put("framesLostPercent", framesLostPercent);
            o.put("durationSec", durationSec);
            o.put("framePacing", framePacing != null ? framePacing : "");
            o.put("appVersion", BuildConfig.VERSION_NAME);
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit().putString(LAST_SESSION_KEY, o.toString()).apply();
        } catch (Exception e) {
            LimeLog.warning("DeviceReport: could not save the last session: " + e);
        }
    }

    private static JSONObject getLastSession(Context context) {
        try {
            String raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(LAST_SESSION_KEY, null);
            return raw != null ? new JSONObject(raw) : null;
        } catch (Exception e) {
            return null;
        }
    }

    public static String getDeviceName() {
        String manufacturer = Build.MANUFACTURER != null ? Build.MANUFACTURER : "";
        String model = Build.MODEL != null ? Build.MODEL : "";
        if (model.toLowerCase(Locale.US).startsWith(manufacturer.toLowerCase(Locale.US))) {
            return model;
        }
        return capitalize(manufacturer) + " " + model;
    }

    public static String getSoc() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                Build.SOC_MODEL != null && !Build.SOC_MODEL.isEmpty() && !Build.SOC_MODEL.equalsIgnoreCase("unknown")) {
            return Build.SOC_MANUFACTURER + " " + Build.SOC_MODEL;
        }
        return Build.HARDWARE + " / " + Build.BOARD;
    }

    public static String getAndroidVersion() {
        return "Android " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")";
    }

    private static String capitalize(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        return s.substring(0, 1).toUpperCase(Locale.US) + s.substring(1);
    }

    private static String deviceType(Context context) {
        if (DeviceClass.isFireTv(context)) {
            return "Fire TV (" + DeviceClass.getFireTvTier(context) + ")";
        }
        if (DeviceClass.isTv(context)) {
            return "Android TV / Google TV";
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                context.getPackageManager().hasSystemFeature("android.hardware.type.automotive")) {
            return "Automotive";
        }
        return context.getResources().getConfiguration().smallestScreenWidthDp >= 600 ? "Tablet" : "Phone";
    }

    private static String displayInfo(Context context) {
        try {
            WindowManager wm = (WindowManager) context.getSystemService(Context.WINDOW_SERVICE);
            Display display = wm.getDefaultDisplay();
            DisplayMetrics metrics = new DisplayMetrics();
            display.getRealMetrics(metrics);
            float maxHz = display.getRefreshRate();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                for (Display.Mode mode : display.getSupportedModes()) {
                    maxHz = Math.max(maxHz, mode.getRefreshRate());
                }
            }
            String hdr = "";
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                Display.HdrCapabilities caps = display.getHdrCapabilities();
                hdr = caps != null && caps.getSupportedHdrTypes().length > 0 ? ", HDR" : ", no HDR";
            }
            return Math.max(metrics.widthPixels, metrics.heightPixels) + "x" +
                    Math.min(metrics.widthPixels, metrics.heightPixels) +
                    String.format(Locale.US, ", up to %.0f Hz", maxHz) + hdr;
        } catch (Throwable t) {
            return "?";
        }
    }

    private static String ramInfo(Context context) {
        try {
            ActivityManager am = (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
            ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(info);
            return String.format(Locale.US, "%.1f GB", info.totalMem / (1024.0 * 1024.0 * 1024.0));
        } catch (Throwable t) {
            return "?";
        }
    }

    private static void appendDecoders(StringBuilder sb) {
        String[][] mimes = {{"video/avc", "H.264"}, {"video/hevc", "HEVC"}, {"video/av01", "AV1"}};
        MediaCodecInfo[] codecs;
        try {
            codecs = new MediaCodecList(MediaCodecList.REGULAR_CODECS).getCodecInfos();
        } catch (Throwable t) {
            sb.append("- ?\n");
            return;
        }
        for (String[] mime : mimes) {
            StringBuilder line = new StringBuilder();
            for (MediaCodecInfo info : codecs) {
                if (info.isEncoder()) {
                    continue;
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && info.isAlias()) {
                    continue;
                }
                boolean handles = false;
                for (String type : info.getSupportedTypes()) {
                    if (type.equalsIgnoreCase(mime[0])) {
                        handles = true;
                        break;
                    }
                }
                if (!handles) {
                    continue;
                }
                String name = info.getName();
                boolean software = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ?
                        info.isSoftwareOnly() :
                        name.startsWith("OMX.google.") || name.startsWith("c2.android.");
                if (software) {
                    continue;
                }
                if (line.length() > 0) {
                    line.append("; ");
                }
                line.append(name);
                try {
                    MediaCodecInfo.CodecCapabilities caps = info.getCapabilitiesForType(mime[0]);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                            caps.isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_LowLatency)) {
                        line.append(" [low-latency]");
                    }
                    MediaCodecInfo.VideoCapabilities v = caps.getVideoCapabilities();
                    if (v != null) {
                        line.append(" max ").append(v.getSupportedWidths().getUpper())
                                .append('x').append(v.getSupportedHeights().getUpper());
                        if (v.areSizeAndRateSupported(3840, 2160, 60)) {
                            line.append(", 4K60");
                        } else if (v.areSizeAndRateSupported(1920, 1080, 120)) {
                            line.append(", 1080p120");
                        } else if (v.areSizeAndRateSupported(1920, 1080, 60)) {
                            line.append(", 1080p60");
                        }
                    }
                } catch (Throwable ignored) {}
            }
            sb.append("- ").append(mime[1]).append(": ")
                    .append(line.length() > 0 ? line : "no hardware decoder").append('\n');
        }
    }

    private static String videoFormatName(PreferenceConfiguration.FormatOption option) {
        if (option == null) {
            return "?";
        }
        switch (option) {
            case FORCE_AV1: return "AV1";
            case FORCE_HEVC: return "HEVC";
            case FORCE_H264: return "H.264";
            default: return "Auto";
        }
    }

    private static String audioName(MoonBridge.AudioConfiguration audio) {
        if (audio == null) {
            return "?";
        }
        switch (audio.channelCount) {
            case 8: return "7.1";
            case 6: return "5.1";
            default: return "Stereo";
        }
    }

    private static String framePacingName(int framePacing) {
        switch (framePacing) {
            case PreferenceConfiguration.FRAME_PACING_MIN_LATENCY: return "Lowest latency";
            case PreferenceConfiguration.FRAME_PACING_BALANCED: return "Balanced";
            case PreferenceConfiguration.FRAME_PACING_CAP_FPS: return "Cap FPS";
            case PreferenceConfiguration.FRAME_PACING_MAX_SMOOTHNESS: return "Max smoothness";
            default: return String.valueOf(framePacing);
        }
    }

    private static String bitrateMbps(int kbps) {
        return String.format(Locale.US, "%.1f", kbps / 1000f);
    }

    /** The whole report, in English so anyone can read it on GitHub. */
    public static String build(Context context) {
        StringBuilder sb = new StringBuilder();
        sb.append("Diana ").append(BuildConfig.VERSION_NAME)
                .append(" (").append(BuildConfig.BUILD_TYPE).append(", ")
                .append(BuildConfig.FLAVOR).append(")\n");
        sb.append("Device: ").append(getDeviceName()).append(" - ").append(deviceType(context)).append('\n');
        sb.append("SoC: ").append(getSoc()).append('\n');
        sb.append("Android: ").append(getAndroidVersion()).append('\n');
        sb.append("ABI: ").append(Build.SUPPORTED_ABIS.length > 0 ? Build.SUPPORTED_ABIS[0] : "?")
                .append(", RAM: ").append(ramInfo(context)).append('\n');
        sb.append("Display: ").append(displayInfo(context)).append('\n');
        try {
            sb.append("Detected: dimensity=").append(DeviceClass.isDimensity(context))
                    .append(", mediatek=").append(DeviceClass.isMediaTek())
                    .append(", lowEnd=").append(DeviceClass.isLowEnd(context)).append('\n');
        } catch (Throwable ignored) {}

        sb.append("\nHardware decoders:\n");
        appendDecoders(sb);

        sb.append("\nSettings:\n");
        try {
            PreferenceConfiguration prefs = PreferenceConfiguration.readPreferences(context);
            sb.append("- Resolution: ").append(prefs.width).append('x').append(prefs.height)
                    .append(String.format(Locale.US, " @ %.0f fps", prefs.fps)).append('\n');
            sb.append("- Bitrate: ").append(bitrateMbps(prefs.bitrate)).append(" Mbps")
                    .append(", Internet: ").append(prefs.remoteBitrateAuto ? "auto" : bitrateMbps(prefs.remoteBitrate) + " Mbps")
                    .append('\n');
            sb.append("- Codec: ").append(videoFormatName(prefs.videoFormat))
                    .append(", HDR: ").append(prefs.enableHdr)
                    .append(", full range: ").append(prefs.fullRange).append('\n');
            sb.append("- Frame pacing: ").append(framePacingName(prefs.framePacing))
                    .append(", ultra low latency: ").append(prefs.enableUltraLowLatency)
                    .append(", MTK game mode: ").append(prefs.mtkCodec2GameMode).append('\n');
            sb.append("- Unlock FPS: ").append(prefs.unlockFps)
                    .append(", reduce refresh rate: ").append(prefs.reduceRefreshRate)
                    .append(", big cores: ").append(prefs.preferBigCores)
                    .append(", lower delays: ").append(prefs.preferLowerDelays).append('\n');
            sb.append("- Audio: ").append(audioName(prefs.audioConfiguration))
                    .append(", scale: ").append(prefs.videoScaleMode).append('\n');
        } catch (Throwable t) {
            sb.append("- ?\n");
        }

        sb.append("\nLast stream:\n");
        JSONObject last = getLastSession(context);
        if (last == null) {
            sb.append("- none yet\n");
        } else {
            sb.append("- Codec: ").append(last.optString("codec"))
                    .append(", decoder: ").append(last.optString("decoder")).append('\n');
            sb.append("- ").append(last.optInt("width")).append('x').append(last.optInt("height"))
                    .append(String.format(Locale.US, " @ %.0f fps", last.optDouble("fps")))
                    .append(", ").append(bitrateMbps(last.optInt("bitrateKbps"))).append(" Mbps")
                    .append(", ").append(last.optBoolean("remote") ? "Internet/VPN" : "local network").append('\n');
            sb.append("- Avg decoding latency: ").append(last.optInt("avgDecoderMs")).append(" ms")
                    .append(", avg end-to-end: ").append(last.optInt("avgEndToEndMs")).append(" ms").append('\n');
            sb.append(String.format(Locale.US, "- Frames lost: %.2f%%", last.optDouble("framesLostPercent")))
                    .append(", duration: ").append(last.optLong("durationSec") / 60).append(" min")
                    .append(", frame pacing: ").append(last.optString("framePacing")).append('\n');
            String version = last.optString("appVersion");
            if (!version.isEmpty() && !version.equals(BuildConfig.VERSION_NAME)) {
                sb.append("- (recorded with Diana ").append(version).append(")\n");
            }
        }
        return sb.toString();
    }

    private static String buildIssueUrl(Context context, String template, String report, boolean includeReport) {
        Uri.Builder b = Uri.parse(ISSUES_URL).buildUpon()
                .appendQueryParameter("template", template)
                .appendQueryParameter("device", getDeviceName())
                .appendQueryParameter("android", getAndroidVersion())
                .appendQueryParameter("app-version", BuildConfig.VERSION_NAME);
        if (TEMPLATE_DEVICE.equals(template)) {
            b.appendQueryParameter("title", "[Device]: " + getDeviceName());
            b.appendQueryParameter("soc", getSoc());
            JSONObject last = getLastSession(context);
            if (last != null) {
                b.appendQueryParameter("codec", last.optString("codec"));
                b.appendQueryParameter("resolution", last.optInt("width") + "x" + last.optInt("height") +
                        String.format(Locale.US, " @ %.0f", last.optDouble("fps")));
                b.appendQueryParameter("bitrate", bitrateMbps(last.optInt("bitrateKbps")));
                b.appendQueryParameter("decode-latency", String.valueOf(last.optInt("avgDecoderMs")));
            }
        }
        if (includeReport) {
            b.appendQueryParameter("report", report);
        }
        return b.build().toString();
    }

    private static void copy(Context context, String report) {
        ClipboardManager cm = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) {
            cm.setPrimaryClip(ClipData.newPlainText("Diana report", report));
        }
    }

    private static void openIssue(Activity activity, String template, String report) {
        String url = buildIssueUrl(activity, template, report, true);
        if (url.length() > MAX_URL_LENGTH) {
            // Too long for one link: GitHub gets the short fields and the person pastes the rest
            url = buildIssueUrl(activity, template, report, false);
            copy(activity, report);
            Toast.makeText(activity, R.string.report_too_long_copied, Toast.LENGTH_LONG).show();
        }
        HelpLauncher.launchUrl(activity, url);
    }

    private static void share(Activity activity, String report) {
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_SUBJECT, "Diana report - " + getDeviceName());
        intent.putExtra(Intent.EXTRA_TEXT, report);
        try {
            activity.startActivity(Intent.createChooser(intent, activity.getString(R.string.report_share)));
        } catch (Exception e) {
            copy(activity, report);
            Toast.makeText(activity, R.string.report_copied, Toast.LENGTH_SHORT).show();
        }
    }

    /** Asks which form to fill, then shows the report so the person reads it before sending. */
    public static void show(final Activity activity) {
        String[] choices = {
                activity.getString(R.string.report_type_device),
                activity.getString(R.string.report_type_bug)
        };
        TvFocus.style(new AlertDialog.Builder(activity)
                .setTitle(R.string.title_device_report)
                .setItems(choices, (dialog, which) ->
                        showPreview(activity, which == 1 ? TEMPLATE_BUG : TEMPLATE_DEVICE))
                .show());
    }

    private static void showPreview(final Activity activity, final String template) {
        final String report = build(activity);

        int pad = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16,
                activity.getResources().getDisplayMetrics());
        TextView text = new TextView(activity);
        text.setText(activity.getString(R.string.report_preview_intro) + "\n\n" + report);
        text.setTypeface(Typeface.MONOSPACE);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        // A selectable TextView grabs the D-pad and never lets it reach the buttons on a TV.
        // The Copy button covers the same need, so the text is plain and the scroll takes focus instead.
        text.setTextIsSelectable(false);
        text.setFocusable(false);
        text.setPadding(pad, pad / 2, pad, pad / 2);
        ScrollView scroll = new ScrollView(activity);
        scroll.setFocusable(true);
        scroll.addView(text);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(TEMPLATE_BUG.equals(template) ? R.string.report_type_bug : R.string.report_type_device)
                .setView(scroll)
                .setPositiveButton(R.string.report_open_github, (d, w) -> openIssue(activity, template, report))
                .setNeutralButton(R.string.report_share, (d, w) -> share(activity, report))
                .setNegativeButton(R.string.report_copy, (d, w) -> {
                    copy(activity, report);
                    Toast.makeText(activity, R.string.report_copied, Toast.LENGTH_SHORT).show();
                })
                .create();
        dialog.setOnShowListener(d -> {
            // Start on "Open on GitHub" so the remote or gamepad can send right away
            Button send = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (send != null) {
                send.setFocusable(true);
                send.requestFocus();
            }
        });
        dialog.show();
        TvFocus.style(dialog);
    }
}
