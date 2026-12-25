package com.limelight.lunimbo.video;

/**
 * Keeps 4K streams on 3840x2160. Many TVs also offer 4096x2160 (cinema 4K), and since it's larger
 * than the stream it used to win: the NVIDIA Shield sent 4096x2160 to the TV with "4K" selected
 * (moonlight-stream/moonlight-android#1303). On other boxes that change also recreates the surface
 * while the decoder starts, and the stream fails.
 */
public final class Uhd4kMode {
    public static final int WIDTH = 3840;
    public static final int HEIGHT = 2160;

    private Uhd4kMode() {}

    /**
     * Whether a display mode is wider than 3840 for no benefit: the stream fits in 3840x2160 and
     * the screen has that mode at the same refresh rate or a higher one.
     *
     * @param bestUhdHz highest refresh rate the screen offers at 3840x2160, 0 if it has no such mode
     */
    public static boolean isNeedlesslyWide(int modeWidth, float modeHz, int streamWidth, int streamHeight,
                                           float bestUhdHz) {
        return modeWidth > WIDTH &&
                streamWidth <= WIDTH && streamHeight <= HEIGHT &&
                bestUhdHz + 0.01f >= modeHz;
    }
}
