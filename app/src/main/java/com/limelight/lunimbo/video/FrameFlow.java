package com.limelight.lunimbo.video;

import com.limelight.lunimbo.stats.SessionStats;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * How steadily the video arrives during a stream: frames per second the PC sends, the worst
 * seconds and the pauses between frames. The whole-stream averages hide both.
 *
 * What the PC sends comes from the frame numbers, so frames lost on the way still count as sent.
 * With a still picture the PC repeats few, almost empty frames on purpose (Apollo and Sunshine:
 * half the requested fps by default, so ~60 at 120 may be just a menu). That's why the per-second
 * numbers only use seconds with a moving picture, told by the size of the frames and how many come.
 *
 * No Android calls, so it can be unit tested. onFrame() runs for every frame on the video thread
 * and only adds a few numbers; the lock is only taken once a second and on a pause.
 */
public final class FrameFlow {
    private static final int FPS_MAX = 240;
    /** Seconds of moving picture needed to say anything, so that "play for 20 seconds" is enough. */
    public static final int MIN_SECONDS = 12;
    /**
     * Share of the bitrate's size per frame from which the picture counts as moving. Measured on a
     * Poco X6 Pro at 12 Mbps: a video and dragged windows fill about the whole share, and with 5 %
     * seconds at 21 fps, the host's minimum for a still picture, still counted as moving.
     */
    static final float MOVING_SIZE_RATIO = 0.2f;
    /**
     * From this share of the requested fps, small frames count too: hosts only send that many when the
     * picture changes. A simple animation at 60 of 60 fps didn't reach the size above in 166 s.
     */
    public static final float FULL_RATE = 0.9f;
    /**
     * Below this share it is what hosts send for a still picture, so the frames have to be clearly big: a
     * desktop at 11 of 60 fps, at 51 Mbps, passed the size above and looked like a PC that can't keep up.
     */
    static final float STILL_RATE = 0.25f;
    static final float MOVING_SIZE_RATIO_AT_STILL_RATE = 0.5f;
    /** Moving seconds that tell how the session ended up. */
    private static final int RECENT_SECONDS = 30;
    /**
     * The closing stretch: the last tenth of the moving seconds, never fewer than RECENT_SECONDS so that a
     * fast menu while leaving isn't taken for the game, nor more than this.
     */
    private static final int ENDING_MAX_SECONDS = 600;
    /** Up to these moving seconds, the closing stretch is the same as the last RECENT_SECONDS. */
    static final int ENDING_IS_RECENT_SEC = RECENT_SECONDS * 10;
    /** A gap this long between two frames is a visible stop, unless it is the usual one of a still picture. */
    static final int PAUSE_MS = 100;
    /** Longer than this is not a hitch: the app was left or the connection dropped. */
    static final int PAUSE_MAX_MS = 10_000;
    /** A pause comes from the PC when at least this share of it had passed there before the frame left. */
    static final float FROM_PC_SHARE = 0.75f;
    /**
     * A pause is also this much longer than the gaps just before it. Apollo sent a still desktop at 11 fps
     * to a TCL, some 93 ms apart, and any of them that reached 101 counted as a pause.
     */
    static final float PAUSE_RATIO = 1.75f;
    /** How many gaps before it are looked at. The shortest counts, so two pauses in a row are still two. */
    private static final int GAPS_BEFORE = 4;
    /**
     * From this share of moving seconds in which the system said nothing about the frames shown, what it said
     * in the rest is worth nothing. A TCL (Realtek) only tells while something is drawn over the video, so a
     * stream at 58 fps without the stats on screen counted 41 and the message blamed the TV.
     */
    static final float SILENT_SHARE = 0.1f;
    /**
     * Stops that begin this soon after the first frame are of connecting, with the desktop still or the game
     * on its way to that screen: on a Fire TV, three of them made a perfect game end in "there were stops".
     */
    static final int START_MS = 5_000;
    /** The longest ones are kept with their time, to compare them with what the PC was doing. */
    static final int PAUSES_KEPT = 8;

    private final float fps;
    /** Bytes of each frame if the whole bitrate went to all the fps. */
    private final float bytesPerFrame;

    // Video thread only
    private int winReceived, winSent;
    private long winBytes;
    private long firstArrivalMs, lastArrivalMs;
    private int lastCaptureMs, lastHostMs;
    private final long[] gapsBefore = new long[GAPS_BEFORE];
    private int gapCount;
    private int prevShown;
    private float prevShownSecs;

    private final CaptureTiming captureTiming = new CaptureTiming();

    // Under the lock
    private final int[] sentHist = new int[FPS_MAX + 1];
    private final int[] receivedHist = new int[FPS_MAX + 1];
    private final int[] shownHist = new int[FPS_MAX + 1];
    private final int[] recentSent = new int[ENDING_MAX_SECONDS];
    private int movingWindows;
    private long movingReceived, movingShown;
    private int silentWindows;
    private float movingSec, totalSec;
    private int pauses, pausesWithLoss, pausesFromPc, longestPauseMs;
    private final List<Pause> longestPauses = new ArrayList<>();

    public FrameFlow(int bitrateKbps, float fps) {
        this.fps = fps;
        bytesPerFrame = fps > 0 ? bitrateKbps * 1000f / 8f / fps : Float.MAX_VALUE;
    }

    /** Whether the picture moved in the second that ends. */
    private boolean moving(float secs) {
        float rate = winSent / secs;
        if (fps > 0 && rate >= fps * FULL_RATE) {
            return true;
        }
        return winBytes >= bytesPerFrame * winReceived *
                (rate < fps * STILL_RATE ? MOVING_SIZE_RATIO_AT_STILL_RATE : MOVING_SIZE_RATIO);
    }

    /**
     * The same, with the time the PC captured the frame, in the PC's own clock, and how long it took from
     * there to sending it (encoding, mostly; 0 if the PC doesn't tell).
     */
    public void onFrame(int lost, long arrivalMs, int captureMs, int hostMs) {
        captureTiming.onFrame(lost, captureMs, arrivalMs);
        int capture = captureMs - lastCaptureMs;
        // The gap between the two frames when they left the PC
        int sent = hostMs > 0 && lastHostMs > 0 ? capture + hostMs - lastHostMs : capture;
        lastCaptureMs = captureMs;
        lastHostMs = hostMs;
        arrived(lost, arrivalMs, Math.max(0, capture), Math.max(0, sent));
    }

    /** Whether the gap is a stop of the picture, and not the usual one of a still picture. */
    private boolean isPause(long gap) {
        if (gap < PAUSE_MS || gap > PAUSE_MAX_MS) {
            return false;
        }
        long before = Long.MAX_VALUE;
        for (int i = 0; i < Math.min(gapCount, GAPS_BEFORE); i++) {
            before = Math.min(before, gapsBefore[i]);
        }
        return gapCount == 0 || gap >= before * PAUSE_RATIO;
    }

    /** A new frame number. lost: frame numbers skipped since the previous one. */
    public void onFrame(int lost, long arrivalMs) {
        arrived(lost, arrivalMs, -1, -1);
    }

    /** captureGap, sentGap: what had passed on the PC between the two frames; -1 if unknown. */
    private void arrived(int lost, long arrivalMs, int captureGap, int sentGap) {
        lost = Math.max(0, lost);
        winReceived++;
        winSent += 1 + lost;
        if (lastArrivalMs != 0) {
            long gap = arrivalMs - lastArrivalMs;
            if (isPause(gap)) {
                synchronized (this) {
                    if (lastArrivalMs - firstArrivalMs >= START_MS) {
                        pauses++;
                        // Lost frames are the network's, whatever the PC did
                        if (lost > 0) {
                            pausesWithLoss++;
                        } else if (sentGap >= gap * FROM_PC_SHARE) {
                            pausesFromPc++;
                        }
                        longestPauseMs = Math.max(longestPauseMs, (int) gap);
                    }
                    keepPause(new Pause(System.currentTimeMillis() - gap, (int) gap, lost > 0, captureGap, sentGap));
                }
            }
            gapsBefore[gapCount++ % GAPS_BEFORE] = gap;
        } else {
            firstArrivalMs = arrivalMs;
        }
        lastArrivalMs = arrivalMs;
    }

    private void keepPause(Pause p) {
        longestPauses.add(p);
        if (longestPauses.size() > PAUSES_KEPT) {
            int shortest = 0;
            for (int i = 1; i < longestPauses.size(); i++) {
                if (longestPauses.get(i).ms < longestPauses.get(shortest).ms) {
                    shortest = i;
                }
            }
            longestPauses.remove(shortest);
        }
    }

    /** One stop of the picture. */
    static final class Pause {
        final long startedAt;
        final int ms;
        final boolean withLoss;
        /** What had passed on the PC between the two frames, when captured and when sent; -1 if unknown. */
        final int captureMs, sentMs;

        Pause(long startedAt, int ms, boolean withLoss, int captureMs, int sentMs) {
            this.startedAt = startedAt;
            this.ms = ms;
            this.withLoss = withLoss;
            this.captureMs = captureMs;
            this.sentMs = sentMs;
        }
    }

    /** Every piece of video, also when one frame comes in several. */
    public void onData(int bytes) {
        winBytes += bytes;
    }

    /**
     * About once a second. shown: frames the system says it showed in that time. Some systems tell
     * it in batches, so one second can say 79 and the next 45 with a steady 62 (Poco X6 Pro): each
     * value is averaged with the previous second, and the session's figure uses the totals.
     */
    public void onWindow(float secs, int shown) {
        synchronized (this) {
            totalSec += secs;
        }
        // Longer windows hold a pause, which is counted on its own
        boolean counts = secs > 0 && secs <= 2f && winReceived > 0 && moving(secs);
        captureTiming.endWindow(counts);
        if (counts) {
            synchronized (this) {
                sentHist[bin(winSent / secs)]++;
                recentSent[movingWindows++ % ENDING_MAX_SECONDS] = bin(winSent / secs);
                receivedHist[bin(winReceived / secs)]++;
                shownHist[bin((shown + prevShown) / (secs + prevShownSecs))]++;
                movingReceived += winReceived;
                movingShown += shown;
                // Some systems tell in batches: one second alone may be waiting for the next
                if (shown == 0 && prevShown == 0) {
                    silentWindows++;
                }
                movingSec += secs;
            }
        }
        boolean usable = secs > 0 && secs <= 2f;
        prevShown = usable ? shown : 0;
        prevShownSecs = usable ? secs : 0f;
        winReceived = 0;
        winSent = 0;
        winBytes = 0;
    }

    /** The system didn't tell which frames it showed, or only at times. */
    public synchronized boolean shownUnknown() {
        return silentWindows > movingWindows * SILENT_SHARE;
    }

    private static int bin(float fps) {
        return Math.min(FPS_MAX, Math.round(fps));
    }

    /** Median of the last moving seconds, under the lock. */
    private int lastSent(int seconds) {
        int[] last = new int[Math.min(movingWindows, seconds)];
        for (int i = 0; i < last.length; i++) {
            last[i] = recentSent[(movingWindows - 1 - i) % ENDING_MAX_SECONDS];
        }
        Arrays.sort(last);
        return last[last.length / 2];
    }

    public synchronized Summary summary() {
        Summary s = new Summary();
        s.movingSec = Math.round(movingSec);
        s.totalSec = Math.round(totalSec);
        s.sentFps = Math.round(SessionStats.histPercentile(sentHist, 0.5f, MIN_SECONDS));
        s.sentHighFps = Math.round(SessionStats.histPercentile(sentHist, 0.9f, MIN_SECONDS));
        if (movingWindows >= MIN_SECONDS) {
            s.recentSentFps = lastSent(RECENT_SECONDS);
            s.endingSentFps = lastSent(Math.min(ENDING_MAX_SECONDS, Math.max(RECENT_SECONDS, movingWindows / 10)));
        }
        s.receivedFps = Math.round(SessionStats.histPercentile(receivedHist, 0.5f, MIN_SECONDS));
        if (s.receivedFps >= 0 && movingReceived > 0) {
            s.shownFps = shownUnknown() ? 0 :
                    Math.round(s.receivedFps * Math.min(1f, (float) movingShown / movingReceived));
        }
        s.receivedLowFps = Math.round(SessionStats.histPercentile(receivedHist, 0.1f, MIN_SECONDS));
        s.shownLowFps = Math.round(SessionStats.histPercentile(shownHist, 0.1f, MIN_SECONDS));
        if (s.shownLowFps > 0 && shownUnknown()) {
            s.shownLowFps = 0;
        }
        if (s.receivedLowFps >= 0) {
            int min = 0;
            while (receivedHist[min] == 0) {
                min++;
            }
            s.receivedMinFps = min;
        }
        s.pauses = pauses;
        s.pausesWithLoss = pausesWithLoss;
        s.longestPauseMs = longestPauseMs;
        s.longestPauses = new ArrayList<>(longestPauses);
        s.capture = captureTiming.summary();
        // Without the PC's times (old hosts) every pause would look like its own
        s.pausesFromPc = s.capture.frames > 0 ? pausesFromPc : -1;
        return s;
    }

    /** Only numbers; -1 where unknown (older versions, or too little moving picture). */
    public static final class Summary {
        /** Seconds with a moving picture, the ones behind the fps below. */
        public int movingSec;
        /** All the seconds measured, still picture included. */
        public int totalSec;
        /** Per second that the PC sent: median, and the start of the best 10 %. */
        public int sentFps = -1, sentHighFps = -1;
        /** Median of the last 30 moving seconds: the game itself, after menus and loading. */
        public int recentSentFps = -1;
        /** The same for the closing stretch, which grows with the session. See {@link #endingFps()}. */
        int endingSentFps = -1;
        /** Received per second (median), and the share of it that was shown (0 when the system doesn't report it). */
        public int receivedFps = -1, shownFps = -1;
        /** Received: the worst second, and the limit of the worst 10 % of them. */
        public int receivedMinFps = -1, receivedLowFps = -1;
        /** Shown: the limit of the worst 10 %; 0 when the system doesn't report it. */
        public int shownLowFps = -1;
        /** Gaps of PAUSE_MS or more between frames, and how many came with lost frames. */
        public int pauses = -1, pausesWithLoss, longestPauseMs;
        /** Pauses without lost frames that were already there when they left the PC; -1 if unknown. */
        public int pausesFromPc = -1;
        /** The longest pauses in the order they happened. Only for the report of the last stream. */
        List<Pause> longestPauses = new ArrayList<>();
        /** Whether uneven frames come from the PC or from the way here. Only for the report too. */
        CaptureTiming.Summary capture = new CaptureTiming.Summary();

        /** What the PC sent in the closing stretch; -1 if unknown (a long session saved by an older version). */
        public int endingFps() {
            return endingSentFps < 0 && movingSec <= ENDING_IS_RECENT_SEC ? recentSentFps : endingSentFps;
        }

        public JSONObject toJson() throws JSONException {
            return new JSONObject().put("sec", movingSec).put("total", totalSec).put("sent", sentFps).put("senthigh", sentHighFps)
                    .put("sentlast", recentSentFps).put("sentend", endingSentFps)
                    .put("rx", receivedFps).put("sh", shownFps)
                    .put("rxmin", receivedMinFps).put("rxlow", receivedLowFps).put("shlow", shownLowFps)
                    .put("pauses", pauses).put("ploss", pausesWithLoss).put("ppc", pausesFromPc).put("pmax", longestPauseMs);
        }

        /** toJson() plus the time of the longest pauses and the pace, which the history of sessions doesn't need. */
        public JSONObject toJsonWithTimes() throws JSONException {
            JSONArray list = new JSONArray();
            for (Pause p : longestPauses) {
                list.put(new JSONArray().put(p.startedAt).put(p.ms).put(p.withLoss).put(p.captureMs).put(p.sentMs));
            }
            JSONObject o = toJson().put("plist", list);
            return capture.frames > 0 ? o.put("capture", capture.toJson()) : o;
        }

        public static Summary fromJson(JSONObject j) {
            Summary s = new Summary();
            if (j != null) {
                s.movingSec = j.optInt("sec");
                s.totalSec = j.optInt("total");
                s.sentFps = j.optInt("sent", -1);
                s.sentHighFps = j.optInt("senthigh", -1);
                s.recentSentFps = j.optInt("sentlast", -1);
                s.endingSentFps = j.optInt("sentend", -1);
                s.receivedFps = j.optInt("rx", -1);
                s.shownFps = j.optInt("sh", -1);
                s.receivedMinFps = j.optInt("rxmin", -1);
                s.receivedLowFps = j.optInt("rxlow", -1);
                s.shownLowFps = j.optInt("shlow", -1);
                s.pauses = j.optInt("pauses", -1);
                s.pausesWithLoss = j.optInt("ploss");
                s.pausesFromPc = j.optInt("ppc", -1);
                s.longestPauseMs = j.optInt("pmax");
                s.capture = CaptureTiming.Summary.fromJson(j.optJSONObject("capture"));
                JSONArray list = j.optJSONArray("plist");
                for (int i = 0; list != null && i < list.length(); i++) {
                    JSONArray p = list.optJSONArray(i);
                    if (p != null) {
                        s.longestPauses.add(new Pause(p.optLong(0), p.optInt(1), p.optBoolean(2),
                                p.optInt(3, -1), p.optInt(4, -1)));
                    }
                }
            }
            return s;
        }

        /** "21:58:30 412 ms (lost frames), 22:01:07 150 ms (PC: 148 captured, 150 sent)", in the device's time; "" without pauses. */
        public String pauseTimes() {
            StringBuilder sb = new StringBuilder();
            for (Pause p : longestPauses) {
                sb.append(sb.length() > 0 ? ", " : "")
                        .append(String.format(Locale.US, "%tT %d ms", p.startedAt, p.ms))
                        .append(p.withLoss ? " (lost frames)" : pausesFromPc >= 0 && p.captureMs >= 0 ?
                                String.format(Locale.US, " (PC: %d captured, %d sent)", p.captureMs, p.sentMs) : "");
            }
            return sb.toString();
        }

        /** Where uneven frames come from, for the report; "" if unknown. */
        public String paceText() {
            return capture.text();
        }

        /** For the report, in English like the rest of it; "" if there is nothing to say. */
        public String text() {
            StringBuilder sb = new StringBuilder();
            if (sentFps >= 0) {
                sb.append(String.format(Locale.US,
                        "moving picture (%d of %d s): PC sent %d fps (median; %d in the best 10%%, %d in the last 30 s), received %d in the worst 10%% and %d in the worst second",
                        movingSec, totalSec, sentFps, sentHighFps, recentSentFps, receivedLowFps, receivedMinFps));
                if (shownLowFps > 0) {
                    sb.append(", shown ").append(shownLowFps).append(" in the worst 10%");
                }
                if (movingSec > ENDING_IS_RECENT_SEC && endingSentFps >= 0) {
                    sb.append(", PC sent ").append(endingSentFps).append(" in the last tenth");
                }
                sb.append("; ");
            } else if (totalSec > 0) {
                sb.append("moving picture: only ").append(movingSec).append(" of ").append(totalSec).append(" s; ");
            }
            if (pauses >= 0) {
                sb.append(pauses).append(" pauses of ").append(PAUSE_MS).append(" ms or more");
                if (pauses > 0) {
                    sb.append(" (longest ").append(longestPauseMs).append(" ms, ")
                            .append(pausesWithLoss).append(" with lost frames");
                    if (pausesFromPc >= 0) {
                        sb.append(", ").append(pausesFromPc).append(" already on the PC");
                    }
                    sb.append(')');
                }
            }
            return sb.toString();
        }
    }
}
