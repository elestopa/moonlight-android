package com.limelight.lunimbo.stats;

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
import com.limelight.binding.audio.AudioOutputCapabilities;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.session.TclGameMode;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.lunimbo.video.FrameFlow;
import com.limelight.nvstream.jni.MoonBridge;
import com.limelight.preferences.PreferenceConfiguration;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.utils.HelpLauncher;
import com.limelight.utils.PerformanceDataTracker;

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
 * sent by the app on its own: the person sees the text and then decides to send it to Diana's
 * receiver ({@link ReportSender}), show it as a QR without internet, open GitHub, copy or share it.
 */
public final class DeviceReport {
    private DeviceReport() {}

    /** Build number of the release (diana-N) plus the version name, which rarely changes. */
    private static String appVersion() {
        return BuildConfig.DIANA_BUILD + " · " + BuildConfig.VERSION_NAME;
    }

    private static final String ISSUES_URL = "https://github.com/elestopa/moonlight-android/issues/new";
    public static final String TEMPLATE_DEVICE = "device_report.yml";
    public static final String TEMPLATE_BUG = "bug_report.yml";

    // GitHub answers long URLs with an error page, so the full report only goes in the URL below this size
    private static final int MAX_URL_LENGTH = 7000;

    private static final String PREFS_NAME = "device_report";
    private static final String LAST_SESSION_KEY = "last_session";
    private static final int RECENT_SESSIONS = 10;
    private static final int PERF_ENTRIES = 5;

    // After a long enough stream, ask once in a while how it went. Never sends anything by itself.
    private static final String ASK_NEVER_KEY = "ask_never";
    private static final String ASK_LAST_KEY = "ask_last";
    private static final long ASK_EVERY_MS = 14L * 24 * 60 * 60 * 1000;
    private static final long ASK_MIN_SESSION_SEC = 10 * 60;
    /** After a stream that stuttered, sooner than that: it's when a report explains the most. */
    private static final long ASK_BAD_EVERY_MS = 7L * 24 * 60 * 60 * 1000;

    /** What the receiver accepts as topic (REPORT_FIELDS in stats-server/src/index.js). */
    private static final String[] TOPICS = {"good", "stutter", "latency", "crash", "av", "other"};

    /** Numbers of the stream that just ended. Only numbers and codec names: nothing about the host. */
    public static void saveLastSession(Context context, String codec, String decoderName,
                                       int width, int height, float fps, int bitrateKbps,
                                       boolean remote, int avgDecoderMs, int avgEndToEndMs,
                                       float framesLostPercent, long durationSec, String framePacing,
                                       String network, int rttMs, int rttMaxMs, float rttVarMs,
                                       float displayHz, float displayHzLow, float rxFps, float shownFps,
                                       FrameFlow.Summary flow, String delivery,
                                       String screenRate, String sound, String deviceState) {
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
            o.put("network", network);
            o.put("rttMs", rttMs);
            o.put("rttMaxMs", rttMaxMs);
            o.put("rttVarMs", rttVarMs);
            o.put("displayHz", displayHz);
            o.put("displayHzLow", displayHzLow);
            o.put("rxFps", rxFps);
            o.put("shownFps", shownFps);
            o.put("flow", flow.toJsonWithTimes());
            o.put("delivery", delivery);
            o.put("screenRate", screenRate);
            o.put("sound", sound);
            o.put("deviceState", deviceState);
            o.put("appVersion", appVersion());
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

    /** "0:42" or "12:05": a session under a minute used to show as "0 min". */
    private static String duration(long sec) {
        return String.format(Locale.US, "%d:%02d", sec / 60, sec % 60);
    }

    private static String bitrateMbps(int kbps) {
        return String.format(Locale.US, "%.1f", kbps / 1000f);
    }

    /**
     * The whole report, in English so anyone can read it on GitHub.
     * With withErrors, adds the last crash, how the app closed lately and the recent warnings. */
    public static String build(Context context, boolean withErrors) {
        StringBuilder sb = new StringBuilder();
        sb.append("Lunimbo ").append(appVersion())
                .append(" (").append(BuildConfig.BUILD_TYPE).append(", ")
                .append(BuildConfig.FLAVOR).append(")\n");
        sb.append("Device: ").append(getDeviceName()).append(" - ").append(deviceType(context)).append('\n');
        sb.append("SoC: ").append(getSoc()).append('\n');
        sb.append("Android: ").append(getAndroidVersion()).append('\n');
        String tclFirmware = TclGameMode.firmware();
        if (!tclFirmware.isEmpty()) {
            sb.append("TCL firmware: ").append(tclFirmware).append('\n');
        }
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

        String codecTest = com.limelight.preferences.CodecTestActivity.lastResult(context);
        if (!codecTest.isEmpty()) {
            sb.append("\nCodec test:\n").append(codecTest);
        }

        sb.append("\nSettings:\n");
        try {
            PreferenceConfiguration prefs = PreferenceConfiguration.readPreferences(context);
            sb.append("- Resolution: ").append(prefs.width).append('x').append(prefs.height)
                    .append(String.format(Locale.US, " @ %.0f fps", prefs.fps)).append('\n');
            sb.append("- Bitrate: ").append(bitrateMbps(prefs.bitrate)).append(" Mbps")
                    .append('\n');
            sb.append("- Metered network: ")
                    .append(prefs.meteredBitrate > 0 ? bitrateMbps(prefs.meteredBitrate) + " Mbps" : "automatic bitrate")
                    .append(", fit to screen: ")
                    .append(com.limelight.lunimbo.session.ScreenFit.describe(context, prefs)).append('\n');
            sb.append("- Codec: ").append(videoFormatName(prefs.videoFormat))
                    .append(", HDR: ").append(prefs.enableHdr)
                    .append(", full range: ").append(prefs.fullRange).append('\n');
            sb.append("- Frame pacing: ").append(framePacingName(prefs.framePacing))
                    .append(", ultra low latency: ").append(prefs.enableUltraLowLatency)
                    .append(", MTK game mode: ").append(prefs.mtkCodec2GameMode).append('\n');
            sb.append("- Unlock FPS: ").append(prefs.unlockFps)
                    .append(", reduce refresh rate: ").append(prefs.reduceRefreshRate)
                    .append(", big cores: ").append(prefs.preferBigCores).append('\n');
            sb.append("- Audio: ").append(prefs.audioConfigAuto ?
                            "Auto (now " + audioName(AudioOutputCapabilities.detect(context)) + ")" :
                            audioName(prefs.audioConfiguration))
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
                    .append(", ").append(last.optBoolean("remote") ? "Internet/VPN" : "local network");
            String network = last.optString("network");
            if (!network.isEmpty()) {
                sb.append(" over ").append(network);
            }
            sb.append('\n');
            sb.append("- Network round trip: ")
                    .append(SessionStats.rttText(last.optInt("rttMs", -1), last.optInt("rttMaxMs", -1),
                            (float) last.optDouble("rttVarMs", -1))).append('\n');
            if (last.optDouble("rxFps", -1) > 0) {
                sb.append(String.format(Locale.US, "- Average fps: %.1f received, ", last.optDouble("rxFps")))
                        .append(last.optDouble("shownFps", -1) > 0 ?
                                String.format(Locale.US, "%.1f shown", last.optDouble("shownFps")) : "shown unknown")
                        .append('\n');
            }
            float hz = (float) last.optDouble("displayHz", -1);
            if (hz > 0) {
                sb.append("- Screen during the stream: ")
                        .append(SessionStats.hzText(hz, (float) last.optDouble("displayHzLow", -1)));
                if (last.optDouble("shownFps", -1) > hz) {
                    sb.append(", so fewer frames were visible than Android counts as shown");
                }
                sb.append('\n');
            }
            String screenRate = last.optString("screenRate");
            if (!screenRate.isEmpty()) {
                sb.append("- Screen below the stream: ").append(screenRate).append('\n');
            }
            FrameFlow.Summary summary = FrameFlow.Summary.fromJson(last.optJSONObject("flow"));
            String flow = summary.text();
            if (!flow.isEmpty()) {
                sb.append("- Smoothness: ").append(flow).append('\n');
            }
            String pace = summary.paceText();
            if (!pace.isEmpty()) {
                sb.append("- Pace: ").append(pace).append('\n');
            }
            String pauseTimes = summary.pauseTimes();
            if (!pauseTimes.isEmpty()) {
                sb.append("- Longest pauses (device time): ").append(pauseTimes).append('\n');
            }
            String delivery = last.optString("delivery");
            if (!delivery.isEmpty()) {
                sb.append("- Delivered to the screen: ").append(delivery).append('\n');
            }
            sb.append("- Avg decoding latency: ").append(last.optInt("avgDecoderMs")).append(" ms")
                    .append(", from arrival to decoded: ").append(last.optInt("avgEndToEndMs")).append(" ms").append('\n');
            String sound = last.optString("sound");
            if (!sound.isEmpty()) {
                sb.append("- Sound: ").append(sound).append('\n');
            }
            String deviceState = last.optString("deviceState");
            if (!deviceState.isEmpty()) {
                sb.append("- Device: ").append(deviceState).append('\n');
            }
            sb.append(String.format(Locale.US, "- Frames lost: %.2f%%", last.optDouble("framesLostPercent")))
                    .append(", duration: ").append(duration(last.optLong("durationSec")))
                    .append(", frame pacing: ").append(last.optString("framePacing")).append('\n');
            String version = last.optString("appVersion");
            if (!version.isEmpty() && !version.equals(appVersion())) {
                sb.append("- (recorded with Lunimbo ").append(version).append(")\n");
            }
        }
        try {
            String recent = SessionStats.recentLines(context, RECENT_SESSIONS);
            if (!recent.isEmpty()) {
                sb.append("\nRecent sessions (newest first):\n").append(recent);
            }
            String perf = PerformanceDataTracker.lines(new PerformanceDataTracker().getLog(context), PERF_ENTRIES);
            if (!perf.isEmpty()) {
                sb.append("\nPerformance log (best moment of each configuration):\n").append(perf);
            }
        } catch (Throwable t) {
            sb.append("\nSessions: could not read them (").append(t.getClass().getSimpleName()).append(")\n");
        }
        if (withErrors) {
            try {
                sb.append(CrashLog.build(context));
            } catch (Throwable t) {
                sb.append("\nErrors: could not read them (").append(t.getClass().getSimpleName()).append(")\n");
            }
        }
        return sb.toString();
    }

    private static String buildIssueUrl(Context context, String template, String report, boolean includeReport) {
        Uri.Builder b = Uri.parse(ISSUES_URL).buildUpon()
                .appendQueryParameter("template", template)
                .appendQueryParameter("device", getDeviceName())
                .appendQueryParameter("android", getAndroidVersion())
                .appendQueryParameter("app-version", appVersion());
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
            cm.setPrimaryClip(ClipData.newPlainText("Lunimbo report", report));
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
        intent.putExtra(Intent.EXTRA_SUBJECT, "Lunimbo report - " + getDeviceName());
        intent.putExtra(Intent.EXTRA_TEXT, report);
        try {
            activity.startActivity(Intent.createChooser(intent, activity.getString(R.string.report_share)));
        } catch (Exception e) {
            copy(activity, report);
            Toast.makeText(activity, R.string.report_copied, Toast.LENGTH_SHORT).show();
        }
    }

    /** Asks how it goes (one press, no typing), then shows the report so the person reads it before sending. */
    public static void show(final Activity activity) {
        TvFocus.style(new AlertDialog.Builder(activity)
                .setTitle(R.string.report_topic_title)
                .setItems(R.array.report_topics, (dialog, which) -> showPreview(activity, TOPICS[which]))
                .show());
    }

    static boolean shouldAsk(boolean never, long lastAskedMs, long nowMs, long sessionSec) {
        return !never && sessionSec >= ASK_MIN_SESSION_SEC &&
                (nowMs < lastAskedMs || nowMs - lastAskedMs >= ASK_EVERY_MS);
    }

    static boolean shouldAskAfterBad(boolean never, long lastAskedMs, long nowMs) {
        return !never && (nowMs < lastAskedMs || nowMs - lastAskedMs >= ASK_BAD_EVERY_MS);
    }

    /** Whether a message that asks for a report about a bad stream can be shown now; if so, it counts as asked. */
    static boolean takeTurnAfterBadSession(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (!shouldAskAfterBad(prefs.getBoolean(ASK_NEVER_KEY, false), prefs.getLong(ASK_LAST_KEY, 0), now)) {
            return false;
        }
        prefs.edit().putLong(ASK_LAST_KEY, now).apply();
        return true;
    }

    /** The report about stutter, to read before sending it. */
    static void showStutter(Activity activity) {
        showPreview(activity, "stutter");
    }

    /** Back from a stream: offers to send a report, at most once every two weeks. True if it asked. */
    public static boolean maybeAskAfterSession(final Activity activity, long sessionSec) {
        final SharedPreferences prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        if (!ReportSender.canUpload() ||
                !shouldAsk(prefs.getBoolean(ASK_NEVER_KEY, false), prefs.getLong(ASK_LAST_KEY, 0), now, sessionSec)) {
            return false;
        }
        prefs.edit().putLong(ASK_LAST_KEY, now).apply();
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.report_ask_title)
                .setMessage(R.string.report_ask_message)
                .setPositiveButton(R.string.report_ask_yes, (d, w) -> show(activity))
                .setNegativeButton(R.string.session_advice_later, null)
                .setNeutralButton(R.string.session_advice_never, (d, w) ->
                        prefs.edit().putBoolean(ASK_NEVER_KEY, true).apply())
                .show();
        // A stray touch when leaving the stream must not close it unread
        dialog.setCanceledOnTouchOutside(false);
        TvFocus.style(dialog);
        return true;
    }

    private static void showPreview(final Activity activity, final String topic) {
        final boolean bug = !"good".equals(topic);
        final String template = bug ? TEMPLATE_BUG : TEMPLATE_DEVICE;
        final String report = "Topic: " + topic + "\n" + build(activity, bug);

        int pad = (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 16,
                activity.getResources().getDisplayMetrics());
        TextView text = new TextView(activity);
        text.setText(activity.getString(R.string.report_preview_intro) + "\n\n" + report);
        text.setTypeface(Typeface.MONOSPACE);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        // A selectable TextView grabs the D-pad and never lets it reach the buttons on a TV.
        // The Copy option covers the same need, so the text is plain and the scroll takes focus instead.
        text.setTextIsSelectable(false);
        text.setFocusable(false);
        text.setPadding(pad, pad / 2, pad, pad / 2);
        ScrollView scroll = new ScrollView(activity);
        scroll.setFocusable(true);
        scroll.addView(text);

        AlertDialog.Builder builder = new AlertDialog.Builder(activity)
                .setTitle(R.string.title_device_report)
                .setView(scroll)
                .setNegativeButton(R.string.report_more, (d, w) -> showMore(activity, template, report));
        if (ReportSender.canUpload()) {
            builder.setPositiveButton(R.string.report_upload, (d, w) ->
                    ReportSender.upload(activity, topic, report, code ->
                            buildIssueUrl(activity, template, "Report code: " + code, true)));
            builder.setNeutralButton(R.string.report_qr_offline, (d, w) -> ReportSender.showTextQr(activity, report));
        } else {
            builder.setPositiveButton(R.string.report_qr_offline, (d, w) -> ReportSender.showTextQr(activity, report));
        }
        AlertDialog dialog = builder.create();
        dialog.setOnShowListener(d -> {
            // Start on "Send" so the remote or gamepad can send right away
            Button send = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (send != null) {
                send.setFocusable(true);
                send.requestFocus();
            }
        });
        dialog.show();
        TvFocus.style(dialog);
    }

    /** The old ways, still useful on a phone: GitHub, share to another app, copy. */
    private static void showMore(final Activity activity, final String template, final String report) {
        String[] choices = {
                activity.getString(R.string.report_open_github),
                activity.getString(R.string.report_share),
                activity.getString(R.string.report_copy)
        };
        TvFocus.style(new AlertDialog.Builder(activity)
                .setItems(choices, (d, which) -> {
                    if (which == 0) {
                        openIssue(activity, template, report);
                    } else if (which == 1) {
                        share(activity, report);
                    } else {
                        copy(activity, report);
                        Toast.makeText(activity, R.string.report_copied, Toast.LENGTH_SHORT).show();
                    }
                })
                .show());
    }
}
