package com.limelight.lunimbo.stats;

import com.limelight.lunimbo.video.DecoderLoad;
import com.limelight.lunimbo.video.FrameFlow;
import com.limelight.lunimbo.video.SyncTrials;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * What the numbers of a finished stream say about it, for the messages in {@link SessionNotices}.
 * No Android calls, so it can be unit tested.
 */
final class SessionVerdict {
    private SessionVerdict() {}

    /**
     * The network delay moves enough for frames to arrive in bunches. "Lowest latency" shows them as they
     * come, so they look like stutter. Measured on a
     * Poco X6 Pro at 120 fps: smooth with 0 ms (home Wi-Fi), stutter with 6-7 ms (mobile data)
     * and with 59 ms (someone else's Wi-Fi); there Balanced looked smoother.
     */
    static boolean networkUneven(SessionStats.Session s) {
        return DecoderLoad.networkUneven(s.rttVarMs, s.fps);
    }

    /** Lowest latency on an uneven network. With real loss, or with LFR (it sets the pacing), it wouldn't help. */
    static boolean balancedWouldHelp(SessionStats.Session s) {
        return "latency".equals(s.pacing) && !s.lfr && moved(s) && networkUneven(s) &&
                s.lostPercent <= SessionStats.PC_FPS_MAX_LOST;
    }

    /** Shown of the frames received from which "lowest latency" loses more than anybody should have to see: 3 a second at 60. */
    static final float MISSED_RATIO = 0.95f;

    /**
     * Everything arrived in time and "lowest latency" still left out a few frames a second, too few for
     * {@link SessionDiagnosis} to call it a fault: on a Realtek TCL, 56 of 60 were shown and it looked
     * worse than Balanced, which showed them all. Only for devices where Balanced is the recommended
     * one: on a Fire TV it adds 40 ms or more.
     */
    static boolean balancedWouldShowMore(SessionStats.Session s) {
        return "latency".equals(s.pacing) && !s.lfr && moved(s) && !networkUneven(s) &&
                s.toScreen == 1 && s.displayHz >= s.fps * SessionStats.SCREEN_BELOW_FPS &&
                s.lostPercent <= SessionStats.PC_FPS_MAX_LOST && s.flow.receivedFps >= s.fps * FrameFlow.FULL_RATE &&
                s.flow.shownFps > 0 && s.flow.shownFps <= s.flow.receivedFps * MISSED_RATIO;
    }

    /** Frames lost for sharing a refresh from which it shows: 3-4 a second at 120 fps. */
    static final float SHARED_REFRESH_PERCENT = 3;

    /**
     * "One frame per refresh" would keep plenty of frames that Android threw away in this stream. Not on
     * an uneven network, where they come in bunches: Balanced is offered for that.
     */
    static boolean oneFramePerRefreshWouldHelp(SessionStats.Session s) {
        return "latency".equals(s.pacing) && !s.onePerRefresh && moved(s) && !networkUneven(s) &&
                s.sharedRefreshPercent >= SHARED_REFRESH_PERCENT &&
                // Worked out with the same frames, stretch by stretch: that says more
                (s.trials == null || !s.trials.isSmooth(SyncTrials.Mode.LATENCY));
    }

    /** Not offered below this: the picture would suffer more than the stutter bothers. */
    static final int LOWEST_BITRATE_KBPS = 10_000;
    /** Earlier streams on the same kind of connection that are looked at. */
    private static final int RECENT_ON_NETWORK = 2;

    /**
     * The bitrate to offer, in kbps, when the network keeps losing frames; 0 if there is nothing to
     * offer. One bad stream says little: on a Poco X6 Pro away from home the same Wi-Fi lost 9.6 %
     * at 57 Mbps for 3 minutes and 1.8 % for 26. So it must have happened before too, and never at a
     * bitrate as low as the one offered: there, lowering it didn't help.
     */
    static int lowerBitrate(List<SessionStats.Session> history, SessionStats.Session ended) {
        if (!networkLost(ended) || ended.bitrateKbps <= LOWEST_BITRATE_KBPS) {
            return 0;
        }
        int offer = Math.max(LOWEST_BITRATE_KBPS, ended.bitrateKbps * 6 / 10 / 1000 * 1000);
        int seen = 0;
        boolean before = false;
        for (int i = history.size() - 1; i >= 0; i--) {
            SessionStats.Session s = history.get(i);
            // The stream that just ended is already in the history, unless it was very short
            if (s.when == ended.when || s.bitrateKbps <= 0 || s.remote != ended.remote || !s.network.equals(ended.network)) {
                continue;
            }
            if (networkLost(s)) {
                if (s.bitrateKbps <= offer) {
                    return 0;
                }
                before |= seen < RECENT_ON_NETWORK;
            }
            seen++;
        }
        return before ? offer : 0;
    }

    private static boolean networkLost(SessionStats.Session s) {
        return moved(s) && s.lostPercent > SessionStats.PC_FPS_MAX_LOST && !deviceOverloaded(s);
    }

    /**
     * Android said little about the frames it showed, so latencyMs is only that of the few it told about. On
     * a Realtek TCL without the on-screen stats those are nearly all from menus, not from the game.
     */
    static boolean delayFromFewFrames(SessionStats.Session s) {
        return s.flow.shownFps == 0 && s.toScreen != 0;
    }

    /** The delay to judge this device by. The decode time counts every frame, whatever Android tells. */
    static float deviceDelayMs(SessionStats.Session s) {
        return delayFromFewFrames(s) ? s.decodeMs : Math.max(s.latencyMs, s.decodeMs);
    }

    /** This device can't keep up, and the frames that count as lost are its own ({@link DecoderLoad}). */
    static boolean deviceOverloaded(SessionStats.Session s) {
        return moved(s) && DecoderLoad.fallingBehind(deviceDelayMs(s), s.fps, s.rttVarMs);
    }

    /** An earlier stream has to hold the frame rate for this long to prove that the device can. */
    static final int KEPT_UP_SEC = 60;

    /**
     * This device has already played with the same video settings, or heavier in bitrate, without falling
     * behind, and at least as many times as it did fall behind. Then one stream with the frames piled up
     * doesn't mean that it can't: a TCL that plays 1440p60 well got stuck at about 420 ms when a test
     * jumped from 25 to 60 fps.
     */
    static boolean keptUpBefore(List<SessionStats.Session> history, SessionStats.Session ended) {
        int kept = 0, behind = 0;
        for (SessionStats.Session s : history) {
            // The stream that just ended is already in the history, unless it was very short
            if (s.when == ended.when || s.fps != ended.fps || !s.resolution.equals(ended.resolution) ||
                    !s.codec.equals(ended.codec) || !s.decoder.equals(ended.decoder)) {
                continue;
            }
            if (deviceOverloaded(s)) {
                behind++;
            } else if (s.flow.movingSec >= KEPT_UP_SEC && s.bitrateKbps >= ended.bitrateKbps &&
                    s.flow.receivedFps >= s.fps * FrameFlow.FULL_RATE && s.lostPercent <= SessionStats.PC_FPS_MAX_LOST &&
                    deviceDelayMs(s) > 0 && !DecoderLoad.slow(deviceDelayMs(s), s.fps)) {
                kept++;
            }
        }
        return kept > 0 && kept >= behind;
    }

    /** Arrival to screen from which more fps than the TV shows is clearly doing harm. */
    static final float HIGH_FPS_BAD_MS = 100;

    /**
     * More fps than the TV can show. On a Fire TV Stick 4K Max it lowers the delay (34 ms at 120,
     * about 60 at 60) and on a Realtek TCL it piles frames up (230 ms at 120, 66 at 60), so only
     * the delay measured on this one tells.
     */
    static boolean highFpsHurts(SessionStats.Session s, boolean tv) {
        return tv && s.fps >= 90 && s.displayHz >= 48 && s.displayHz < s.fps * SessionStats.SCREEN_BELOW_FPS &&
                moved(s) && !delayFromFewFrames(s) && s.latencyMs >= HIGH_FPS_BAD_MS &&
                (s.lostPercent <= SessionStats.PC_FPS_MAX_LOST || deviceOverloaded(s));
    }

    /**
     * More fps than the TV shows, without the harm of {@link #highFpsHurts}: some systems count only
     * the frames that really come out, so about 60 of 120 is what a 60 Hz TV gives, not a fault, and
     * asking for 120 can lower the delay (Fire TV Stick 4K Max: about 35 ms, and 63 at 60). A phone's
     * own screen is another matter: it can often go up to 120 Hz.
     */
    static boolean highFpsFineOnTv(SessionStats.Session s) {
        return highFpsMayHelpOnTv(s) &&
                // Fewer than the screen could show: something else is dropping them
                (s.flow.shownFps <= 0 || s.flow.shownFps >= s.displayHz * SessionStats.SCREEN_BELOW_FPS);
    }

    /** The same, however many frames are shown. */
    private static boolean highFpsMayHelpOnTv(SessionStats.Session s) {
        return s.panelLines == 0 && s.fps >= 90 && s.displayHz >= 48 &&
                s.displayHz < s.fps * SessionStats.SCREEN_BELOW_FPS &&
                !delayFromFewFrames(s) && s.latencyMs > 0 && s.latencyMs < HIGH_FPS_BAD_MS;
    }

    /**
     * A game that doesn't go over 60 fps: asking for 60 is worth a try, except where more lowers the delay.
     * Not if it goes higher at times: a median of 60 can hide a game that plays at 90 after loading.
     */
    static boolean worthTrying60(SessionStats.Session s) {
        return s.fps > 60 && s.flow.sentFps > 0 && s.flow.sentFps <= 62 &&
                !SessionDiagnosis.pcSendsMoreAtTimes(s) && !highFpsMayHelpOnTv(s);
    }

    /** Delay to win, in ms, for a higher frame rate to be worth reaching with frame generation. */
    static final float HIGH_FPS_GAIN_MS = 5;

    /**
     * The game fell short of a high frame rate that lowers the delay on this device, by its own streams at
     * the same resolution: on a Fire TV Stick 4K Max about 34 ms at 120 fps, and 60 at 60. Generating one
     * frame for each real one may get there, so not if even twice as many would be too few.
     *
     * @return the usual delay at that frame rate and at 60, or null if it isn't known or isn't lower
     */
    static float[] highFpsGain(List<SessionStats.Session> history, SessionStats.Session s) {
        if (s.fps < 90 || s.flow.sentFps <= 0 || s.flow.sentFps * 2 < s.fps * FrameFlow.FULL_RATE) {
            return null;
        }
        List<Float> high = new ArrayList<>(), at60 = new ArrayList<>();
        for (SessionStats.Session o : history) {
            // Without the wait for the screen there is nothing to compare
            if (o.latencyMs > 0 && o.toScreen == 1 && !delayFromFewFrames(o) && o.resolution.equals(s.resolution) &&
                    o.codec.equals(s.codec) && o.pacing.equals(s.pacing)) {
                if (o.fps == s.fps) {
                    high.add(o.latencyMs);
                } else if (o.fps >= 50 && o.fps <= 62) {
                    at60.add(o.latencyMs);
                }
            }
        }
        if (high.size() < SAME_SESSIONS || at60.size() < SAME_SESSIONS) {
            return null;
        }
        Collections.sort(high);
        Collections.sort(at60);
        float a = high.get(high.size() / 2), b = at60.get(at60.size() / 2);
        return a <= b - HIGH_FPS_GAIN_MS ? new float[]{a, b} : null;
    }

    /** HEVC below 1440p: on Realtek TVs it smears colours, so 60 fps alone isn't a good way back. */
    static boolean hevcBelow1440(SessionStats.Session s) {
        int[] size = parse(s.resolution);
        return s.codec.toUpperCase(Locale.ROOT).contains("HEVC") && size != null && Math.min(size[0], size[1]) < 1440;
    }

    /** Going to 1080p would lose sharpness. */
    static boolean above1080(SessionStats.Session s) {
        int[] size = parse(s.resolution);
        return size != null && Math.min(size[0], size[1]) > 1080;
    }

    static final int SAME_SESSIONS = 3;
    /** Below this there is little to win. */
    static final float WORTH_TRYING_120_MS = 45;

    /** A TV at 60 fps with a delay that 1080p at 120 could lower. The test decides, not this. */
    static boolean worthTrying120(List<SessionStats.Session> history, boolean suitable) {
        if (!suitable || history.isEmpty()) {
            return false;
        }
        SessionStats.Session last = history.get(history.size() - 1);
        List<Float> latency = new ArrayList<>();
        for (SessionStats.Session s : history) {
            if (s.sameContext(last) && s.pacing.equals(last.pacing) && s.latencyMs > 0 && !delayFromFewFrames(s)) {
                latency.add(s.latencyMs);
            }
        }
        // Without the wait for the screen there is no telling whether 120 lowers it
        if (last.toScreen == 0 || last.fps < 50 || last.fps > 62 || last.displayHz > 62 || latency.size() < SAME_SESSIONS) {
            return false;
        }
        Collections.sort(latency);
        return latency.get(latency.size() / 2) >= WORTH_TRYING_120_MS;
    }

    /**
     * A stream at 60 fps on an output that also has 120 Hz, with everything fine and each frame decoded
     * before the next one is due: worth measuring at 120, for less delay and a smoother picture.
     */
    static boolean worthTrying120Output(SessionStats.Session s) {
        return smoothAt60(s);
    }

    /** The same below 4K, at home: worth measuring at 4K60, for a sharper picture. */
    static boolean worthTrying4k(SessionStats.Session s) {
        int[] size = parse(s.resolution);
        return smoothAt60(s) && !s.remote && !"mobile".equals(s.network) &&
                size != null && Math.min(size[0], size[1]) < 2160;
    }

    private static boolean smoothAt60(SessionStats.Session s) {
        return s.fps >= 50 && s.fps <= 62 && s.flow.movingSec >= KEPT_UP_SEC && !networkUneven(s) &&
                s.lostPercent <= SessionStats.PC_FPS_MAX_LOST &&
                s.flow.receivedFps >= s.fps * FrameFlow.FULL_RATE &&
                s.decodeMs > 0 && s.decodeMs <= 1000f / s.fps;
    }

    /**
     * Decoding takes this many times what a frame lasts. An Amlogic TV box took 24 ms at 60 fps in H.264
     * (1.4 times), too little for {@link #deviceOverloaded}; a Realtek TCL that does well, 13 (0.8).
     */
    static final float SLOW_DECODER_FRAMES = 1.25f;

    /**
     * The decoder is slow for the frame rate, stream after stream, though it isn't falling behind. Another
     * codec may be faster here: only the test tells. Not counting uneven networks, where frames come in
     * bunches and wait for each other in the decoder.
     *
     * @return the usual decoding time in ms, or 0 if there is nothing to measure
     */
    static int slowDecoderMs(List<SessionStats.Session> history) {
        if (history.isEmpty()) {
            return 0;
        }
        SessionStats.Session last = history.get(history.size() - 1);
        List<Integer> decode = new ArrayList<>();
        for (SessionStats.Session s : history) {
            if (s.sameContext(last) && s.pacing.equals(last.pacing) && s.decoder.equals(last.decoder) &&
                    s.decodeMs > 0 && moved(s) && !networkUneven(s)) {
                decode.add(s.decodeMs);
            }
        }
        if (last.fps <= 0 || decode.size() < SAME_SESSIONS) {
            return 0;
        }
        Collections.sort(decode);
        // With an even number, the lower one of the middle: in doubt, say nothing
        int usual = decode.get((decode.size() - 1) / 2);
        return usual >= 1000f / last.fps * SLOW_DECODER_FRAMES ? usual : 0;
    }

    /**
     * 4K on a phone or tablet whose screen has far fewer lines: the 16:9 resolution that still
     * covers all of them, or null. On a Poco X6 Pro (2712x1220) 4K took 26 ms and the screen's
     * own resolution about 16.
     */
    static String enoughResolution(List<SessionStats.Session> history) {
        if (history.isEmpty()) {
            return null;
        }
        SessionStats.Session last = history.get(history.size() - 1);
        int[] size = parse(last.resolution);
        if (size == null || Math.min(size[0], size[1]) < 2160 || last.panelLines <= 0) {
            return null;
        }
        int same = 0;
        for (SessionStats.Session s : history) {
            // Not on an external screen, where panelLines is unknown
            if (s.resolution.equals(last.resolution) && s.panelLines == last.panelLines) {
                same++;
            }
        }
        if (same < SAME_SESSIONS) {
            return null;
        }
        return last.panelLines <= 1080 ? "1920x1080" : last.panelLines <= 1440 ? "2560x1440" : null;
    }

    private static int[] parse(String resolution) {
        try {
            String[] p = resolution.split("x");
            return new int[]{Integer.parseInt(p[0]), Integer.parseInt(p[1])};
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** Enough moving picture to say anything. */
    private static boolean moved(SessionStats.Session s) {
        return s.flow.movingSec >= SessionStats.PC_FPS_MIN_MOVING_SEC;
    }

    /** One message a day at most, besides the answer to the first try. */
    static final long QUIET_MS = 20L * 60 * 60 * 1000;

    static boolean quietOver(long lastMs, long nowMs) {
        return nowMs < lastMs || nowMs - lastMs >= QUIET_MS;
    }
}
