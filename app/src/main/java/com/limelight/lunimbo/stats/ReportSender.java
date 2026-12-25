package com.limelight.lunimbo.stats;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;
import com.limelight.BuildConfig;
import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.lunimbo.ui.TvFocus;
import com.limelight.lunimbo.setup.DeviceClass;
import com.limelight.utils.HelpLauncher;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Sends a report from any device, a TV included, without typing or signing in anywhere:
 * <ul>
 * <li>Send: the text goes to Diana's own receiver (stats-server/, the one of the anonymous stats),
 *     which is not public (reading needs the developer's token) and deletes it after 90 days. The app shows a short
 *     code to mention it later.</li>
 * <li>QR without internet: the report text itself goes into one or more QR codes. Nothing leaves
 *     the TV: the phone camera reads the text and it can be pasted anywhere.</li>
 * </ul>
 * Only runs when the person presses the button, after seeing the whole text. The report holds no
 * personal data (see {@link DeviceReport} and {@link CrashLog#sanitize}).
 */
public final class ReportSender {
    private ReportSender() {}

    private static final int SCHEMA = 1;
    /** The receiver refuses longer texts. */
    static final int MAX_CHARS = 20000;
    // Byte mode at error correction L holds 2953 bytes in the largest QR, but such a QR is too
    // dense for a phone across the room. About 1100 bytes per code still reads well from a sofa.
    private static final int QR_CHUNK_BYTES = 1100;

    /** False in builds without a receiver (DIANA_STATS_URL): only the QR and sharing work there. */
    public static boolean canUpload() {
        return AnonymousStats.isAvailable();
    }

    /** STATS_URL ends in /v1/session; reports go next to it. */
    static String reportUrl(String statsUrl) {
        int i = statsUrl.lastIndexOf("/v1/session");
        return (i >= 0 ? statsUrl.substring(0, i) : statsUrl.replaceAll("/+$", "")) + "/v1/report";
    }

    static String fit(String report) {
        String cut = "\n[cut]";
        return report.length() <= MAX_CHARS ? report : report.substring(0, MAX_CHARS - cut.length()) + cut;
    }

    /**
     * @param issueUrl makes the GitHub link for a report code, for people who want to add something
     */
    static void upload(final Activity activity, final String topic, final String report,
                       final IssueLink issueUrl) {
        final AlertDialog waiting = new AlertDialog.Builder(activity)
                .setMessage(R.string.report_uploading)
                .setCancelable(true)
                .create();
        waiting.show();
        TvFocus.style(waiting);

        new Thread(() -> {
            String code = null;
            try {
                String model = Build.MODEL == null || Build.MODEL.trim().isEmpty() ? "unknown" : Build.MODEL.trim();
                JSONObject body = new JSONObject()
                        .put("schema", SCHEMA)
                        .put("app_build", BuildConfig.DIANA_BUILD)
                        .put("topic", topic)
                        .put("model", model.length() > 64 ? model.substring(0, 64) : model)
                        .put("device_type", AnonymousStats.deviceType(activity))
                        .put("tester", AnonymousStats.isTester(activity))
                        .put("text", fit(report));
                OkHttpClient client = new OkHttpClient.Builder()
                        .connectTimeout(10, TimeUnit.SECONDS)
                        .readTimeout(15, TimeUnit.SECONDS)
                        .build();
                Request request = new Request.Builder()
                        .url(reportUrl(BuildConfig.STATS_URL))
                        .post(RequestBody.create(MediaType.parse("application/json"),
                                body.toString().getBytes(StandardCharsets.UTF_8)))
                        .build();
                try (Response response = client.newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        code = new JSONObject(response.body().string()).getString("code");
                    } else {
                        LimeLog.warning("ReportSender: upload answered HTTP " + response.code());
                    }
                }
            } catch (Exception e) {
                LimeLog.warning("ReportSender: upload failed: " + e);
            }
            final String result = code;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                try {
                    waiting.dismiss();
                } catch (Exception ignored) {}
                if (result != null) {
                    showSent(activity, result, issueUrl.forCode(result));
                } else {
                    // No internet or the receiver is down: the QR without internet always works
                    TvFocus.style(new AlertDialog.Builder(activity)
                            .setMessage(R.string.report_upload_failed)
                            .setPositiveButton(R.string.report_qr_offline, (d, w) -> showTextQr(activity, report))
                            .setNegativeButton(android.R.string.cancel, null)
                            .show());
                }
            });
        }, "ReportUpload").start();
    }

    interface IssueLink {
        String forCode(String code);
    }

    /** Nothing else is needed. The GitHub form is there for whoever wants to explain more. */
    private static void showSent(Activity activity, String code, String url) {
        AlertDialog.Builder b = new AlertDialog.Builder(activity)
                .setTitle(R.string.report_sent_title)
                .setPositiveButton(android.R.string.ok, null);
        if (DeviceClass.isTv(activity) || DeviceClass.isFireTv(activity)) {
            b.setView(qrLayout(activity, url, activity.getString(R.string.report_sent_tv), code));
        } else {
            b.setMessage(activity.getString(R.string.report_sent_phone, code));
            b.setNeutralButton(R.string.report_open_github, (d, w) -> HelpLauncher.launchUrl(activity, url));
        }
        AlertDialog dialog = b.create();
        dialog.show();
        TvFocus.style(dialog);
    }

    /** Splits the text so each QR stays easy to read, without cutting a line when it can. */
    static List<String> chunks(String text) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int currentBytes = 0;
        for (String line : text.split("\n", -1)) {
            String withNl = line + "\n";
            int bytes = withNl.getBytes(StandardCharsets.UTF_8).length;
            if (currentBytes + bytes > QR_CHUNK_BYTES && current.length() > 0) {
                parts.add(current.toString());
                current.setLength(0);
                currentBytes = 0;
            }
            while (bytes > QR_CHUNK_BYTES) {
                // A single very long line: cut it by characters
                int cut = Math.min(withNl.length(), QR_CHUNK_BYTES / 3);
                parts.add(withNl.substring(0, cut));
                withNl = withNl.substring(cut);
                bytes = withNl.getBytes(StandardCharsets.UTF_8).length;
            }
            current.append(withNl);
            currentBytes += bytes;
        }
        if (current.toString().trim().length() > 0) {
            parts.add(current.toString());
        }
        return parts;
    }

    public static void showTextQr(Activity activity, String report) {
        List<String> parts = chunks(report.trim());
        if (parts.size() > 1) {
            // Each part says where it goes, so pasting them in any order still makes sense
            for (int i = 0; i < parts.size(); i++) {
                parts.set(i, "[Lunimbo report " + (i + 1) + "/" + parts.size() + "]\n" + parts.get(i));
            }
        }
        showTextQrPart(activity, parts, 0);
    }

    private static void showTextQrPart(final Activity activity, final List<String> parts, final int index) {
        String caption = parts.size() > 1 ?
                activity.getString(R.string.report_qr_part, index + 1, parts.size()) : null;
        LinearLayout layout = qrLayout(activity, parts.get(index),
                activity.getString(R.string.report_qr_offline_intro), caption);
        AlertDialog.Builder b = new AlertDialog.Builder(activity)
                .setTitle(R.string.report_qr_offline)
                .setView(layout);
        boolean hasNext = index + 1 < parts.size();
        if (hasNext) {
            b.setPositiveButton(R.string.report_qr_next, (d, w) -> showTextQrPart(activity, parts, index + 1));
            b.setNegativeButton(android.R.string.cancel, null);
        } else {
            b.setPositiveButton(android.R.string.ok, null);
        }
        AlertDialog dialog = b.create();
        dialog.setOnShowListener(d -> {
            Button next = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            if (next != null) {
                next.requestFocus();
            }
        });
        dialog.show();
        TvFocus.style(dialog);
    }

    private static LinearLayout qrLayout(Activity activity, String content, String intro, String caption) {
        int pad = dp(activity, 16);
        LinearLayout layout = new LinearLayout(activity);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER_HORIZONTAL);
        layout.setPadding(pad, pad / 2, pad, pad / 2);

        TextView introView = new TextView(activity);
        introView.setText(intro);
        introView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        layout.addView(introView);

        // As big as the screen allows: a TV is read from far away
        int screen = Math.min(activity.getResources().getDisplayMetrics().widthPixels,
                activity.getResources().getDisplayMetrics().heightPixels);
        int size = Math.max(dp(activity, 200), (int) (screen * 0.45f));
        ImageView image = new ImageView(activity);
        Bitmap bitmap = qr(content, size);
        if (bitmap != null) {
            image.setImageBitmap(bitmap);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
        lp.topMargin = pad / 2;
        layout.addView(image, lp);

        if (caption != null) {
            TextView captionView = new TextView(activity);
            captionView.setText(caption);
            captionView.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            captionView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            captionView.setGravity(Gravity.CENTER);
            captionView.setPadding(0, pad / 2, 0, 0);
            layout.addView(captionView);
        }
        return layout;
    }

    private static int dp(Activity activity, int value) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                activity.getResources().getDisplayMetrics());
    }

    static Bitmap qr(String content, int size) {
        try {
            Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
            hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            hints.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.L);
            hints.put(EncodeHintType.MARGIN, 2);
            BitMatrix m = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints);
            int w = m.getWidth();
            int h = m.getHeight();
            int[] pixels = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    pixels[y * w + x] = m.get(x, y) ? Color.BLACK : Color.WHITE;
                }
            }
            Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565);
            bmp.setPixels(pixels, 0, w, 0, 0, w, h);
            return bmp;
        } catch (Exception e) {
            LimeLog.warning("ReportSender: QR failed: " + e);
            return null;
        }
    }
}
