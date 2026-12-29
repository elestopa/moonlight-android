package com.limelight.lunimbo.stats;

import com.limelight.lunimbo.video.DecoderLoad;
import com.limelight.lunimbo.video.FrameFlow;

/**
 * What held a finished stream back: the network, the PC, this device or its screen. One answer for
 * the first try, the message after a bad stream and the button that shows the last one
 * ({@link SessionDiagnosisDialog}). When the numbers don't tell, it says so instead of guessing.
 * No Android calls, so it can be unit tested.
 */
final class SessionDiagnosis {
    private SessionDiagnosis() {}

    enum Cause {
        /** The decoder kept hanging. The restarts lose frames and stop the picture, so it looks like the network. */
        HANGS,
        /** Too little moving picture to say anything. */
        TOO_SHORT,
        /** The network and this device did fine, but it's too soon to say anything about the few fps from the PC. */
        EARLY,
        /** This device falls behind, on a steady network ({@link DecoderLoad}). */
        OVERLOADED,
        /** Frames lost and a slow device, and nothing tells which came first. */
        MIXED,
        NETWORK, PC, SCREEN, DEVICE,
        /** Nothing lost, but frames arrive in bunches and the frame pacing in use shows it. */
        UNEVEN_NETWORK,
        /** Pauses without lost frames: the game, the PC or the Wi-Fi. */
        UNCLEAR,
        /** The same, but most of them were already there when the frames left the PC... */
        PC_PAUSES,
        /** ...or came up on the way. */
        LATE_NETWORK,
        /** Few frames from the PC for most of it, but enough in the closing stretch: getting the game ready. */
        ENDED_WELL,
        /** Fine most of the time, with stretches of far fewer frames. */
        DIPS,
        /** A little below the fps requested. */
        ALMOST,
        SLOW, GOOD
    }

    /** Pauses that nobody would call going well... */
    static final int MIN_PAUSES = 3;
    /** ...if there is one this often: a few loading screens in a long stream are normal. */
    static final int SECONDS_PER_PAUSE = 120;
    /**
     * The worst 10 % of the seconds against the usual one. The median doesn't notice them: a game that
     * held 60 fps and at times fell to about 20 averaged 48, and still gave a median of 60.
     */
    static final float DIP_RATIO = 0.5f;
    /**
     * Latency from which it's worth trying another "Frame pacing". A Realtek TCL that is as good as it gets
     * averages 61-67 ms at 60 fps, with stretches of 75-78; a wrong setting gave 105 on a Fire TV.
     */
    static final float SLOW_LATENCY_MS = 85;

    /** Someone whose stream keeps stopping leaves soon, and the picture hardly moved. */
    static final int NETWORK_MIN_SEC = 10;

    /** The first one that fits, from the clearest to the least clear. */
    static Cause of(SessionStats.Session s) {
        FrameFlow.Summary f = s.flow;
        if (s.hangs > 0) {
            return Cause.HANGS;
        }
        if (f.sentFps <= 0 || f.movingSec < SessionStats.PC_FPS_MIN_MOVING_SEC) {
            // With this little, only a network that both loses plenty and stops shows without doubt
            if (f.totalSec >= NETWORK_MIN_SEC && s.lostPercent > SessionStats.PC_FPS_MAX_LOST &&
                    often(f.pausesWithLoss, f.totalSec)) {
                return lossCause(s);
            }
            return Cause.TOO_SHORT;
        }
        boolean lost = losesFrames(s);
        boolean aboveScreen = s.fps >= 90 && s.displayHz >= 48 && s.displayHz < s.fps * SessionStats.SCREEN_BELOW_FPS;
        if ((lost || aboveScreen) && SessionVerdict.deviceOverloaded(s)) {
            return Cause.OVERLOADED;
        }
        if (lost) {
            return lossCause(s);
        }
        if (SessionStats.pcFallsShort(s)) {
            return Cause.PC;
        }
        if (!SessionVerdict.highFpsFineOnTv(s) && f.shownFps > 0 && f.shownFps <= f.receivedFps * SessionStats.DEVICE_DROPS_RATIO) {
            return s.displayHz >= 50 && s.displayHz < s.fps * SessionStats.SCREEN_BELOW_FPS ? Cause.SCREEN : Cause.DEVICE;
        }
        if (SessionVerdict.balancedWouldHelp(s)) {
            return Cause.UNEVEN_NETWORK;
        }
        if (often(f.pauses, f.totalSec)) {
            return pauseCause(f);
        }
        // After the network, the screen and this device: a good ending doesn't hide those
        if (f.sentFps < s.fps * SessionStats.PC_FALLS_SHORT) {
            if (f.movingSec < SessionStats.PC_FPS_JUDGE_SEC) {
                return Cause.EARLY;
            }
            if (SessionStats.endedWell(s)) {
                return Cause.ENDED_WELL;
            }
        }
        if (f.receivedLowFps > 0 && f.receivedLowFps < f.sentFps * DIP_RATIO) {
            return Cause.DIPS;
        }
        if (f.sentFps < s.fps * 0.9f) {
            return Cause.ALMOST;
        }
        return !SessionVerdict.delayFromFewFrames(s) && s.latencyMs >= SLOW_LATENCY_MS ? Cause.SLOW : Cause.GOOD;
    }

    /** The picture kept stopping and it wasn't mostly the PC, whatever else this stream had. */
    static boolean stopsOnTheWay(SessionStats.Session s) {
        Cause pauses = pausesToo(s);
        return pauses != null && pauses != Cause.PC_PAUSES;
    }

    /** Who the pauses came from, for a stream whose main problem is another one; null if there were few. */
    static Cause pausesToo(SessionStats.Session s) {
        return often(s.flow.pauses, s.flow.totalSec) ? pauseCause(s.flow) : null;
    }

    /** Most of the pauses without lost frames have to come from the same side to name it. */
    static final float CLEAR_SHARE = 0.75f;

    private static Cause pauseCause(FrameFlow.Summary f) {
        int withoutLoss = f.pauses - f.pausesWithLoss;
        if (f.pausesFromPc < 0 || withoutLoss < MIN_PAUSES) {
            return Cause.UNCLEAR;
        }
        if (f.pausesFromPc >= withoutLoss * CLEAR_SHARE) {
            return Cause.PC_PAUSES;
        }
        return withoutLoss - f.pausesFromPc >= withoutLoss * CLEAR_SHARE ? Cause.LATE_NETWORK : Cause.UNCLEAR;
    }

    /** A slow device loses frames too, and then nothing tells which came first. */
    private static Cause lossCause(SessionStats.Session s) {
        return DecoderLoad.slow(SessionVerdict.deviceDelayMs(s), s.fps) ? Cause.MIXED : Cause.NETWORK;
    }

    /**
     * Many frames, or few but in cuts that show: on someone else's Wi-Fi a stream with 0.8 % lost
     * stopped 47 times in half an hour.
     */
    static boolean losesFrames(SessionStats.Session s) {
        return s.lostPercent > SessionStats.PC_FPS_MAX_LOST || often(s.flow.pausesWithLoss, s.flow.totalSec);
    }

    private static boolean often(int pauses, int totalSec) {
        return pauses >= MIN_PAUSES && (long) pauses * SECONDS_PER_PAUSE >= totalSec;
    }

    /** The best stretches against the usual one: above this the PC could clearly do more. */
    static final float PC_VARIES_RATIO = 1.25f;

    /**
     * The PC falls short, but part of the time it sent clearly more: loading, menus or another window in
     * front of the game look the same as a PC that can't. The best 10 % of the seconds, not the last ones,
     * so that leaving through a menu doesn't change the answer.
     */
    static boolean pcSendsMoreAtTimes(SessionStats.Session s) {
        return s.flow.sentHighFps >= s.fps * SessionStats.SCREEN_BELOW_FPS ||
                s.flow.sentFps > 0 && s.flow.sentHighFps >= s.flow.sentFps * PC_VARIES_RATIO;
    }

    /**
     * A clear fault that people should hear about, even if there was another kind of message that day. The
     * others may be on purpose, or don't tell the cause, so they wait for their turn.
     */
    static boolean isClearFault(Cause cause) {
        switch (cause) {
            case HANGS:
            case OVERLOADED:
            case MIXED:
            case NETWORK:
            case SCREEN:
            case DEVICE:
                return true;
            default:
                return false;
        }
    }

    /** Worth a message without being asked. The rest is only told on the first try or with the button. */
    static boolean isFault(Cause cause) {
        switch (cause) {
            case TOO_SHORT:
            case EARLY:
            case ENDED_WELL:
            case DIPS:
            case ALMOST:
            case SLOW:
            case GOOD:
                return false;
            default:
                return true;
        }
    }
}
