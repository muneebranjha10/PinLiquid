package com.pinliquid;
final class PremiumSpec {
    static final long REVEAL_MS=105, DOT_POP_MS=100, DOT_PEAK_MS=16, PRESS_IN_MS=125, PRESS_OUT_MS=125, ERROR_MS=325;
    static final float DOT_PEAK=1.40f, SCRIM=.40f, TINT=.25f, BLUR_PX=30f, SHAKE_PX=10f, SHAKE_CYCLES=4f;
    static final float DESIGN_W=360f, KEY_DIAMETER=66f, KEY_PITCH=89f, DIGIT_PT=35f, DOT_DIAMETER=6f, DOT_PITCH=22f;
    static final float LOCK_Y=.08f, LABEL_Y=.225f, DOT_Y=.31f, GRID_Y=.63f, EMERGENCY_Y=.93f;
    static final int DOT_SLOTS=6; // visual slots only; not the real PIN length or validation policy.
    static final float LIQUID=.85f, REFRACTION=.65f, SPECULAR=.18f;
    private PremiumSpec(){}
}
