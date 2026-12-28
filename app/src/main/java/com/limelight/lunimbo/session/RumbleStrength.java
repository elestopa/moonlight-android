package com.limelight.lunimbo.session;

/** How strong the gamepad vibrates, as a percentage of what the game asks for. */
public final class RumbleStrength {
    private RumbleStrength() {}

    /** @param motor unsigned, as it comes from the PC: 0 to 65535 in a short */
    public static short scale(short motor, int percent) {
        if (percent >= 100) {
            return motor;
        }
        return (short) ((motor & 0xffff) * Math.max(0, percent) / 100);
    }
}
