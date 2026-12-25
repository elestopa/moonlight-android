package com.limelight.binding.input.evdev;

public interface EvdevListener {
    public int BUTTON_LEFT = 1;
    public int BUTTON_MIDDLE = 2;
    public int BUTTON_RIGHT = 3;
    public int BUTTON_X1 = 4;
    public int BUTTON_X2 = 5;

    void mouseMove(int deltaX, int deltaY);
    void mouseButtonEvent(int buttonId, boolean down);
    void mouseVScroll(byte amount);
    void mouseHScroll(byte amount);
    void keyboardEvent(boolean buttonDown, short keyCode);
}
