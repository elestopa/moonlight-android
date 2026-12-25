package com.limelight.preferences;

import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaFormat;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Surface;

import com.limelight.LimeLog;
import com.limelight.R;
import com.limelight.binding.video.MediaCodecHelper;
import com.limelight.lunimbo.video.DecoderLoad;
import com.limelight.lunimbo.video.ScreenTime;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.LockSupport;

/**
 * Plays the same short game-like clip in one codec, delivering each frame at the moment the PC
 * would send it, and measures how long the decoder takes. It uses the decoder and the low latency
 * options of the stream, so the result is about this device: no PC or network is involved.
 *
 * The clips (res/raw/codec_test_*.bin) have no reordering, like a stream: 1080p, about 30 KB per
 * frame (28 Mbps at 120 fps), encoded by an NVIDIA GPU; 1440p (50 Mbps at 120 fps) and 4K (HEVC
 * only, 40 Mbps at 60 fps), encoded by software. Format: [4-byte big-endian size][frame]..., the
 * first frame is a key frame. They are only 15 frames long to keep the APK small: the scene ends where
 * it starts, so the loop can't be seen, and the decoding times of the key frames, far more frequent
 * than in a stream, are left out. tools/codec-test/ has the page that makes them.
 */
final class CodecBenchmark {
    static final int MAX_FPS = 120;

    /** Not counted: decoders and CPU clocks need a moment to settle. */
    private static final long WARM_UP_NS = 2_000_000_000L;
    private static final long MEASURE_NS = 8_000_000_000L;
    /** A decoder this far behind loses frames in a real stream: skip to the next key frame, as it does. */
    private static final long MAX_BACKLOG_NS = 200_000_000L;
    /** No output for this long: hung. */
    private static final long STALL_NS = 2_000_000_000L;

    enum Size {
        P1080(1920, 1080, "1080p"), P1440(2560, 1440, "1440p"), P2160(3840, 2160, "4K");

        final int width, height;
        final String label;

        Size(int width, int height, String label) {
            this.width = width;
            this.height = height;
            this.label = label;
        }

        /** The smallest one with at least as many pixels (nearly, for 1920x1200), or the largest. */
        static Size forStream(int width, int height) {
            for (Size size : values()) {
                if ((long) width * height <= size.width * size.height * 1.12) {
                    return size;
                }
            }
            return P2160;
        }
    }

    enum Codec {
        // Order = preference when they measure the same. HEVC first: better picture than H.264 for
        // the same bitrate, and every GPU that streams can encode it, which is not true of AV1.
        HEVC("video/hevc", "HEVC", "forceh265", R.raw.codec_test_hevc, R.raw.codec_test_hevc_1440, R.raw.codec_test_hevc_2160),
        AV1("video/av01", "AV1", "forceav1", R.raw.codec_test_av1, R.raw.codec_test_av1_1440),
        H264("video/avc", "H.264", "neverh265", R.raw.codec_test_avc, R.raw.codec_test_avc_1440);

        final String mime, label, prefValue;
        /** One for each {@link Size}, from the smallest; there may be none for the largest */
        private final int[] clips;

        Codec(String mime, String label, String prefValue, int... clips) {
            this.mime = mime;
            this.label = label;
            this.prefValue = prefValue;
            this.clips = clips;
        }

        boolean hasClip(Size size) {
            return size.ordinal() < clips.length;
        }

        int clip(Size size) {
            return clips[size.ordinal()];
        }
    }

    static final class Result {
        final Codec codec;
        final Size size;
        final int fps;
        String decoder = "";
        /** false: no hardware decoder for this codec */
        boolean supported;
        /** The decoder failed or stopped answering */
        boolean failed;
        int sent, decoded, lost;
        /** From the moment the frame is due to the moment it is decoded */
        float avgMs, p95Ms;
        /** From the moment the frame is due to the screen; -1 if the system doesn't report it */
        float screenMs = -1;
        /** Frames per second that reached the screen; -1 if the system doesn't report it */
        float shownFps = -1;
        /** Real refresh rate of the screen meanwhile ({@link ScreenRateMeter}); -1 if unknown */
        float screenHz = -1;
        /** Frames per second that came out of the decoder; -1 if there were too few to tell */
        float decodedFps = -1;

        Result(Codec codec, Size size, int fps) {
            this.codec = codec;
            this.size = size;
            this.fps = fps;
        }

        /**
         * It decodes every frame at the rate they arrive. A decoder slightly too slow loses nothing
         * at first, it only falls further behind: that is why the rate counts too.
         */
        boolean holds() {
            return decodesAll() && !tooSlow();
        }

        /** Every frame comes out in the end, with too much delay to play or not ({@link #tooSlow}). */
        boolean decodesAll() {
            return supported && !failed && decoded > 0 && lostPercent() <= MAX_LOST_PERCENT &&
                    (decodedFps < 0 || decodedFps >= fps * MIN_DECODED_RATIO);
        }

        /**
         * Frames pile up inside the decoder. A Realtek TCL at 1080p120 gave every frame at 120 fps,
         * but 135 ms late (15 ms at 60 fps); playing, that was 188 ms and dropped frames.
         */
        boolean tooSlow() {
            return DecoderLoad.fallingBehind(avgMs, fps, 0);
        }

        /** Percentage of the frames that never came out of the decoder. */
        float lostPercent() {
            int total = sent + lost;
            return total > 0 ? Math.max(0, total - decoded) * 100f / total : 100f;
        }

        String toLine() {
            String label = codec.label + " " + size.label + " at " + fps + " fps";
            if (!supported) {
                return codec.label + ": no hardware decoder";
            }
            if (failed) {
                return label + ": failed (" + decoder + ")";
            }
            return String.format(Locale.US, "%s: decode %.1f ms (p95 %.1f), %.1f fps, to screen %.1f ms, shown %.1f fps, screen at %.1f Hz, %.1f%% lost (%s)",
                    label, avgMs, p95Ms, decodedFps, screenMs, shownFps, screenHz, lostPercent(), decoder);
        }
    }

    interface Stop {
        boolean requested();
    }

    private CodecBenchmark() {}

    // ---- Choosing ----

    /** More than this lost, or this much below the best one's fps, can be seen. */
    static final float MAX_LOST_PERCENT = 1f;
    static final float MIN_SHOWN_RATIO = 0.95f;
    static final float MIN_DECODED_RATIO = 0.98f;
    /** Differences this small are not noticeable and change from run to run. */
    static final float SAME_MS = 3f;

    private static float bestShown(List<Result> results) {
        float best = -1;
        for (Result r : results) {
            if (r.holds()) {
                best = Math.max(best, r.shownFps);
            }
        }
        return best;
    }

    /** It loses no frames and shows as many as the best one. */
    private static boolean keepsUp(Result r, float bestShown) {
        return r.holds() && (r.shownFps < 0 || r.shownFps >= bestShown * MIN_SHOWN_RATIO);
    }

    enum Advice {
        /** The codec in use is as good as any other here */
        KEEP,
        // Reasons to change to the best one
        NOT_WORKING, LOSES_FRAMES, FEWER_FPS, SLOWER
    }

    /** Whether it is worth changing from the codec in use to {@link #best}, and why. */
    static Advice advice(List<Result> results, Codec inUse) {
        Result best = best(results), current = null;
        for (Result r : results) {
            if (r.codec == inUse) {
                current = r;
            }
        }
        if (best == null || best == current) {
            return Advice.KEEP;
        }
        if (current == null || !current.supported || current.failed) {
            return Advice.NOT_WORKING;
        }
        if (!current.holds()) {
            return Advice.LOSES_FRAMES;
        }
        if (!keepsUp(current, bestShown(results))) {
            return Advice.FEWER_FPS;
        }
        return current.avgMs <= best.avgMs + SAME_MS ? Advice.KEEP : Advice.SLOWER;
    }

    /** The codec that works best here, or null if none worked. */
    static Result best(List<Result> results) {
        float bestShown = bestShown(results);
        List<Result> ok = new ArrayList<>();
        for (Result r : results) {
            if (keepsUp(r, bestShown)) {
                ok.add(r);
            }
        }
        if (ok.isEmpty()) {
            // None keeps up at this frame rate: the one that loses the least
            Result least = null;
            for (Result r : results) {
                if (r.supported && !r.failed && r.decoded > 0 &&
                        (least == null || r.lostPercent() < least.lostPercent())) {
                    least = r;
                }
            }
            return least;
        }
        float fastest = Float.MAX_VALUE;
        for (Result r : ok) {
            fastest = Math.min(fastest, r.avgMs);
        }
        Result best = null;
        for (Result r : ok) {
            if (r.avgMs <= fastest + SAME_MS && (best == null || r.codec.ordinal() < best.codec.ordinal())) {
                best = r;
            }
        }
        return best;
    }

    // ---- Measuring ----

    static Result run(Context context, Codec codec, Size size, Surface surface, int fps,
                      boolean ultraLowLatency, boolean mtkGameMode, Stop stop) {
        Result result = new Result(codec, size, fps);
        MediaCodecInfo info = MediaCodecHelper.findProbableSafeDecoder(codec.mime, -1);
        if (info == null) {
            return result;
        }
        result.supported = true;
        result.decoder = info.getName();

        MediaCodec decoder = null;
        HandlerThread callbacks = new HandlerThread("CodecTestShown");
        try {
            byte[][] frames = readClip(context, codec.clip(size));
            decoder = open(info, codec.mime, size, surface, fps, ultraLowLatency, mtkGameMode);
            if (decoder == null) {
                result.failed = true;
                return result;
            }
            callbacks.start();
            new Session(decoder, frames, fps, stop, callbacks).measure(result);
        } catch (Exception e) {
            LimeLog.warning("CodecTest: " + codec.label + " failed: " + e);
            result.failed = true;
        } finally {
            if (decoder != null) {
                try {
                    decoder.stop();
                } catch (Exception ignored) {
                }
                decoder.release();
            }
            callbacks.quitSafely();
        }
        return result;
    }

    private static byte[][] readClip(Context context, int id) throws IOException {
        List<byte[]> frames = new ArrayList<>();
        try (DataInputStream in = new DataInputStream(context.getResources().openRawResource(id))) {
            while (true) {
                int size;
                try {
                    size = in.readInt();
                } catch (EOFException end) {
                    break;
                }
                byte[] frame = new byte[size];
                in.readFully(frame);
                frames.add(frame);
            }
        }
        return frames.toArray(new byte[0][]);
    }

    /** Same format and same order of low latency options as MediaCodecDecoderRenderer. */
    private static MediaCodec open(MediaCodecInfo info, String mime, Size size, Surface surface, int fps,
                                   boolean ultraLowLatency, boolean mtkGameMode) {
        for (int tryNumber = 0; ; tryNumber++) {
            MediaFormat format = MediaFormat.createVideoFormat(mime, size.width, size.height);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                format.setInteger(MediaFormat.KEY_FRAME_RATE, fps);
            }
            if (MediaCodecHelper.decoderSupportsAdaptivePlayback(info, mime)) {
                format.setInteger(MediaFormat.KEY_MAX_WIDTH, size.width);
                format.setInteger(MediaFormat.KEY_MAX_HEIGHT, size.height);
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                format.setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED);
                format.setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709);
                format.setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO);
            }
            boolean more = MediaCodecHelper.setDecoderLowLatencyOptions(format, info, ultraLowLatency, tryNumber);
            if (mtkGameMode) {
                MediaCodecHelper.applyMtkCodec2GameMode(format, info, fps);
            }
            MediaCodec decoder = null;
            try {
                decoder = MediaCodec.createByCodecName(info.getName());
                decoder.configure(format, surface, null, 0);
                decoder.setVideoScalingMode(MediaCodec.VIDEO_SCALING_MODE_SCALE_TO_FIT);
                decoder.start();
                MediaCodecHelper.applyFrameworkLowLatencyPostStart(decoder, mime);
                return decoder;
            } catch (Exception e) {
                LimeLog.warning("CodecTest: " + info.getName() + " try " + tryNumber + ": " + e);
                if (decoder != null) {
                    decoder.release();
                }
                if (!more) {
                    return null;
                }
            }
        }
    }

    private static final class Session {
        private final MediaCodec decoder;
        private final byte[][] frames;
        private final long periodNs;
        private final Stop stop;
        private final Handler shownHandler;

        /** Presentation time (us) -> when the frame was due (ns), for the frames that count */
        private final ConcurrentHashMap<Long, Long> pending = new ConcurrentHashMap<>();
        private final ConcurrentHashMap<Long, Long> onTheWay = new ConcurrentHashMap<>();
        /** The key frames among the pending ones */
        private final Set<Long> keyFrames = Collections.newSetFromMap(new ConcurrentHashMap<>());
        private volatile boolean feeding = true;
        private volatile boolean broken;
        private volatile long lastOutputNs;
        private int sent, lost;
        private final Object shownLock = new Object();
        private int shown;
        private long shownSumNs, firstShownNs, lastShownNs;
        private final ScreenTime screenTime = new ScreenTime();

        Session(MediaCodec decoder, byte[][] frames, int fps, Stop stop, HandlerThread callbacks) {
            this.decoder = decoder;
            this.frames = frames;
            this.periodNs = 1_000_000_000L / fps;
            this.stop = stop;
            this.shownHandler = new Handler(callbacks.getLooper());
        }

        void measure(Result result) throws InterruptedException {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                decoder.setOnFrameRenderedListener((c, ptsUs, shownNs) -> onShown(ptsUs, shownNs), shownHandler);
            }
            lastOutputNs = System.nanoTime();
            Thread feeder = new Thread(this::feed, "CodecTestFeeder");
            feeder.setPriority(Thread.MAX_PRIORITY);
            feeder.start();

            long[] times = new long[(int) (MEASURE_NS / periodNs) + 16];
            int count = 0, decoded = 0;
            long sum = 0, firstOutputNs = 0, lastCountedNs = 0;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            try {
                // After the last frame, wait a little for the ones still inside the decoder
                long drainUntil = 0;
                while (!broken && !stop.requested()) {
                    long now = System.nanoTime();
                    if (!feeding) {
                        if (drainUntil == 0) {
                            drainUntil = now + MAX_BACKLOG_NS;
                        } else if (now > drainUntil || pending.isEmpty()) {
                            break;
                        }
                    }
                    int index = decoder.dequeueOutputBuffer(info, 2000);
                    now = System.nanoTime();
                    if (index < 0) {
                        if (now - lastOutputNs > STALL_NS) {
                            broken = true;
                        }
                        continue;
                    }
                    lastOutputNs = now;
                    Long due = pending.remove(info.presentationTimeUs);
                    if (due != null) {
                        decoded++;
                        lastCountedNs = now;
                        if (firstOutputNs == 0) {
                            firstOutputNs = now;
                        }
                    }
                    if (due != null && !keyFrames.remove(info.presentationTimeUs)) {
                        long took = now - due;
                        sum += took;
                        if (count < times.length) {
                            times[count++] = took;
                        }
                    }
                    synchronized (shownLock) {
                        screenTime.onRelease(info.presentationTimeUs, now, now);
                    }
                    decoder.releaseOutputBuffer(index, now);
                }
            } finally {
                feeding = false;
                feeder.join(1000);
            }
            if (feeder.isAlive()) {
                broken = true;
            }

            result.failed = broken || (count == 0 && !stop.requested());
            result.sent = sent;
            result.lost = lost;
            result.decoded = decoded;
            if (count > 0) {
                Arrays.sort(times, 0, count);
                result.avgMs = sum / 1e6f / count;
                result.p95Ms = times[Math.min(count - 1, count * 95 / 100)] / 1e6f;
            }
            if (decoded > 1 && lastCountedNs > firstOutputNs) {
                result.decodedFps = (decoded - 1) * 1e9f / (lastCountedNs - firstOutputNs);
            }
            // The callbacks for the last frames arrive a bit after the frames
            Thread.sleep(100);
            synchronized (shownLock) {
                // Not if Android only repeats when it was handed each frame
                if (shown > 1 && lastShownNs > firstShownNs && !screenTime.unknown()) {
                    result.screenMs = shownSumNs / 1e6f / shown;
                    result.shownFps = (shown - 1) * 1e9f / (lastShownNs - firstShownNs);
                }
            }
        }

        private void onShown(long ptsUs, long shownNs) {
            Long due = onTheWay.remove(ptsUs);
            if (due == null) {
                return;
            }
            synchronized (shownLock) {
                shown++;
                screenTime.reached(ptsUs, shownNs);
                shownSumNs += shownNs - due;
                if (firstShownNs == 0) {
                    firstShownNs = shownNs;
                }
                lastShownNs = shownNs;
            }
        }

        private void feed() {
            try {
                long start = System.nanoTime() + 50_000_000L;
                long measureFrom = start + WARM_UP_NS;
                long end = measureFrom + MEASURE_NS;
                for (long n = 0; feeding && !stop.requested(); n++) {
                    long due = start + n * periodNs;
                    if (due >= end) {
                        break;
                    }
                    // Too far behind: what would be lost in a stream, up to the next key frame
                    if (n % frames.length != 0 && System.nanoTime() - due > MAX_BACKLOG_NS) {
                        long next = (n / frames.length + 1) * frames.length;
                        for (long k = n; k < next; k++) {
                            long t = start + k * periodNs;
                            if (t >= measureFrom && t < end) {
                                lost++;
                            }
                        }
                        n = next - 1;
                        continue;
                    }
                    for (long wait; (wait = due - System.nanoTime()) > 0 && feeding; ) {
                        LockSupport.parkNanos(wait);
                    }
                    int index = -1;
                    while (feeding && !stop.requested() && index < 0) {
                        index = decoder.dequeueInputBuffer(10000);
                    }
                    if (index < 0) {
                        break;
                    }
                    byte[] frame = frames[(int) (n % frames.length)];
                    ByteBuffer buffer = decoder.getInputBuffer(index);
                    buffer.clear();
                    buffer.put(frame);
                    long ptsUs = due / 1000;
                    if (due >= measureFrom) {
                        if (n % frames.length == 0) {
                            keyFrames.add(ptsUs);
                        }
                        pending.put(ptsUs, due);
                        onTheWay.put(ptsUs, due);
                        sent++;
                    }
                    decoder.queueInputBuffer(index, 0, frame.length, ptsUs, 0);
                }
            } catch (Exception e) {
                LimeLog.warning("CodecTest: feeding stopped: " + e);
                broken = true;
            } finally {
                feeding = false;
            }
        }
    }
}
