package com.limelight.lunimbo.video;

import java.util.Locale;

/**
 * Frames this app handed to the screen against the ones it received, for the report. It says whether
 * missing frames were lost here or never arrived. The worst stretch is kept apart because a problem
 * that comes and goes disappears in the average. Not thread safe: the caller locks.
 */
public class DeliveryStats {
    /** Below this the PC is sending a still picture or a paused game, which says nothing. */
    private static final int MIN_RECEIVED_FPS = 10;

    private float totalSecs;
    private long totalReceived, totalReleased, totalDropped;
    private float worstReceivedFps, worstReleasedFps, worstSecs;

    public void onWindow(float secs, int received, int released, int dropped) {
        if (secs <= 0f || received < MIN_RECEIVED_FPS * secs) {
            return;
        }
        totalSecs += secs;
        totalReceived += received;
        totalReleased += released;
        totalDropped += dropped;
        float receivedFps = received / secs, releasedFps = released / secs;
        if (worstSecs == 0f || receivedFps - releasedFps > worstReceivedFps - worstReleasedFps) {
            worstReceivedFps = receivedFps;
            worstReleasedFps = releasedFps;
            worstSecs = secs;
        }
    }

    /** Empty if the stream was too short to measure. */
    public String text() {
        if (totalSecs <= 0f) {
            return "";
        }
        return String.format(Locale.US,
                "%.1f fps of %.1f received, %d dropped by the app; worst %.0f s: %.1f of %.1f",
                totalReleased / totalSecs, totalReceived / totalSecs, totalDropped,
                worstSecs, worstReleasedFps, worstReceivedFps);
    }
}
