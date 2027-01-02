package com.limelight.binding.input;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

public class KeyboardTranslatorTest {
    @Test
    public void swapsLocationAndKeyCode() {
        assertArrayEquals(new int[] {0, 3, 1, 2}, KeyboardTranslator.invert(new int[] {0, 2, 3, 1}));
    }

    @Test
    public void keyCodesOutsideTheTableAreIgnored() {
        // HONOR keyboards report 501 and 745, above KeyEvent.getMaxKeyCode()
        assertArrayEquals(new int[] {0, 0, 1, 0}, KeyboardTranslator.invert(new int[] {0, 2, 745, 4}));
        assertArrayEquals(new int[] {0, 0, 0, 0}, KeyboardTranslator.invert(new int[] {0, -1, 501, 0}));
    }
}
