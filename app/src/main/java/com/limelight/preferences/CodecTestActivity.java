package com.limelight.preferences;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaCodecInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.preference.PreferenceManager;

import com.google.android.material.button.MaterialButton;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.video.MediaCodecHelper;
import com.limelight.lunimbo.setup.DeviceSetup;
import com.limelight.lunimbo.setup.OptimizedPresets;
import com.limelight.lunimbo.setup.PrepareDialog;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.lunimbo.video.OutputModes;
import com.limelight.profiles.ProfilesManager;
import com.limelight.profiles.SettingsProfile;
import com.limelight.lunimbo.setup.DeviceClass;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Settings > Recommend settings > Measure this device: plays a test video in the codecs, resolution
 * and frame rates chosen by {@link DeviceAdvice}, then shows what was measured and what to change.
 * Changes nothing unless the user accepts. It writes the settings itself because it can also be
 * opened from the first start window.
 */
public class CodecTestActivity extends AppCompatActivity implements SurfaceHolder.Callback {
    private static final String PREFS = "codec_test";
    private static final String LAST_KEY = "last";
    private static final long LABEL_MS = 1500;
    private static final String TRY_4K = "try4k";

    private View panel;
    private TextView title, message, details;
    private Button action, extra, close;
    private Surface surface;
    private Thread worker;
    private volatile boolean stop;
    /** The output mode before measuring; 0 until then */
    private int originalMode;
    /** Only whether it takes 4K60, instead of the whole test */
    private boolean try4k;

    public static Intent intentFor4k(Context context) {
        return new Intent(context, CodecTestActivity.class).putExtra(TRY_4K, true);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        try4k = getIntent().getBooleanExtra(TRY_4K, false);
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_codec_test);
        hideSystemBars();
        MediaCodecHelper.initialize(this, GlPreferences.readPreferences(this).glRenderer);

        panel = findViewById(R.id.codec_test_panel);
        title = findViewById(R.id.codec_test_title);
        message = findViewById(R.id.codec_test_message);
        details = findViewById(R.id.codec_test_details);
        action = findViewById(R.id.codec_test_action);
        extra = findViewById(R.id.codec_test_extra);
        close = findViewById(R.id.codec_test_close);
        for (Button b : new Button[]{action, extra, close}) {
            // Not the look of the dialogs: on black, the dark text of a filled button would be lost
            if (b instanceof MaterialButton) {
                TvFocus.styleOwnLook((MaterialButton) b);
            }
        }
        SurfaceView video = findViewById(R.id.codec_test_surface);
        video.getHolder().addCallback(this);

        close.setOnClickListener(v -> finish());
        action.setOnClickListener(v -> start());
        action.setEnabled(false); // until the surface exists
    }

    /** Full screen, like a stream: the clock bar covered part of the video. */
    private void hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        WindowInsetsControllerCompat bars = WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        bars.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
        bars.hide(WindowInsetsCompat.Type.systemBars());
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        // Android may show the bars again after a dialog or another app
        if (hasFocus) {
            hideSystemBars();
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        surface = holder.getSurface();
        if (worker == null) {
            action.setEnabled(true);
            action.requestFocus();
            if (PrepareDialog.isMeasuring() && !try4k) {
                start(); // They already pressed the button of the whole preparation
            }
        } else if (stop && !isFinishing()) {
            // The surface went away in the middle of a test, e.g. when the output changed: nothing to show
            LimeLog.warning("CodecTest: surface lost while measuring");
            Toast.makeText(getApplicationContext(), R.string.codec_test_screen_changed, Toast.LENGTH_LONG).show();
            finish();
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surface = null;
        // The decoder must be released before the surface goes away
        stop = true;
        if (worker != null) {
            worker.interrupt();
            try {
                worker.join(3000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Left halfway (Home, a call): the measurements would not be valid
        if (worker != null && worker.isAlive()) {
            stop = true;
            finish();
        }
    }

    /**
     * The codec a stream would use with the current setting. In automatic, the usual choice of
     * MediaCodecDecoderRenderer: HEVC if its decoder is known to work well or for HDR, else H.264.
     */
    private static CodecBenchmark.Codec codecInUse(PreferenceConfiguration config) {
        switch (config.videoFormat) {
            case FORCE_AV1:
                return CodecBenchmark.Codec.AV1;
            case FORCE_HEVC:
                return CodecBenchmark.Codec.HEVC;
            case FORCE_H264:
                return CodecBenchmark.Codec.H264;
            default:
                MediaCodecInfo hevc = MediaCodecHelper.findProbableSafeDecoder(CodecBenchmark.Codec.HEVC.mime, -1);
                return hevc != null && (config.enableHdr || MediaCodecHelper.decoderIsWhitelistedForHevc(hevc))
                        ? CodecBenchmark.Codec.HEVC : CodecBenchmark.Codec.H264;
        }
    }

    private static DeviceAdvice.Device describe(Context context, PreferenceConfiguration config) {
        DeviceAdvice.Device d = new DeviceAdvice.Device();
        boolean realtekTv = DeviceClass.isTv(context) && PreferenceConfiguration.isRealtekSoc();
        d.width = config.width;
        d.height = config.height;
        d.fps = config.fps;
        d.codec = codecInUse(config);
        d.hdr = config.enableHdr;
        d.screenHz = PreferenceConfiguration.getMaxDisplayRefreshRate(context);
        d.tv = DeviceClass.isTv(context);
        if (d.tv) {
            // A box may give 120 Hz at 1080p and only 60 at 1440p or 4K
            float hz = OutputModes.maxHz(PreferenceConfiguration.outputModes(context), config.width, config.height);
            d.screenHz = hz > 0 ? hz : d.screenHz;
        }
        d.screenHas90 = PreferenceConfiguration.hasRefreshRate(context, 90);
        for (CodecBenchmark.Codec codec : CodecBenchmark.Codec.values()) {
            if (MediaCodecHelper.findProbableSafeDecoder(codec.mime, -1) != null) {
                d.decoders.add(codec);
            }
        }
        d.avoidAv1 = DeviceClass.isFireTv(context);
        d.avoidHevc1080 = realtekTv;
        d.offer120 = DeviceClass.isFireTv(context);
        return d;
    }

    private void start() {
        final Surface target = surface;
        if (target == null || worker != null) {
            return;
        }
        final PreferenceConfiguration config = PreferenceConfiguration.readPreferences(this);
        final DeviceAdvice.Device device = describe(this, config);
        final DeviceAdvice advisor = new DeviceAdvice(device);
        action.setVisibility(View.GONE);
        close.setVisibility(View.GONE);
        message.setVisibility(View.GONE);
        details.setVisibility(View.GONE);

        worker = new Thread(() -> {
            List<CodecBenchmark.Result> results = new ArrayList<>();
            try {
                DeviceAdvice.Step step;
                while (!stop && (step = try4k ? DeviceAdvice.nextFor4k(device, results) :
                        advisor.next(results)) != null) {
                    final String label = getString(R.string.codec_test_running, results.size() + 1,
                            step.codec.label, step.size.label, step.fps);
                    runOnUiThread(() -> {
                        title.setText(label);
                        panel.setVisibility(View.VISIBLE);
                    });
                    switchOutput(step);
                    setFrameRate(target, step.fps);
                    Thread.sleep(LABEL_MS);
                    // Nothing over the video while it measures: drawing on top adds latency
                    runOnUiThread(() -> panel.setVisibility(View.GONE));
                    ScreenRateMeter screen = new ScreenRateMeter();
                    screen.start();
                    CodecBenchmark.Result result = CodecBenchmark.run(this, step.codec, step.size, target,
                            step.fps, config.enableUltraLowLatency, config.mtkCodec2GameMode, () -> stop);
                    result.screenHz = screen.stop();
                    LimeLog.info("CodecTest: " + result.toLine());
                    results.add(result);
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                LimeLog.warning("CodecTest: " + t);
            }
            if (!stop && try4k) {
                boolean takes = DeviceAdvice.takes4k(device, results);
                save4k(getApplicationContext(), results, takes);
                runOnUiThread(() -> show4k(results, takes));
            } else if (!stop) {
                DeviceAdvice.Advice advice = advisor.decide(results);
                save(getApplicationContext(), results, config, advice);
                runOnUiThread(() -> show(results, config, device, advice));
            }
        }, "CodecTest");
        worker.start();
    }

    /** An HDMI output can take a few seconds to change */
    private static final long OUTPUT_SWITCH_MS = 5000, OUTPUT_SETTLE_MS = 1500;

    /**
     * On a TV or a box, above 60 fps, the mode a stream would play in (Game.prepareDisplayForRendering):
     * it may be a lower resolution than the one in use. At 60, back to the one it had.
     */
    private void switchOutput(DeviceAdvice.Step step) throws InterruptedException {
        List<OutputModes.Mode> modes = PreferenceConfiguration.outputModes(this);
        if (!DeviceClass.isTv(this) || modes.isEmpty()) {
            return;
        }
        int now = modes.get(0).id;
        if (originalMode == 0) {
            originalMode = now;
        }
        int wanted = originalMode;
        // For 4K60, 4K too: the output may be at 1080p until something asks for more
        if (step.fps > DeviceAdvice.BASE_FPS + 2 || try4k && step.size == CodecBenchmark.Size.P2160) {
            OutputModes.Mode fast = OutputModes.pick(modes, modes.get(0), step.size.width, step.size.height, step.fps);
            wanted = fast != null ? fast.id : now;
        }
        if (wanted == now) {
            return;
        }
        final int id = wanted;
        LimeLog.info("CodecTest: output mode " + now + " -> " + id);
        runOnUiThread(() -> {
            WindowManager.LayoutParams params = getWindow().getAttributes();
            params.preferredDisplayModeId = id;
            getWindow().setAttributes(params);
        });
        long end = SystemClock.uptimeMillis() + OUTPUT_SWITCH_MS;
        while (!stop && SystemClock.uptimeMillis() < end &&
                PreferenceConfiguration.outputModes(this).get(0).id != id) {
            Thread.sleep(100);
        }
        Thread.sleep(OUTPUT_SETTLE_MS);
    }

    /** Asks the screen for its rate the same way a stream does (Game.surfaceCreated). */
    private static void setFrameRate(Surface target, int fps) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                target.setFrameRate(fps, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE,
                        Surface.CHANGE_FRAME_RATE_ALWAYS);
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                target.setFrameRate(fps, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE);
            }
        } catch (Exception ignored) {
        }
    }

    private void show(List<CodecBenchmark.Result> results, PreferenceConfiguration config,
                      DeviceAdvice.Device device, DeviceAdvice.Advice advice) {
        if (isFinishing()) {
            return;
        }
        boolean preparing = PrepareDialog.isMeasuring();
        if (preparing && advice.verdict == DeviceAdvice.Verdict.KEEP && !advice.extra120 && advice.screenStayedAt <= 0) {
            finish(); // Nothing to decide here: on to the next step
            return;
        }
        showRows(results);

        List<String> text = new ArrayList<>();
        boolean change = advice.verdict == DeviceAdvice.Verdict.CHANGE;
        boolean worked = false;
        for (CodecBenchmark.Result r : results) {
            worked |= r.supported && !r.failed;
        }
        if (!worked) {
            title.setText(R.string.codec_test_none_title);
            text.add(getString(R.string.codec_test_none));
        } else {
            switch (advice.verdict) {
                case CHANGE:
                    title.setText(R.string.codec_test_change_title);
                    text.add(changes(config, advice));
                    String why = reasons(device, advice);
                    if (!why.isEmpty()) {
                        text.add(why);
                    }
                    text.add(getString(R.string.codec_test_change_still_bad));
                    break;
                case NOTHING_HOLDS:
                    title.setText(R.string.codec_test_nothing_holds_title);
                    text.add(getString(R.string.codec_test_nothing_holds));
                    break;
                case NOT_MEASURABLE:
                    title.setText(R.string.codec_test_keep_title);
                    text.add(getString(R.string.codec_test_not_measurable, device.codec.label));
                    break;
                default:
                    title.setText(R.string.codec_test_keep_title);
                    // Not when the screen fell short: then the device may well be the cause
                    if (advice.screenStayedAt <= 0) {
                        text.add(getString(R.string.codec_test_keep_still_bad));
                    }
                    break;
            }
            String about120 = answer120(advice);
            if (!about120.isEmpty()) {
                text.add(about120);
            }
            if (advice.screenStayedAt > 0) {
                text.add(advice.goodFps > DeviceAdvice.BASE_FPS && advice.goodFps < advice.screenTestedFps ?
                        getString(R.string.codec_test_screen_other, advice.screenTestedFps,
                                advice.screenStayedAt, Math.round(device.screenHz), advice.goodFps) :
                        getString(R.string.codec_test_screen_lower, advice.screenTestedFps,
                                advice.screenStayedAt, Math.round(device.screenHz)));
            }
            if (advice.extra120) {
                text.add(getString(R.string.codec_test_extra_120_info));
                if (Math.min(config.width, config.height) > 1080) {
                    text.add(getString(R.string.codec_test_extra_120_lower));
                }
            }
            text.add(getString(R.string.codec_test_explain));
        }
        message.setText(TextUtils.join("\n\n", text));
        message.setVisibility(View.VISIBLE);

        if (change) {
            action.setText(R.string.codec_test_use);
            action.setOnClickListener(v -> finishWith(newValues(advice)));
            action.setVisibility(View.VISIBLE);
        }
        if (advice.extra120) {
            extra.setOnClickListener(v -> finishWith(values120()));
            extra.setVisibility(View.VISIBLE);
        }
        close.setText(preparing && !change && !advice.extra120 ? R.string.prepare_next : R.string.codec_test_keep);
        close.setVisibility(View.VISIBLE);
        panel.setVisibility(View.VISIBLE);
        (change ? action : close).requestFocus();
    }

    private void showRows(List<CodecBenchmark.Result> results) {
        StringBuilder rows = new StringBuilder();
        for (CodecBenchmark.Result r : results) {
            if (rows.length() > 0) {
                rows.append('\n');
            }
            if (!r.supported || r.failed) {
                rows.append(getString(R.string.codec_test_row_failed, r.codec.label, r.size.label, r.fps));
            } else if (r.holds()) {
                rows.append(getString(R.string.codec_test_row_ok, r.codec.label, r.size.label, r.fps, number(r.avgMs)));
            } else if (r.decodesAll()) {
                rows.append(getString(R.string.codec_test_row_slow, r.codec.label, r.size.label, r.fps, number(r.avgMs)));
            } else {
                rows.append(getString(R.string.codec_test_row_short, r.codec.label, r.size.label, r.fps,
                        r.decodedFps > 0 ? number(r.decodedFps) : "?", number(r.lostPercent())));
            }
        }
        details.setText(rows);
        details.setVisibility(rows.length() > 0 ? View.VISIBLE : View.GONE);
    }

    private void show4k(List<CodecBenchmark.Result> results, boolean takes) {
        if (isFinishing()) {
            return;
        }
        showRows(results);
        title.setText(takes ? R.string.codec_test_4k_yes_title : R.string.codec_test_4k_no_title);
        message.setText(getString(takes ? R.string.codec_test_4k_yes : R.string.codec_test_4k_no) + "\n\n" +
                getString(R.string.codec_test_explain));
        message.setVisibility(View.VISIBLE);
        if (takes) {
            action.setText(R.string.codec_test_4k_use);
            action.setOnClickListener(v -> finishWith(values4k()));
            action.setVisibility(View.VISIBLE);
        }
        close.setText(R.string.codec_test_keep);
        close.setVisibility(View.VISIBLE);
        panel.setVisibility(View.VISIBLE);
        (takes ? action : close).requestFocus();
    }

    private static Map<String, Object> values4k() {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put(PreferenceConfiguration.RESOLUTION_PREF_STRING, PreferenceConfiguration.RES_4K);
        values.put(PreferenceConfiguration.FPS_PREF_STRING, "60");
        values.put(PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING, OptimizedPresets.HEVC);
        return values;
    }

    /** "now -> recommended", one line per setting that changes. */
    private String changes(PreferenceConfiguration config, DeviceAdvice.Advice advice) {
        StringBuilder sb = new StringBuilder();
        if (advice.lower1080) {
            sb.append(getString(R.string.codec_test_change, getString(R.string.title_resolution_list),
                    DeviceSetup.resolutionLabel(config.width + "x" + config.height),
                    CodecBenchmark.Size.P1080.label)).append('\n');
        }
        if (advice.fps != 0) {
            sb.append(getString(R.string.codec_test_change, getString(R.string.title_fps_list),
                    config.fps == Math.round(config.fps) ? Integer.toString(Math.round(config.fps)) : number(config.fps),
                    Integer.toString(advice.fps))).append('\n');
        }
        if (advice.codec != null) {
            sb.append(getString(R.string.codec_test_change, getString(R.string.title_video_format),
                    codecInUse(config).label, advice.codec.label)).append('\n');
        }
        if (advice.lower1080 || advice.fps != 0) {
            sb.append(getString(bitrateIsManual(this) ? R.string.codec_test_bitrate_manual :
                    R.string.codec_test_bitrate_auto));
        }
        return sb.toString().trim();
    }

    /** "120 fps on this device? Yes/no" and why; empty if it wasn't tried. */
    private String answer120(DeviceAdvice.Advice advice) {
        CodecBenchmark.Result fast = advice.at120, slow = advice.at60;
        if (fast == null) {
            return "";
        }
        int hz = Math.round(fast.screenHz);
        switch (advice.answer120) {
            case YES:
                return getString(R.string.codec_test_120_yes, fast.size.label);
            case LESS_DELAY:
                return getString(R.string.codec_test_120_less_delay, fast.size.label, hz,
                        number(fast.screenMs), number(slow.screenMs));
            case NO_GAIN:
                return getString(R.string.codec_test_120_no_gain, hz);
            case MORE_DELAY:
                if (advice.delayInDecoder) {
                    return getString(R.string.codec_test_120_more_decoding, fast.codec.label, fast.size.label,
                            number(fast.avgMs), number(slow.avgMs));
                }
                return getString(R.string.codec_test_120_more_delay, fast.size.label,
                        number(fast.screenMs), number(slow.screenMs));
            case TOO_MUCH:
                return getString(R.string.codec_test_120_too_much, fast.size.label);
            default:
                return getString(R.string.codec_test_120_unknown);
        }
    }

    private String reasons(DeviceAdvice.Device device, DeviceAdvice.Advice advice) {
        List<String> why = new ArrayList<>();
        if (advice.lower1080) {
            why.add(getString(R.string.codec_test_why_resolution));
        } else if (advice.fps > device.fps) {
            why.add(getString(R.string.codec_test_why_more_fps, advice.fps));
        } else if (advice.fps != 0 && advice.answer120 != DeviceAdvice.Answer120.MORE_DELAY) {
            why.add(getString(advice.screenIsTheLimit ? R.string.codec_test_why_less_fps_screen :
                    R.string.codec_test_why_less_fps, new DeviceAdvice(device).currentRate()));
        }
        if (advice.codec != null && !advice.lower1080) {
            CodecBenchmark.Result best = CodecBenchmark.best(advice.results);
            CodecBenchmark.Result current = DeviceAdvice.find(advice.results, device.codec, best.size, best.fps);
            why.add(codecReason(advice.codecReason, current, best, device.codec));
        }
        if (advice.codec == CodecBenchmark.Codec.AV1) {
            why.add(getString(R.string.codec_test_av1_pc));
        }
        return TextUtils.join(" ", why);
    }

    /** Why changing codec is worth it, compared with the one in use. */
    private String codecReason(CodecBenchmark.Advice advice, CodecBenchmark.Result current,
                               CodecBenchmark.Result best, CodecBenchmark.Codec inUse) {
        switch (advice) {
            case LOSES_FRAMES:
                return getString(R.string.codec_test_why_loses, inUse.label, best.size.label, best.fps);
            case FEWER_FPS:
                return getString(R.string.codec_test_why_fps, inUse.label, number(current.shownFps),
                        best.codec.label, number(best.shownFps));
            case SLOWER:
                return getString(R.string.codec_test_why_slower, inUse.label, number(current.avgMs - best.avgMs),
                        best.codec.label);
            default:
                return getString(R.string.codec_test_why_not_working, inUse.label);
        }
    }

    // ---- Applying ----

    private static Map<String, Object> newValues(DeviceAdvice.Advice advice) {
        Map<String, Object> values = new LinkedHashMap<>();
        if (advice.lower1080) {
            values.put(PreferenceConfiguration.RESOLUTION_PREF_STRING, OptimizedPresets.RES_1080P);
        }
        if (advice.fps != 0) {
            values.put(PreferenceConfiguration.FPS_PREF_STRING, Integer.toString(advice.fps));
        }
        if (advice.codec != null) {
            values.put(PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING, advice.codec.prefValue);
        }
        return values;
    }

    private Map<String, Object> values120() {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put(PreferenceConfiguration.RESOLUTION_PREF_STRING, OptimizedPresets.RES_1080P);
        values.put(PreferenceConfiguration.FPS_PREF_STRING, "120");
        values.put(PreferenceConfiguration.VIDEO_FORMAT_PREF_STRING, OptimizedPresets.HEVC);
        values.put(PreferenceConfiguration.FRAME_PACING_PREF_STRING, OptimizedPresets.PACING_LATENCY);
        if (PreferenceConfiguration.getMaxDisplayRefreshRate(this) < 118) {
            // Without this, Settings goes back to 60 on a 60 Hz screen
            values.put(PreferenceConfiguration.UNLOCK_FPS_STRING, true);
        }
        return values;
    }

    private void finishWith(Map<String, Object> values) {
        apply(this, values);
        Toast.makeText(this, R.string.codec_test_applied, Toast.LENGTH_LONG).show();
        setResult(RESULT_OK);
        finish();
    }

    /** Whether the user chose a bitrate, instead of the automatic one for the resolution and frame rate. */
    private static boolean bitrateIsManual(Context context) {
        SharedPreferences prefs = ProfilesManager.getInstance().getOverlayingSharedPreferences(context);
        // Settings stores the automatic value when the resolution or the frame rate is changed there
        return prefs.contains(PreferenceConfiguration.BITRATE_PREF_STRING) &&
                prefs.getInt(PreferenceConfiguration.BITRATE_PREF_STRING, 0) !=
                        PreferenceConfiguration.getDefaultBitrate(context);
    }

    /**
     * Writes the values in the normal settings and, where the active profile has its own (they win
     * over the normal ones), in the profile too. An automatic bitrate keeps being automatic. A null
     * value unsets it.
     */
    public static void apply(Context context, Map<String, ?> values) {
        boolean keepBitrate = values.containsKey(PreferenceConfiguration.BITRATE_PREF_STRING) || bitrateIsManual(context);
        SharedPreferences.Editor ed = PreferenceManager.getDefaultSharedPreferences(context).edit();
        for (Map.Entry<String, ?> e : values.entrySet()) {
            if (e.getValue() == null) {
                ed.remove(e.getKey());
            } else if (PreferenceConfiguration.FRAME_PACING_PREF_STRING.equals(e.getKey())) {
                PreferenceConfiguration.putFramePacing(ed, (String) e.getValue());
            } else if (e.getValue() instanceof Boolean) {
                ed.putBoolean(e.getKey(), (Boolean) e.getValue());
            } else if (e.getValue() instanceof Integer) {
                ed.putInt(e.getKey(), (Integer) e.getValue());
            } else {
                ed.putString(e.getKey(), (String) e.getValue());
            }
        }
        if (!keepBitrate) {
            ed.remove(PreferenceConfiguration.BITRATE_PREF_STRING);
        }
        // commit(): Settings reloads right after and must read the new values
        ed.commit();

        ProfilesManager pm = ProfilesManager.getInstance();
        SettingsProfile active = pm.getActive();
        if (active != null && active.getOptions() != null) {
            Map<String, Object> options = new LinkedHashMap<>(active.getOptions());
            for (Map.Entry<String, ?> e : values.entrySet()) {
                if (e.getValue() == null) {
                    options.remove(e.getKey());
                } else if (options.containsKey(e.getKey())) {
                    options.put(e.getKey(), e.getValue());
                }
            }
            if (!keepBitrate) {
                options.remove(PreferenceConfiguration.BITRATE_PREF_STRING);
            }
            if (!options.equals(active.getOptions())) {
                active.setOptions(options);
                active.setModifiedUtc(System.currentTimeMillis());
                pm.update(active);
            }
        }
        LimeLog.info("CodecTest: applied " + values);
    }

    private static String number(float v) {
        return String.format(Locale.getDefault(), v >= 100 ? "%.0f" : "%.1f", v);
    }

    // ---- For "Send a report" ----

    private static void save(Context context, List<CodecBenchmark.Result> results,
                             PreferenceConfiguration config, DeviceAdvice.Advice advice) {
        StringBuilder sb = new StringBuilder("- ")
                .append(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date())).append('\n');
        for (CodecBenchmark.Result r : results) {
            sb.append("- ").append(r.toLine()).append('\n');
        }
        sb.append("- In use: ").append(config.width).append('x').append(config.height)
                .append(String.format(Locale.US, " @ %.0f fps, ", config.fps)).append(codecInUse(config).label)
                .append(config.videoFormat == PreferenceConfiguration.FormatOption.AUTO ? " (automatic)" : "")
                .append(". Advice: ").append(advice.verdict);
        if (advice.verdict == DeviceAdvice.Verdict.CHANGE) {
            sb.append(' ').append(newValues(advice));
        }
        if (advice.screenStayedAt > 0) {
            sb.append(", the screen stayed at ").append(advice.screenStayedAt).append(" Hz");
        }
        if (advice.at120 != null) {
            sb.append(". 120 fps: ").append(advice.answer120);
        }
        sb.append('\n');
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit().putString(LAST_KEY, sb.toString()).apply();
    }

    private static void save4k(Context context, List<CodecBenchmark.Result> results, boolean takes) {
        StringBuilder sb = new StringBuilder("- ")
                .append(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date())).append(", only 4K60\n");
        for (CodecBenchmark.Result r : results) {
            sb.append("- ").append(r.toLine()).append('\n');
        }
        sb.append("- Takes 4K60: ").append(takes).append('\n');
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(LAST_KEY, sb.toString()).apply();
    }

    /** The last test, in English, or "" if it was never run. Only numbers and decoder names. */
    public static String lastResult(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(LAST_KEY, "");
    }
}
