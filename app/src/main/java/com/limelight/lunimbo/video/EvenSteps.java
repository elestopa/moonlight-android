package com.limelight.lunimbo.video;

import java.util.ArrayDeque;
import java.util.Arrays;

/**
 * For "Prefer lowest latency" when the PC sends two frames for each refresh of the screen (120 fps
 * on a 60 Hz TV). Android shows the newest frame at each refresh. A frame that comes a bit early or
 * late around that moment makes the picture move 1 or 3 frames instead of 2, and that is seen as
 * stutter: about one refresh in four on a Fire TV.
 *
 * It always measures how even the steps are. With the option on, it also evens them out: a frame
 * that comes after the one that is due is held until the next refresh, unless the due one would be
 * too old by then. Then the newest is shown, as Android does. That limit is what keeps the added
 * delay small.
 *
 * To know when Android picks the frame it needs no vsync API (Android 9 gives too little): it learns
 * the rhythm of the screen from the times the frames were shown at, and how long before that a frame
 * can be handed over from the shortest wait seen. While it doesn't know, it holds nothing.
 *
 * Pure logic, no Android calls, so it can be unit tested. The renderer thread offers and polls the
 * frames and the listener's reports the shown ones, hence synchronized.
 */
public final class EvenSteps {
    /**
     * The due frame can have been ready this long before the refresh; if longer, on to the newest.
     * The PC sends 120.00 fps and a "60 Hz" TV box may refresh at 59.94, so the frames slide along the
     * refresh and every 8 to 9 s one has to be skipped. What is over one frame (8.3 ms) is the margin
     * that makes it a single skip: with less than the usual jitter, it goes back and forth for
     * seconds. Measured with a real game on a Fire TV: 30% of uneven steps without holding, 15% with
     * 12 ms, 3% with 16 ms and 2.5 ms more delay.
     */
    static final long MAX_AGE_NS = 16_000_000L;
    /** Held frames go out this long after the refresh has taken its frame. */
    static final long GUARD_NS = 1_000_000L;
    /** Frames held at most. A decoder has few buffers to spare. */
    static final int MAX_HELD = 2;

    private static final int RING = 128;
    private static final int WAITS = 1024;
    /** Shown frames needed before trusting what was learned, 2 s at 60 Hz. */
    static final int LEARN_FRAMES = 120;
    /** The few shortest waits could be a mistake of the clock. */
    private static final int WAITS_IGNORED = 2;
    /** Nothing shown for this long: the screen may have changed meanwhile. */
    private static final long STALE_NS = 500_000_000L;
    private static final int LOST_FRAMES = 8;

    private static final class Frame {
        final int index;
        final long ptsUs, seq;

        Frame(int index, long ptsUs, long seq) {
            this.index = index;
            this.ptsUs = ptsUs;
            this.seq = seq;
        }
    }

    /** How the picture moved from one refresh to the next. */
    public static final class Counters {
        /** Refreshes that moved 2 frames, fewer, or more. */
        public int even, shorter, longer;
        /** Frames handed over, and how many of them were held first. */
        public int frames, held;

        public float unevenPercent() {
            int all = even + shorter + longer;
            return all > 0 ? 100f * (shorter + longer) / all : 0f;
        }

        void clear() {
            even = shorter = longer = frames = held = 0;
        }

        Counters copy() {
            Counters c = new Counters();
            c.even = even;
            c.shorter = shorter;
            c.longer = longer;
            c.frames = frames;
            c.held = held;
            return c;
        }
    }

    private final boolean hold;
    private final double nominalNs;

    // What each frame was, by its number: when it was ready, handed over, and its PTS
    private final long[] pts = new long[RING], ready = new long[RING], released = new long[RING];
    private long nextSeq;
    private long newestReleased = -1, onScreen = -1;
    private final ArrayDeque<Frame> held = new ArrayDeque<>();
    private final ArrayDeque<Frame> out = new ArrayDeque<>();

    // The rhythm of the screen
    private double periodNs;
    private double gridNs;
    private double errorNs;
    private int shownCount, lost;
    private long lastShownNs, lastShownSeq = -1;
    private final long[] waits = new long[WAITS];
    private int waitCount;
    private long shortestWaitNs;

    // When Android will pick a frame next, and when it last did
    private double nextPickNs;
    private long lastPickNs;
    private long polledPtsUs;

    private final Counters window = new Counters(), total = new Counters();

    /** Two frames per refresh, or close: with any other ratio the steps can't all be the same. */
    public static boolean fits(float streamFps, float displayHz) {
        return displayHz > 0 && Math.abs(streamFps / displayHz - 2) < 0.05f;
    }

    public EvenSteps(boolean hold, float displayHz) {
        this.hold = hold;
        nominalNs = 1e9 / displayHz;
        periodNs = nominalNs;
    }

    public boolean holds() {
        return hold;
    }

    /** The decoder was flushed: its buffers are gone. What was learned about the screen stays. */
    public synchronized void reset() {
        held.clear();
        out.clear();
        lastShownSeq = -1;
        onScreen = newestReleased;
        nextPickNs = 0;
    }

    /** It knows the rhythm of the screen and holds frames when needed. */
    public synchronized boolean active(long nowNs) {
        return hold && learned() && nowNs - lastShownNs < STALE_NS;
    }

    private boolean learned() {
        return shownCount >= LEARN_FRAMES && errorNs < periodNs / 32;
    }

    /** A decoded frame. Take from {@link #poll} what has to be handed over now. */
    public synchronized void offer(int index, long ptsUs, long nowNs) {
        long seq = nextSeq++;
        int slot = (int) (seq % RING);
        pts[slot] = ptsUs;
        ready[slot] = nowNs;
        released[slot] = 0;
        held.add(new Frame(index, ptsUs, seq));
        window.frames++;
        total.frames++;

        boolean active = active(nowNs);
        if (active) {
            followScreen(nowNs);
        }
        if (!active || !mustWait(seq)) {
            // Anything older that was waiting goes out first; the system shows the newest
            sendHeldUpTo(seq);
        } else {
            window.held++;
            total.held++;
            if (held.size() > MAX_HELD) {
                sendHeldUpTo(held.peek().seq);
            }
        }
    }

    /** A decoded frame that was discarded because a newer one was ready. */
    public synchronized void skip(long ptsUs, long nowNs) {
        int slot = (int) (nextSeq++ % RING);
        pts[slot] = ptsUs;
        ready[slot] = nowNs;
        released[slot] = 0;
    }

    /** Buffer index to hand over now, or -1. */
    public synchronized int poll(long nowNs) {
        if (!held.isEmpty()) {
            if (!active(nowNs)) {
                sendHeldUpTo(Long.MAX_VALUE);
            } else {
                followScreen(nowNs);
                if (nowNs - lastPickNs >= GUARD_NS) {
                    while (!held.isEmpty() && !mustWait(held.peek().seq)) {
                        sendHeldUpTo(held.peek().seq);
                    }
                }
            }
        }
        Frame f = out.poll();
        if (f == null) {
            return -1;
        }
        released[(int) (f.seq % RING)] = nowNs;
        newestReleased = Math.max(newestReleased, f.seq);
        polledPtsUs = f.ptsUs;
        return f.index;
    }

    /** PTS of the last frame poll() gave. Renderer thread only. */
    public synchronized long polledPtsUs() {
        return polledPtsUs;
    }

    private void sendHeldUpTo(long seq) {
        while (!held.isEmpty() && held.peek().seq <= seq) {
            out.add(held.poll());
        }
    }

    private boolean mustWait(long seq) {
        if (onScreen < 0) {
            return false;
        }
        long due = onScreen + 2;
        if (seq <= due) {
            return false;
        }
        return nextSeq - due < RING && nextPickNs - ready[(int) (due % RING)] <= MAX_AGE_NS;
    }

    /** Android has picked a frame since the last time: that one is on screen, and now the next is due. */
    private void followScreen(long nowNs) {
        if (nextPickNs != 0 && nowNs < nextPickNs) {
            return;
        }
        onScreen = newestReleased;
        double first = gridNs - shortestWaitNs;
        double last = first + Math.floor((nowNs - first) / periodNs) * periodNs;
        // The rhythm is corrected all the time: don't count the same refresh twice
        nextPickNs = last + periodNs;
        if (lastPickNs != 0 && nextPickNs - lastPickNs < periodNs * 1.5 && nextPickNs - nowNs < periodNs / 4) {
            nextPickNs += periodNs;
        }
        lastPickNs = (long) (nextPickNs - periodNs);
    }

    /** The time has to be real, not the requested one repeated by Android. */
    public synchronized void onShown(long ptsUs, long shownNs) {
        long seq = find(ptsUs);
        if (seq < 0 || shownNs <= lastShownNs) {
            return;
        }
        countStep(seq, shownNs);
        learn(seq, shownNs);
        lastShownSeq = seq;
        lastShownNs = shownNs;
    }

    private void countStep(long seq, long shownNs) {
        if (lastShownSeq < 0 || seq <= lastShownSeq) {
            return;
        }
        long refreshes = Math.round((shownNs - lastShownNs) / periodNs);
        // After a pause of the PC there is nothing to compare
        if (refreshes < 1 || refreshes > 4) {
            return;
        }
        long extra = seq - lastShownSeq - 2 * refreshes;
        for (Counters c : new Counters[]{window, total}) {
            if (extra == 0) {
                c.even++;
            } else if (extra < 0) {
                c.shorter++;
            } else {
                c.longer++;
            }
        }
    }

    private void learn(long seq, long shownNs) {
        if (shownCount == 0) {
            gridNs = shownNs;
            errorNs = 0;
        } else {
            double refreshes = Math.rint((shownNs - gridNs) / periodNs);
            double error = shownNs - (gridNs + refreshes * periodNs);
            gridNs += refreshes * periodNs + error * 0.1;
            periodNs += error * 0.0025;
            periodNs = Math.max(nominalNs * 0.99, Math.min(nominalNs * 1.01, periodNs));
            errorNs += (Math.abs(error) - errorNs) / 32;
            lost = Math.abs(error) > periodNs / 4 ? lost + 1 : 0;
            if (lost >= LOST_FRAMES) {
                // The screen changed its rhythm: start again
                shownCount = lost = waitCount = 0;
                periodNs = nominalNs;
                nextPickNs = 0;
                return;
            }
        }
        shownCount++;
        long handed = released[(int) (seq % RING)];
        if (handed != 0) {
            waits[waitCount++ % WAITS] = shownNs - handed;
        }
        if (waitCount > WAITS_IGNORED && (waitCount <= LEARN_FRAMES || waitCount % 60 == 0)) {
            long[] sorted = Arrays.copyOf(waits, Math.min(waitCount, WAITS));
            Arrays.sort(sorted);
            shortestWaitNs = sorted[WAITS_IGNORED];
        }
    }

    private long find(long ptsUs) {
        for (long seq = nextSeq - 1; seq >= 0 && nextSeq - seq <= RING; seq--) {
            if (pts[(int) (seq % RING)] == ptsUs) {
                return seq;
            }
        }
        return -1;
    }

    /** Refresh rate really measured, or 0 if not known yet. */
    public synchronized double measuredHz() {
        return learned() ? 1e9 / periodNs : 0;
    }

    /** Shortest time from handing a frame over to the time Android says it was shown at. */
    public synchronized long shortestWaitNs() {
        return shortestWaitNs;
    }

    /** Since the last call, for the log. */
    public synchronized Counters takeWindow() {
        Counters c = window.copy();
        window.clear();
        return c;
    }

    /** Whole stream. */
    public synchronized Counters total() {
        return total.copy();
    }
}
