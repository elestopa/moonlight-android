package com.limelight.lunimbo.video;

import com.limelight.lunimbo.stats.SessionStats;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.Locale;

/**
 * Where uneven frames come from: the PC captured them unevenly, or they were delayed afterwards
 * (encoding and network). Each frame carries the time the PC captured it, so the gap between two
 * captures can be compared with the gap between their arrivals. The clocks of the PC and of this
 * device don't need to agree, because only gaps are compared.
 *
 * It only measures: nothing here changes when a frame is shown. Hosts from before May 2025 send the
 * time the frame left the PC instead of the capture, so there encoding counts as the PC.
 *
 * The idea of using the host's frame times comes from Nova, by papi (github.com/papi-ux/nova), based on
 * Nonary's work for Moonlight PC (github.com/Nonary/moonlight-qt). Both GPLv3. This code is Lunimbo's own.
 *
 * onFrame() and endWindow() run on the video thread. No Android calls, so it can be unit tested.
 */
final class CaptureTiming {
    /** A frame is late when its gap is this much longer than usual: about one refresh missed. */
    static final float LATE_RATIO = 1.75f;
    /** A longer gap is a pause, which FrameFlow counts on its own. */
    static final int MAX_GAP_MS = FrameFlow.PAUSE_MS;
    /** Frames needed to say anything, about 10 seconds at 60 fps. */
    static final int MIN_FRAMES = 600;
    /** One window is about a second. */
    private static final int WINDOW = 256;

    // Video thread only
    private boolean hasPrevious;
    private int prevCaptureMs;
    private long prevArrivalMs;
    private final int[] captureGaps = new int[WINDOW], arrivalGaps = new int[WINDOW];
    private int count;

    // Under the lock
    private final int[] pcHist = new int[MAX_GAP_MS + 1], wayHist = new int[2 * MAX_GAP_MS + 1];
    private int frames, late, lateFromPc;

    /** captureMs is an unsigned 32-bit clock of the PC with any origin; it starts over every 13 hours. */
    void onFrame(int lost, int captureMs, long arrivalMs) {
        if (hasPrevious && lost == 0 && count < WINDOW) {
            int capture = captureMs - prevCaptureMs;
            long arrival = arrivalMs - prevArrivalMs;
            if (capture >= 0 && capture < MAX_GAP_MS && arrival >= 0 && arrival < MAX_GAP_MS) {
                captureGaps[count] = capture;
                arrivalGaps[count++] = (int) arrival;
            }
        }
        hasPrevious = true;
        prevCaptureMs = captureMs;
        prevArrivalMs = arrivalMs;
    }

    /** Ends the second. use: whether it counts (moving picture). */
    void endWindow(boolean use) {
        int n = count;
        count = 0;
        if (!use || n < 5) {
            return;
        }
        int[] sorted = Arrays.copyOf(captureGaps, n);
        Arrays.sort(sorted);
        int usual = sorted[n / 2];
        if (usual <= 0) {
            return;
        }
        synchronized (this) {
            for (int i = 0; i < n; i++) {
                pcHist[Math.abs(captureGaps[i] - usual)]++;
                wayHist[Math.abs(arrivalGaps[i] - captureGaps[i])]++;
                if (arrivalGaps[i] >= usual * LATE_RATIO) {
                    late++;
                    if (captureGaps[i] >= usual * LATE_RATIO) {
                        lateFromPc++;
                    }
                }
            }
            frames += n;
        }
    }

    synchronized Summary summary() {
        Summary s = new Summary();
        // Always the same gaps on both sides: the host sends no times and the library made them up on arrival
        if (frames >= MIN_FRAMES && wayHist[0] < frames) {
            s.frames = frames;
            s.pcMs = Math.round(SessionStats.histPercentile(pcHist, 0.9f, MIN_FRAMES));
            s.wayMs = Math.round(SessionStats.histPercentile(wayHist, 0.9f, MIN_FRAMES));
            s.late = late;
            s.lateFromPc = lateFromPc;
        }
        return s;
    }

    /** Only numbers. frames is 0 when unknown. */
    static final class Summary {
        int frames;
        /** 9 in 10 frames were off by this at most: when captured, and from there to arriving. */
        int pcMs, wayMs;
        /** Late frames, and how many of them the PC already captured late. */
        int late, lateFromPc;

        JSONObject toJson() throws JSONException {
            return new JSONObject().put("n", frames).put("pc", pcMs).put("way", wayMs)
                    .put("late", late).put("latepc", lateFromPc);
        }

        static Summary fromJson(JSONObject j) {
            Summary s = new Summary();
            if (j != null) {
                s.frames = j.optInt("n");
                s.pcMs = j.optInt("pc");
                s.wayMs = j.optInt("way");
                s.late = j.optInt("late");
                s.lateFromPc = j.optInt("latepc");
            }
            return s;
        }

        /** For the report; "" if unknown. */
        String text() {
            return frames <= 0 ? "" : String.format(Locale.US,
                    "pace over %d frames: PC capture off by up to %d ms and encoding plus network by up to %d ms (90%% of frames), "
                            + "%d late frames (%d already late when captured, %d delayed afterwards)",
                    frames, pcMs, wayMs, late, lateFromPc, late - lateFromPc);
        }
    }
}
