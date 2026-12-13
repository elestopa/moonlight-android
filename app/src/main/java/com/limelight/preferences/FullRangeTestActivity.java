package com.limelight.preferences;

import android.content.Context;
import android.content.Intent;
import android.content.res.AssetFileDescriptor;
import android.content.res.Configuration;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.os.Build;
import android.os.Bundle;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.video.MediaCodecHelper;

import java.nio.ByteBuffer;

/**
 * Visual test for "Force full range video".
 *
 * A pattern drawn by the Android UI would not test anything useful: what matters is
 * whether the video decoder + display path honours a full range stream. So this plays
 * a short bundled clip that is encoded and flagged as full range, through MediaCodec
 * onto a SurfaceView, with the same colour keys the stream uses. Each row has 6 bars;
 * bars 4-6 only exist in full range. If the device treats the video as limited range,
 * those bars melt into the background. The question is about the white row, because
 * near-black steps are invisible on many LCDs even when everything works; the black
 * row is there as a reference. The user tells us what they see, and the settings
 * screen turns the option on or off.
 */
public class FullRangeTestActivity extends AppCompatActivity implements SurfaceHolder.Callback {
    public static final String EXTRA_FULL_RANGE = "full_range";

    private TextView status;
    private volatile boolean running;
    private Thread decoderThread;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_full_range_test);

        // Settings normally does this first, but Android can recreate this activity on its own
        MediaCodecHelper.initialize(this, GlPreferences.readPreferences(this).glRenderer);

        // Three buttons side by side don't fit a phone in portrait: stack them there
        if (getResources().getConfiguration().orientation == Configuration.ORIENTATION_PORTRAIT) {
            LinearLayout buttons = findViewById(R.id.full_range_buttons);
            buttons.setOrientation(LinearLayout.VERTICAL);
            int[] ids = {R.id.full_range_yes, R.id.full_range_no, R.id.full_range_unsure};
            for (int id : ids) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                findViewById(id).setLayoutParams(lp);
            }
        }

        status = findViewById(R.id.full_range_status);
        SurfaceView surfaceView = findViewById(R.id.full_range_surface);
        surfaceView.getHolder().addCallback(this);
        addBarNumbers();

        findViewById(R.id.full_range_yes).setOnClickListener(v -> finishWith(true));
        findViewById(R.id.full_range_no).setOnClickListener(v -> finishWith(false));
        findViewById(R.id.full_range_unsure).setOnClickListener(v -> {
            setResult(RESULT_CANCELED);
            finish();
        });
        findViewById(R.id.full_range_yes).requestFocus();
    }

    /** Numbers 1-6 above the bars of each row, sized to the video area. */
    private void addBarNumbers() {
        LinearLayout labels = findViewById(R.id.full_range_labels);
        final TextView[] all = new TextView[12];
        for (int row = 0; row < 2; row++) {
            LinearLayout rowLayout = new LinearLayout(this);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            labels.addView(rowLayout, new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
            for (int bar = 0; bar < 6; bar++) {
                TextView number = new TextView(this);
                number.setText(String.valueOf(bar + 1));
                number.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.TOP);
                number.setTextColor(row == 0 ? 0xFF8A8A8A : 0xFF5A5A5A);
                rowLayout.addView(number, new LinearLayout.LayoutParams(
                        0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
                all[row * 6 + bar] = number;
            }
        }
        // The bars start 26% down each row: put the numbers in the gap above them
        labels.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            int rowHeight = (b - t) / 2;
            if (rowHeight <= 0 || rowHeight == (ob - ot) / 2) {
                return;
            }
            v.post(() -> {
                for (TextView number : all) {
                    number.setTextSize(TypedValue.COMPLEX_UNIT_PX, rowHeight * 0.15f);
                    number.setPadding(0, (int) (rowHeight * 0.04f), 0, 0);
                }
            });
        });
    }

    private void finishWith(boolean fullRange) {
        Intent data = new Intent();
        data.putExtra(EXTRA_FULL_RANGE, fullRange);
        setResult(RESULT_OK, data);
        finish();
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        running = true;
        decoderThread = new Thread(() -> runDecoder(holder), "FullRangeTest");
        decoderThread.start();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        // The codec must be released before the surface goes away
        running = false;
        if (decoderThread != null) {
            decoderThread.interrupt();
            try {
                decoderThread.join(2000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            decoderThread = null;
        }
    }

    private void runDecoder(SurfaceHolder holder) {
        // Test the codec the stream will most likely use: HEVC unless H.264 is forced
        boolean h264First = PreferenceConfiguration.readPreferences(this).videoFormat
                == PreferenceConfiguration.FormatOption.FORCE_H264;
        String[] mimes = h264First
                ? new String[]{"video/avc", "video/hevc"}
                : new String[]{"video/hevc", "video/avc"};

        for (String mime : mimes) {
            if (!running) {
                return;
            }
            try {
                if (play(mime, holder)) {
                    return;
                }
            } catch (Exception e) {
                LimeLog.warning("Full range test: " + mime + " failed: " + e);
            }
        }

        if (running) {
            runOnUiThread(() -> {
                status.setText(R.string.full_range_test_failed);
                findViewById(R.id.full_range_yes).setEnabled(false);
                findViewById(R.id.full_range_no).setEnabled(false);
                findViewById(R.id.full_range_unsure).requestFocus();
            });
        }
    }

    /**
     * Plays the clip in a loop until the test is closed.
     * @return true if at least one frame was shown (so no fallback is needed)
     */
    private boolean play(String mime, SurfaceHolder holder) throws Exception {
        MediaCodecInfo decoderInfo = MediaCodecHelper.findProbableSafeDecoder(mime, -1);
        if (decoderInfo == null) {
            return false;
        }

        int clip = mime.equals("video/hevc") ? R.raw.full_range_test_hevc : R.raw.full_range_test_avc;
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        boolean shownFrame = false;
        try (AssetFileDescriptor afd = getResources().openRawResourceFd(clip)) {
            extractor.setDataSource(afd.getFileDescriptor(), afd.getStartOffset(), afd.getLength());
            extractor.selectTrack(0);
            MediaFormat format = extractor.getTrackFormat(0);

            // Same colour keys the stream sets for a full range SDR stream
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                format.setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_FULL);
                format.setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709);
                format.setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO);
            }

            codec = MediaCodec.createByCodecName(decoderInfo.getName());
            codec.configure(format, holder.getSurface(), null, 0);
            codec.start();

            final String decoderName = decoderInfo.getName();
            final String codecLabel = mime.equals("video/hevc") ? "HEVC" : "H.264";
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long pts = 0;
            while (running) {
                int inIndex = codec.dequeueInputBuffer(10000);
                if (inIndex >= 0) {
                    ByteBuffer buf = codec.getInputBuffer(inIndex);
                    int size = extractor.readSampleData(buf, 0);
                    if (size < 0) {
                        // Loop: the clip starts with an IDR frame
                        extractor.seekTo(0, MediaExtractor.SEEK_TO_CLOSEST_SYNC);
                        size = extractor.readSampleData(buf, 0);
                    }
                    codec.queueInputBuffer(inIndex, 0, Math.max(size, 0), pts, 0);
                    pts += 100000;
                    extractor.advance();
                }

                int outIndex = codec.dequeueOutputBuffer(info, 10000);
                if (outIndex >= 0) {
                    codec.releaseOutputBuffer(outIndex, true);
                    if (!shownFrame) {
                        shownFrame = true;
                        runOnUiThread(() -> status.setText(
                                getString(R.string.full_range_test_decoder, codecLabel, decoderName)));
                    }
                    try {
                        Thread.sleep(100);
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
            return true;
        } catch (Exception e) {
            if (shownFrame) {
                LimeLog.warning("Full range test stopped: " + e);
                return true;
            }
            throw e;
        } finally {
            if (codec != null) {
                try {
                    codec.stop();
                } catch (Exception ignored) {
                }
                codec.release();
            }
            extractor.release();
        }
    }

    /** Keeps the video area at 16:9, the shape of the test clip. */
    public static class AspectFrameLayout extends FrameLayout {
        public AspectFrameLayout(Context context, AttributeSet attrs) {
            super(context, attrs);
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int width = View.MeasureSpec.getSize(widthMeasureSpec);
            int height = View.MeasureSpec.getSize(heightMeasureSpec);
            if (width * 9 > height * 16) {
                width = height * 16 / 9;
            } else {
                height = width * 9 / 16;
            }
            super.onMeasure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        }
    }
}
