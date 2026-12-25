package com.limelight.lunimbo.video;

/** The frame rate to report to Surface.setFrameRate(), which decides the screen's refresh rate. */
public final class SurfaceFrameRate {
    private SurfaceFrameRate() {}

    /** A refresh rate that shows every frame of the stream for the same time: 60 or 120 Hz for 60 fps. */
    public static boolean isGoodMatch(float refreshRate, float fps) {
        return refreshRate >= fps && Math.round(refreshRate) % fps <= 3;
    }

    /**
     * @param fps       stream frame rate
     * @param desiredHz refresh rate picked for the stream: usually the highest that suits it
     * @param currentHz refresh rate of the screen right now
     * @param mayReduce the user prefers the lowest refresh rate that suits the stream
     * @param tv        TVs may go black for a moment when they switch, so they stay where they are
     *                  if that already suits the stream
     */
    public static float choose(float fps, float desiredHz, float currentHz, boolean mayReduce, boolean tv) {
        // Android picks the lowest refresh rate that suits the value we report, so the true frame
        // rate asks for the lowest one. It's also the value to report if no refresh rate suits it:
        // Android may then pick one that avoids uneven pull-down (30 Hz for 60 fps on a 50 Hz screen).
        if (mayReduce || desiredHz < fps) {
            return fps;
        }
        if (tv) {
            return isGoodMatch(currentHz, fps) ? currentHz : fps;
        }
        // Pretend the stream runs at the refresh rate we picked, for the lowest display latency
        return desiredHz;
    }
}
