package com.seiji.tarantulaking.core.boss;

import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animation.AnimationController;

import java.util.function.IntSupplier;

/** Sample attack clips from the server's hit timer, including when tracking starts mid-attack. */
public final class BossAnimationController<T extends GeoEntity> extends AnimationController<T> {
    private final int blendTicks;
    private final IntSupplier actionFrame;
    private int lastFrame = -1;
    private double frameStart;

    public BossAnimationController(T boss, int blendTicks, IntSupplier actionFrame, AnimationStateHandler<T> handler) {
        super(boss, "main_controller", blendTicks, handler);
        this.blendTicks = blendTicks;
        this.actionFrame = actionFrame;
    }

    @Override
    protected double adjustTick(double tick) {
        // GeckoLib still needs its own clock for transitions, locomotion and death.
        double localTick = super.adjustTick(tick);
        int frame = actionFrame.getAsInt();
        if (frame != lastFrame) {
            if ((frame < 0) != (lastFrame < 0)) {
                transitionLength(frame < 0 ? blendTicks : 0);
            }
            lastFrame = frame;
            frameStart = tick;
        }
        if (frame < 0 || getAnimationState() != State.RUNNING) {
            return localTick;
        }
        // Smooth between packets without running through the rest of the clip on a slow server.
        return frame + Math.max(0, Math.min(0.999, tick - frameStart));
    }
}
