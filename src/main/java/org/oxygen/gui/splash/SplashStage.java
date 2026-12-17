package org.oxygen.gui.splash;

final class SplashStage {

    private static final float[] BOUNDS = {0.0F, 0.12F, 0.32F, 0.68F, 0.84F, 0.94F, 0.995F};

    private static volatile int requested;

    private int phase = -1;
    private long phaseStarted;
    private float greatest;
    private float shown;

    static void advance(String state) {
        int next;
        if ("CONSTRUCTING".equals(state)) next = 1;
        else if ("PREINITIALIZATION".equals(state)) next = 2;
        else if ("INITIALIZATION".equals(state)) next = 3;
        else if ("POSTINITIALIZATION".equals(state)) next = 4;
        else if ("AVAILABLE".equals(state)) next = 5;
        else return;
        if (next > requested) requested = next;
    }

    void complete() {
        shown = 1.0F;
        greatest = 1.0F;
    }

    float sample(float localProgress, long now, float dt) {
        int next = requested;
        if (phase != next) {
            phase = next;
            phaseStarted = now;
        }
        float elapsed = Math.max(0L, now - phaseStarted) / 1.0e9F;
        float local = Math.max(0F, Math.min(1F, localProgress));
        float activity = Math.max(local * 0.70F,
                0.97F * (1.0F - (float) Math.exp(-elapsed / 14.0F)));
        float target = BOUNDS[phase] + (BOUNDS[phase + 1] - BOUNDS[phase]) * activity;
        if (requested == 0) {
            target = Math.max(target, local * 0.90F);
        }
        greatest = Math.max(greatest, target);

        float k = 1.0F - (float) Math.exp(-dt * 7.0F);
        shown += (greatest - shown) * k;
        if (shown > greatest) shown = greatest;
        return Math.max(0F, Math.min(1F, shown));
    }
}
