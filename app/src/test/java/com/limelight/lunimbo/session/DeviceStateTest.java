package com.limelight.lunimbo.session;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DeviceStateTest {
    @Test
    public void saysWhatSlowsAPhoneDown() {
        assertEquals("battery saver: off, worst thermal status: none", DeviceState.text(false, 0));
        assertEquals("battery saver: on, worst thermal status: severe (slows down a lot)", DeviceState.text(true, 3));
        assertEquals("battery saver: off, worst thermal status: unknown", DeviceState.text(false, -1));
    }
}
