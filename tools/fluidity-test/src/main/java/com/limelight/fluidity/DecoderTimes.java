package com.limelight.fluidity;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaFormat;
import android.os.Build;
import android.view.Surface;

import com.limelight.LimeLog;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.locks.LockSupport;

/**
 * How long this device's HEVC decoder takes with each frame, at the rate of a stream. A short version
 * of CodecBenchmark, with its clips but without the options of each chip, so the app may do better.
 */
final class DecoderTimes {
    private static final double WARM_UP_S = 1, MEASURE_S = 4;
    /** Some hold a few frames until more arrive. */
    private static final int EXTRA = 120;
    /** Falling further behind by this much while it was measured. */
    private static final long BEHIND_NS = 30_000_000;
    private static final long STALL_NS = 1_000_000_000L;

    final String decoder;
    /** In order, only the frames that count. */
    final long[] ns;

    private DecoderTimes(String decoder, long[] ns) {
        this.decoder = decoder;
        this.ns = ns;
    }

    /** Null if there is no decoder or it doesn't keep up. */
    static DecoderTimes measure(Context context, Surface surface, boolean large, double fps) {
        MediaCodec codec = null;
        try {
            MediaFormat format = MediaFormat.createVideoFormat("video/hevc", large ? 2560 : 1920, large ? 1440 : 1080);
            String name = new MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(format);
            if (name == null) {
                return null;
            }
            format.setInteger(MediaFormat.KEY_FRAME_RATE, (int) Math.round(fps));
            if (Build.VERSION.SDK_INT >= 30) {
                codec = MediaCodec.createByCodecName(name);
                if (codec.getCodecInfo().getCapabilitiesForType("video/hevc")
                        .isFeatureSupported(MediaCodecInfo.CodecCapabilities.FEATURE_LowLatency)) {
                    format.setInteger(MediaFormat.KEY_LOW_LATENCY, 1);
                }
            } else {
                codec = MediaCodec.createByCodecName(name);
            }
            codec.configure(format, surface, null, 0);
            codec.start();
            long[] ns = decode(codec, readClip(context, large), fps);
            return ns == null ? null : new DecoderTimes(name, ns);
        } catch (Exception e) {
            LimeLog.warning("Decoder: " + e);
            return null;
        } finally {
            if (codec != null) {
                codec.release();
            }
        }
    }

    private static long[] decode(MediaCodec codec, byte[][] clip, double fps) {
        final int warmUp = (int) (WARM_UP_S * fps), count = warmUp + (int) (MEASURE_S * fps);
        final double periodNs = 1e9 / fps;
        final long[] due = new long[count + EXTRA], took = new long[count + EXTRA];
        final long start = System.nanoTime() + 50_000_000;
        MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
        int sent = 0, received = 0;
        long lastOutput = start;
        while (received < count) {
            long now = System.nanoTime();
            if (now - lastOutput > STALL_NS) {
                return null;
            }
            if (sent < due.length && now >= start + (long) (sent * periodNs)) {
                int index = codec.dequeueInputBuffer(0);
                if (index >= 0) {
                    byte[] frame = clip[sent % clip.length];
                    ByteBuffer buffer = codec.getInputBuffer(index);
                    buffer.clear();
                    buffer.put(frame);
                    due[sent] = start + (long) (sent * periodNs);
                    codec.queueInputBuffer(index, 0, frame.length, sent, 0);
                    sent++;
                }
            }
            int index = codec.dequeueOutputBuffer(info, 0);
            if (index >= 0) {
                now = System.nanoTime();
                took[(int) info.presentationTimeUs] = now - due[(int) info.presentationTimeUs];
                codec.releaseOutputBuffer(index, now);
                lastOutput = now;
                received++;
            } else {
                LockSupport.parkNanos(50_000);
            }
        }
        long[] ns = steady(Arrays.copyOf(took, count), warmUp, clip.length);
        int quarter = ns.length / 4;
        return median(ns, ns.length - quarter, ns.length) - median(ns, 0, quarter) > BEHIND_NS ? null : ns;
    }

    private static long median(long[] ns, int from, int to) {
        long[] part = Arrays.copyOfRange(ns, from, to);
        Arrays.sort(part);
        return part[part.length / 2];
    }

    /** Without the key frames, which take longer and hardly ever come in a stream. */
    static long[] steady(long[] took, int from, int clipFrames) {
        List<Long> kept = new ArrayList<>();
        for (int n = from; n < took.length; n++) {
            if (n % clipFrames != 0) {
                kept.add(took[n]);
            }
        }
        long[] ns = new long[kept.size()];
        for (int i = 0; i < ns.length; i++) {
            ns[i] = kept.get(i);
        }
        return ns;
    }

    private static byte[][] readClip(Context context, boolean large) throws IOException {
        List<byte[]> frames = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(context.getResources().openRawResource(
                large ? R.raw.codec_test_hevc_1440 : R.raw.codec_test_hevc))) {
            while (true) {
                int size;
                try {
                    size = in.readInt();
                } catch (EOFException end) {
                    return frames.toArray(new byte[0][]);
                }
                byte[] frame = new byte[size];
                in.readFully(frame);
                frames.add(frame);
            }
        }
    }
}
