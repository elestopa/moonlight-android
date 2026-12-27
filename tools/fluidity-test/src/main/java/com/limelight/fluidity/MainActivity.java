package com.limelight.fluidity;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Display;
import android.view.Gravity;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileWriter;
import java.util.Arrays;
import java.util.Locale;

/** Prototype: finds out whether this device tells when a frame was really on screen. */
public class MainActivity extends Activity implements SurfaceHolder.Callback {
    private static final int MAX_FPS = 120;

    private View panel;
    private TextView text, label;
    private Button start, copy;
    private Surface surface;
    private int width, height;
    private Thread worker;
    private volatile Runner runner;
    private volatile boolean stop;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        SurfaceView video = new SurfaceView(this);
        video.getHolder().addCallback(this);

        text = new TextView(this);
        text.setTextColor(Color.WHITE);
        text.setTextIsSelectable(!isTv()); // It would take the focus from the buttons
        text.setText(R.string.intro);
        start = new Button(this);
        start.setText(R.string.start);
        start.setEnabled(false);
        start.setOnClickListener(v -> start());
        copy = new Button(this);
        copy.setText(R.string.copy);
        copy.setVisibility(View.GONE);
        copy.setOnClickListener(v -> ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE))
                .setPrimaryClip(ClipData.newPlainText("Lunimbo", text.getText().toString())));

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(24 * getResources().getDisplayMetrics().density);
        column.setPadding(pad, pad, pad, pad);
        LinearLayout buttons = new LinearLayout(this);
        buttons.addView(start);
        buttons.addView(copy);
        column.addView(buttons);
        column.addView(text);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xE0101218);
        scroll.addView(column);
        panel = scroll;

        FrameLayout root = new FrameLayout(this);
        root.addView(video);
        root.addView(panel, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        label = new TextView(this);
        label.setTextColor(Color.WHITE);
        label.setTextSize(28);
        label.setVisibility(View.GONE);
        root.addView(label, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.CENTER_HORIZONTAL));
        setContentView(root);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) {
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {}

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int w, int h) {
        surface = holder.getSurface();
        width = w;
        height = h;
        if (worker == null) {
            // A TV may go black while it changes, and Lunimbo leaves it as it is if it suits the stream
            if (!isTv()) {
                requestFrameRate(surface, targetHz());
            }
            start.setEnabled(true);
            start.requestFocus();
            // adb shell am start -n com.limelight.lunimbo.fluidity/com.limelight.fluidity.MainActivity --ez start true
            if (getIntent().getBooleanExtra("start", false)) {
                getIntent().removeExtra("start");
                start();
            }
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        surface = null;
        start.setEnabled(false);
        stop = true;
        Runner r = runner;
        if (r != null) {
            r.stop();
        }
        if (worker != null) {
            try {
                worker.join(3000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    /** The fastest rate of the current resolution, up to 120. */
    private float targetHz() {
        Display display = getWindowManager().getDefaultDisplay();
        Display.Mode now = display.getMode();
        float best = 0;
        for (Display.Mode m : display.getSupportedModes()) {
            if (m.getPhysicalWidth() == now.getPhysicalWidth() && m.getPhysicalHeight() == now.getPhysicalHeight()
                    && m.getRefreshRate() < MAX_FPS + 1) {
                best = Math.max(best, m.getRefreshRate());
            }
        }
        return best > 0 ? best : now.getRefreshRate();
    }

    /** As Game.surfaceCreated() */
    private static void requestFrameRate(Surface surface, float hz) {
        if (Build.VERSION.SDK_INT >= 31) {
            surface.setFrameRate(hz, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE, Surface.CHANGE_FRAME_RATE_ALWAYS);
        } else if (Build.VERSION.SDK_INT >= 30) {
            surface.setFrameRate(hz, Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE);
        }
    }

    private boolean isTv() {
        return getPackageManager().hasSystemFeature(PackageManager.FEATURE_LEANBACK)
                || getPackageManager().hasSystemFeature("amazon.hardware.fire_tv");
    }

    /** Also for reading it from a PC: adb logcat -d -s Fluidity, or the file. */
    private void keep(String report) {
        for (String line : report.split("\n")) {
            Log.i("Fluidity", line);
        }
        try (FileWriter out = new FileWriter(new File(getExternalFilesDir(null), "resultado.txt"))) {
            out.write(report);
        } catch (Exception e) {
            Log.w("Fluidity", "No se pudo guardar: " + e);
        }
    }

    private void start() {
        final Surface target = surface;
        if (target == null || worker != null) {
            return;
        }
        stop = false;
        // Nothing over the picture while it measures: drawing on top changes the timings
        panel.setVisibility(View.GONE);
        worker = new Thread(() -> {
            String report;
            try {
                report = measure(target);
            } catch (Throwable t) {
                report = "Ha fallado: " + t;
            }
            final String shown = report;
            keep(report);
            runOnUiThread(() -> {
                worker = null;
                text.setText(shown);
                panel.setVisibility(View.VISIBLE);
                start.setText(R.string.again);
                start.setEnabled(surface != null);
                copy.setVisibility(View.VISIBLE);
            });
        }, "Fluidity");
        worker.setPriority(Thread.MAX_PRIORITY);
        worker.start();
    }

    /** Its name for a moment, and out of the way before measuring. */
    private void announce(String name) throws InterruptedException {
        runOnUiThread(() -> {
            label.setText(name);
            label.setVisibility(View.VISIBLE);
        });
        Thread.sleep(1200);
        runOnUiThread(() -> label.setVisibility(View.GONE));
        Thread.sleep(200);
    }

    private String measure(Surface target) throws InterruptedException {
        Thread.sleep(1000); // The screen may be changing its rate
        Display display = getWindowManager().getDefaultDisplay();
        float hz = display.getRefreshRate();
        StringBuilder sb = new StringBuilder(String.format(Locale.US, "Prueba 4 · %s · Android %s · %.2f Hz (pedidos %.0f) · %dx%d\n",
                Build.MODEL, Build.VERSION.RELEASE, hz, targetHz(), width, height));
        // On a 60 Hz screen, also 120 fps: the way some TVs are used, for less delay
        double[] rates = hz < 61 ? new double[]{hz, 2 * hz} : new double[]{hz};
        DecoderTimes[] times = new DecoderTimes[rates.length];
        for (int i = 0; i < rates.length && !stop; i++) {
            announce(getString(R.string.decoder, Math.round(rates[i])));
            boolean large = display.getMode().getPhysicalWidth() >= 2400 && rates[i] <= hz;
            times[i] = DecoderTimes.measure(this, target, large, rates[i]);
            sb.append(describe(times[i], large, rates[i]));
        }
        for (int round = 1; round <= 2; round++) {
            for (int i = 0; i < rates.length; i++) {
                if (times[i] == null && i > 0) {
                    continue; // The decoder can't: that rate is no use here
                }
                boolean realtek = times[i] != null && times[i].decoder.toLowerCase(Locale.ROOT).contains("realtek")
                        || times[i] != null && times[i].decoder.toLowerCase(Locale.ROOT).contains("rtk");
                // A new OpenGL surface each time, so that no round starts with the frames of another
                Runner r = new Runner(target, width, height, hz, rates[i], display.getAppVsyncOffsetNanos(),
                        times[i] != null ? times[i].ns : new long[]{0}, isTv(), realtek);
                runner = r;
                try {
                    if (stop) {
                        return sb.append("Interrumpida.").toString();
                    }
                    r.open();
                    if ((r.support & (FrameTimestamps.PRESENT | FrameTimestamps.LATCH)) == 0) {
                        return sb.append("Este aparato no da la hora en pantalla (").append(r.support).append(").").toString();
                    }
                    sb.append(String.format(Locale.US, "\nVuelta %d, %.0f fps (búferes %s, hora %s)\n", round, rates[i],
                            r.buffersError == 0 ? "ok" : "error " + r.buffersError,
                            (r.support & FrameTimestamps.PRESENT) != 0 ? "en pantalla" : "de composición, sin la pantalla"));
                    for (Runner.Mode mode : Runner.Mode.values()) {
                        if (!r.allows(mode) || (mode == Runner.Mode.REFERENCE && i > 0)) {
                            continue;
                        }
                        announce(mode == Runner.Mode.REFERENCE ? mode.label
                                : String.format(Locale.US, "%s · %.0f fps", mode.label, rates[i]));
                        FrameLog.Result result = r.run(mode, 1);
                        if (result == null) {
                            return sb.append("Interrumpida.").toString();
                        }
                        sb.append(result.toLine()).append('\n');
                    }
                } finally {
                    r.close();
                    runner = null;
                }
            }
        }
        return sb.toString();
    }

    private static String describe(DecoderTimes times, boolean large, double fps) {
        String what = String.format(Locale.US, "HEVC %s a %.0f fps: ", large ? "1440p" : "1080p", fps);
        if (times == null) {
            return what + "no llega o ha fallado\n";
        }
        long[] sorted = times.ns.clone();
        Arrays.sort(sorted);
        return what + String.format(Locale.US, "p5 %.1f, mediana %.1f, p95 %.1f, máx %.1f ms (%s)\n",
                sorted[sorted.length / 20] / 1e6, sorted[sorted.length / 2] / 1e6,
                sorted[sorted.length * 19 / 20] / 1e6, sorted[sorted.length - 1] / 1e6, times.decoder);
    }
}
