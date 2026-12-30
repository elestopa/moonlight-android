package com.limelight.lunimbo.video;

import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;

/**
 * How many frames "Prefer lowest latency" loses because the next one is handed over for the same
 * refresh of the screen: Android shows the newer one. It says whether {@link OneFramePerRefresh}
 * would be noticed in this stream, with the PC, the network and the decoder it really had.
 *
 * While preparing the device it feeds {@link SyncTrials} with the same refreshes, also for "Balanced"
 * where it isn't synced: without breaks until there is enough, and then nothing more in that stream.
 * Not in every stream: on a Honor Pad X9a at 120 fps in Balanced, looking half of the time dropped
 * about 1 frame of 100 more (6.1 against 5.1 %, 3 runs of 4 minutes each).
 *
 * It only looks. The frames go out exactly as without it. Asking Android for every refresh isn't
 * free, so it does it for a while now and then (Android 13+).
 */
public final class SharedRefreshes {
    static final long FIRST_MS = 20_000, ON_MS = 15_000, OFF_MS = 45_000;
    /** Compared video that is enough, over the 2 minutes it needs, and when to give up without it. */
    public static final int ENOUGH_SEC = 180;
    private static final long CHECK_MS = 5_000, GIVE_UP_MS = 8 * 60_000;

    private final Count count;
    private final SyncTrials trials;
    private final VsyncClock clock;
    private final HandlerThread thread = new HandlerThread("Video - Refreshes", Process.THREAD_PRIORITY_DISPLAY);
    private volatile boolean looking, ended;

    /** @param trials null if the device isn't being prepared */
    public SharedRefreshes(float streamFps, SyncTrials trials) {
        this.trials = trials;
        count = new Count(streamFps);
        clock = new VsyncClock(new VsyncClock.Listener() {
            @Override
            public boolean active() {
                return looking && !ended;
            }

            @Override
            public long fallbackPeriodNs() {
                return 16_666_667L;
            }

            @Override
            public void onVsync(long frameTimeNs) {}
        });
    }

    /** Nothing happens before Android 13. */
    public void start() {
        if (Build.VERSION.SDK_INT < 33) {
            return;
        }
        thread.start();
        final Handler handler = new Handler(thread.getLooper());
        if (trials != null) {
            handler.postDelayed(() -> {
                looking = true;
                clock.start(handler, false, 0);
                stopWhenEnough(handler, GIVE_UP_MS);
            }, FIRST_MS);
            return;
        }
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                looking = !looking;
                if (looking) {
                    clock.start(handler, false, 0);
                } else {
                    clock.stop();
                }
                handler.postDelayed(this, looking ? ON_MS : OFF_MS);
            }
        }, FIRST_MS);
    }

    private void stopWhenEnough(Handler handler, long leftMs) {
        handler.postDelayed(() -> {
            if (trials.seconds() >= ENOUGH_SEC || leftMs <= CHECK_MS) {
                looking = false;
                clock.stop();
            } else {
                stopWhenEnough(handler, leftMs - CHECK_MS);
            }
        }, CHECK_MS);
    }

    public void stop() {
        ended = true;
        // Also takes the callback with it
        thread.quit();
    }

    /** A frame is handed over to be shown at once. Renderer thread only. */
    public void onRelease(long arrivalNs, long nowNs) {
        VsyncClock.Refresh next = onDecoded(arrivalNs, nowNs);
        if (next == null) {
            count.gap();
        } else {
            count.add(nowNs, next.presentNs, next.deadlineNs, next.periodNs);
        }
    }

    /** A frame is out of the decoder, to be shown who knows when. Renderer thread only. */
    public VsyncClock.Refresh onDecoded(long arrivalNs, long nowNs) {
        VsyncClock.Refresh next = looking ? clock.fresh(nowNs) : null;
        if (trials == null) {
            return next;
        }
        if (next == null) {
            trials.gap();
        } else {
            trials.add(arrivalNs, nowNs, next.presentNs, next.deadlineNs, next.periodNs);
        }
        return next;
    }

    /** Of the frames looked at; -1 if there were too few to tell. */
    public float percent() {
        return count.percent();
    }

    public int frames() {
        return count.frames();
    }

    /** Pure logic, no Android calls, so it can be unit tested. */
    static final class Count {
        /** From the release to the buffer being ready for the system to take, as in OneFramePerRefresh. */
        private static final long MARGIN_NS = 1_000_000L;
        /** A few seconds: half of the first look at 120 fps. */
        static final int MIN_FRAMES = 900;

        private final long streamPeriodNs;
        private long lastNs;
        private int frames, lost;

        Count(float streamFps) {
            streamPeriodNs = (long) (1e9 / Math.max(1f, streamFps));
        }

        /** What came before says nothing about the next frame. */
        synchronized void gap() {
            lastNs = 0;
        }

        synchronized void add(long nowNs, long presentNs, long deadlineNs, long periodNs) {
            if (periodNs > streamPeriodNs + streamPeriodNs / 20) {
                // More frames than refreshes: some have to go whatever is done
                lastNs = 0;
                return;
            }
            long ready = nowNs + MARGIN_NS;
            long k = deadlineNs >= ready ? 0 : (ready - deadlineNs + periodNs - 1) / periodNs;
            long refresh = presentNs + k * periodNs;
            if (lastNs != 0) {
                frames++;
                if (refresh - lastNs < periodNs / 2) {
                    lost++;
                }
            }
            lastNs = refresh;
        }

        synchronized float percent() {
            return frames >= MIN_FRAMES ? 100f * lost / frames : -1;
        }

        synchronized int frames() {
            return frames;
        }
    }
}
