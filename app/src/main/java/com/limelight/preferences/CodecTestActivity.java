package com.limelight.preferences;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaCodecInfo;
import android.os.Build;
import android.os.Bundle;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.video.MediaCodecHelper;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * One-minute test of H.264, HEVC and AV1 on this device ({@link CodecBenchmark}). Shows the
 * measurements and, only if it is worth it, offers to change to the codec that worked best. Changes
 * nothing by itself.
 */
public class CodecTestActivity extends AppCompatActivity implements SurfaceHolder.Callback {
    public static final String EXTRA_CODEC = "codec"; // video_format_values
    private static final String PREFS = "codec_test";
    private static final String LAST_KEY = "last";
    private static final long LABEL_MS = 1500;

    private View panel;
    private TextView title, message, details;
    private Button action, close;
    private Surface surface;
    private Thread worker;
    private volatile boolean stop;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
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
        close = findViewById(R.id.codec_test_close);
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

    private static int testFps(PreferenceConfiguration config) {
        return Math.max(30, Math.min(CodecBenchmark.MAX_FPS, Math.round(config.fps)));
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

    private void start() {
        final Surface target = surface;
        if (target == null || worker != null) {
            return;
        }
        final PreferenceConfiguration config = PreferenceConfiguration.readPreferences(this);
        final int fps = testFps(config);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                target.setFrameRate(fps, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
            } catch (Exception ignored) {
            }
        }
        action.setVisibility(View.GONE);
        close.setVisibility(View.GONE);
        message.setVisibility(View.GONE);
        details.setVisibility(View.GONE);

        worker = new Thread(() -> {
            List<CodecBenchmark.Result> results = new ArrayList<>();
            CodecBenchmark.Codec[] codecs = CodecBenchmark.Codec.values();
            try {
                for (int i = 0; i < codecs.length && !stop; i++) {
                    final String label = getString(R.string.codec_test_running, i + 1, codecs.length, codecs[i].label);
                    runOnUiThread(() -> {
                        title.setText(label);
                        panel.setVisibility(View.VISIBLE);
                    });
                    Thread.sleep(LABEL_MS);
                    // Nothing over the video while it measures: drawing on top adds latency
                    runOnUiThread(() -> panel.setVisibility(View.GONE));
                    results.add(CodecBenchmark.run(this, codecs[i], target, fps,
                            config.enableUltraLowLatency, config.mtkCodec2GameMode, () -> stop));
                }
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                LimeLog.warning("CodecTest: " + t);
            }
            if (!stop) {
                save(getApplicationContext(), fps, results, config);
                runOnUiThread(() -> show(results, config, fps));
            }
        }, "CodecTest");
        worker.start();
    }

    private void show(List<CodecBenchmark.Result> results, PreferenceConfiguration config, int fps) {
        if (isFinishing()) {
            return;
        }
        CodecBenchmark.Result best = CodecBenchmark.best(results);
        CodecBenchmark.Codec inUse = codecInUse(config);
        CodecBenchmark.Advice advice = CodecBenchmark.advice(results, inUse);
        boolean keep = advice == CodecBenchmark.Advice.KEEP;
        StringBuilder sb = new StringBuilder();
        for (CodecBenchmark.Result r : results) {
            if (sb.length() > 0) {
                sb.append('\n');
            }
            if (!r.supported) {
                sb.append(getString(R.string.codec_test_row_none, r.codec.label));
            } else if (r.failed) {
                sb.append(getString(R.string.codec_test_row_failed, r.codec.label));
            } else {
                sb.append(getString(R.string.codec_test_row, r.codec.label, number(r.avgMs), number(r.p95Ms),
                        r.shownFps > 0 ? number(r.shownFps) : "?", number(r.lostPercent())));
            }
        }
        details.setText(sb);
        details.setVisibility(View.VISIBLE);

        StringBuilder text = new StringBuilder();
        if (best == null) {
            title.setText(R.string.codec_test_none_title);
            text.append(getString(R.string.codec_test_none));
        } else {
            if (keep && best.lostPercent() <= CodecBenchmark.MAX_LOST_PERCENT) {
                title.setText(getString(R.string.codec_test_keep_title, inUse.label));
            } else {
                title.setText(getString(R.string.codec_test_best, best.codec.label));
            }
            if (!keep) {
                text.append(reason(advice, find(results, inUse), best, inUse)).append("\n\n");
            }
            text.append(getString(best.lostPercent() > CodecBenchmark.MAX_LOST_PERCENT
                    ? R.string.codec_test_none_keeps_up : R.string.codec_test_explain, fps));
            if (!keep && best.codec == CodecBenchmark.Codec.AV1) {
                text.append(' ').append(getString(R.string.codec_test_av1_pc));
            }
            if (config.height > CodecBenchmark.HEIGHT || config.width > CodecBenchmark.WIDTH) {
                text.append(' ').append(getString(R.string.codec_test_resolution));
            }
        }
        message.setText(text);
        message.setVisibility(View.VISIBLE);

        if (best != null && keep) {
            action.setText(R.string.codec_test_keep);
            action.setOnClickListener(v -> finish());
            action.setVisibility(View.VISIBLE);
        } else if (best != null) {
            action.setText(getString(R.string.codec_test_use, best.codec.label));
            action.setOnClickListener(v -> {
                setResult(RESULT_OK, new Intent().putExtra(EXTRA_CODEC, best.codec.prefValue));
                finish();
            });
            action.setVisibility(View.VISIBLE);
        }
        close.setText(R.string.codec_test_keep);
        close.setVisibility(best != null && keep ? View.GONE : View.VISIBLE);
        panel.setVisibility(View.VISIBLE);
        (best != null ? action : close).requestFocus();
    }

    private static CodecBenchmark.Result find(List<CodecBenchmark.Result> results, CodecBenchmark.Codec codec) {
        for (CodecBenchmark.Result r : results) {
            if (r.codec == codec) {
                return r;
            }
        }
        return null;
    }

    /** Why changing is worth it, compared with the codec in use. */
    private String reason(CodecBenchmark.Advice advice, CodecBenchmark.Result current,
                          CodecBenchmark.Result best, CodecBenchmark.Codec inUse) {
        switch (advice) {
            case LOSES_FRAMES:
                return getString(R.string.codec_test_why_loses, inUse.label, number(current.lostPercent()));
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

    private static String number(float v) {
        return String.format(Locale.getDefault(), v >= 100 ? "%.0f" : "%.1f", v);
    }

    // ---- For "Send a report" ----

    private static void save(Context context, int fps, List<CodecBenchmark.Result> results,
                             PreferenceConfiguration config) {
        StringBuilder sb = new StringBuilder("- ")
                .append(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()))
                .append(", 1080p at ").append(fps).append(" fps\n");
        for (CodecBenchmark.Result r : results) {
            sb.append("- ").append(r.toLine()).append('\n');
        }
        CodecBenchmark.Codec inUse = codecInUse(config);
        sb.append("- In use: ").append(inUse.label)
                .append(config.videoFormat == PreferenceConfiguration.FormatOption.AUTO ? " (automatic)" : "")
                .append(", advice: ").append(CodecBenchmark.advice(results, inUse)).append('\n');
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        prefs.edit().putString(LAST_KEY, sb.toString()).apply();
    }

    /** The last test, in English, or "" if it was never run. Only numbers and decoder names. */
    public static String lastResult(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(LAST_KEY, "");
    }
}
