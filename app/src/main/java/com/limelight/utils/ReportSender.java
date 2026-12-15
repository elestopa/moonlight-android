package com.limelight.utils;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import okhttp3.FormBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

/**
 * Gets a report off a TV without typing or signing in anywhere:
 * <ul>
 * <li>Upload: the text goes to dpaste.com (no account, no key in the app), which deletes it after
 *     {@link #EXPIRY_DAYS} days. The TV shows a QR of the link and a short code, so the phone opens
 *     it with the camera, or the code can be typed or said to whoever reads the report.</li>
 * <li>QR without internet: the report text itself goes into one or more QR codes. Nothing leaves
 *     the TV: the phone camera reads the text and it can be pasted anywhere.</li>
 * </ul>
 * The report holds no personal data (see {@link DeviceReport} and {@link CrashLog#sanitize}).
 */
public final class ReportSender {
    private ReportSender() {}

    private static final String PASTE_API = "https://dpaste.com/api/v2/";
    public static final int EXPIRY_DAYS = 7;
    // Byte mode at error correction L holds 2953 bytes in the largest QR, but such a QR is too
    // dense for a phone across the room. About 1100 bytes per code still reads well from a sofa.
    private static final int QR_CHUNK_BYTES = 1100;

    public static void upload(final Activity activity, final String title, final String report) {
        final AlertDialog waiting = new AlertDialog.Builder(activity)
                .setMessage(R.string.report_uploading)
                .setCancelable(true)
                .create();
        waiting.show();
        TvFocus.style(waiting);

        new Thread(() -> {
            String url = null;
            try {
                OkHttpClient client = new OkHttpClient.Builder()
                        .connectTimeout(10, TimeUnit.SECONDS)
                        .readTimeout(15, TimeUnit.SECONDS)
                        .build();
                Request request = new Request.Builder()
                        .url(PASTE_API)
                        .header("User-Agent", "Diana/" + BuildConfig.VERSION_NAME + " (Android)")
                        .post(new FormBody.Builder()
                                .add("content", report)
                                .add("title", title)
                                .add("syntax", "text")
                                .add("expiry_days", String.valueOf(EXPIRY_DAYS))
                                .build())
                        .build();
                try (Response response = client.newCall(request).execute()) {
                    String body = response.body() != null ? response.body().string().trim() : "";
                    String location = response.header("Location");
                    if (response.isSuccessful()) {
                        url = body.startsWith("https://") ? body : location;
                    } else {
                        LimeLog.warning("ReportSender: upload answered HTTP " + response.code());
                    }
                }
            } catch (Exception e) {
                LimeLog.warning("ReportSender: upload failed: " + e);
            }
            final String result = url;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing()) {
                    return;
                }
                try {
                    waiting.dismiss();
                } catch (Exception ignored) {}
                if (result != null) {
                    showLink(activity, result.trim());
                } else {
                    // No internet or the service is down: the QR without internet always works
                    TvFocus.style(new AlertDialog.Builder(activity)
                            .setMessage(R.string.report_upload_failed)
                            .setPositiveButton(R.string.report_qr_offline, (d, w) -> showTextQr(activity, report))
                            .setNegativeButton(android.R.string.cancel, null)
                            .show());
                }
            });
        }, "ReportUpload").start();
    }

    /** "https://dpaste.com/ABCD23456" -> "dpaste.com/ABCD23456", the short form to type or say. */
    static String shortForm(String url) {
        String s = url.replaceFirst("^https?://", "");
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    private static void showLink(Activity activity, String url) {
        String code = shortForm(url);
        LinearLayout layout = qrLayout(activity, url,
                activity.getString(R.string.report_uploaded_intro, EXPIRY_DAYS), code);
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.report_uploaded_title)
                .setView(layout)
                .setPositiveButton(android.R.string.ok, null)
                .create();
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
                parts.set(i, "[Diana report " + (i + 1) + "/" + parts.size() + "]\n" + parts.get(i));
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
