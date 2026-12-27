package com.limelight.lunimbo.video;

/**
 * Times for the decoder that advance by exactly one frame each, instead of the moment each frame
 * arrived, and the way back from one to the other: every measurement needs the arrival.
 *
 * A Realtek TCL seems to work out the pace at which it takes frames out ("VideoClient: adjust
 * framerate" in its log). After going from 25 to 60 fps it at times stayed at 25, 48 or 50, and
 * about 420 ms of frames piled up. This is to find out whether it goes by these times.
 *
 * With fewer frames than requested they fall behind the clock, and with more they get ahead, so
 * they are no use as the time to show a frame. The thread that receives the video writes and others
 * read, hence synchronized.
 */
public final class RegularMarks {
    /** Seconds of frames: Android tells which ones it showed in batches. */
    static final int SIZE = 512;

    private final double frameUs;
    private final long[] arrivals = new long[SIZE];
    private long firstUs, count;

    public RegularMarks(float fps) {
        frameUs = 1_000_000.0 / fps;
    }

    /** The time to give the decoder for the next frame. */
    public synchronized long next(long arrivalUs) {
        if (count == 0) {
            firstUs = arrivalUs;
        }
        arrivals[(int) (count % SIZE)] = arrivalUs;
        return mark(count++);
    }

    /** When the frame with that time arrived; the same time if it isn't one of the latest. */
    public synchronized long arrival(long markUs) {
        long n = Math.round((markUs - firstUs) / frameUs);
        if (n < 0 || n >= count || n < count - SIZE || mark(n) != markUs) {
            return markUs;
        }
        return arrivals[(int) (n % SIZE)];
    }

    private long mark(long n) {
        return firstUs + Math.round(n * frameUs);
    }
}
