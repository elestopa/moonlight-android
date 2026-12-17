package com.limelight.ui;

import com.limelight.binding.input.GameInputDevice;

public interface GameGestures {
    void toggleKeyboard();

    default void showGameMenu(GameInputDevice device){};

    // Select + Start + L1: the short shortcuts menu
    default void showShortcutsMenu(GameInputDevice device){ showGameMenu(device); };

    // Select + Start + R1, Ctrl+Alt+Shift+S
    default void toggleStatsOverlay(){};
}
