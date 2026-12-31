package com.seiji.tarantulaking.boss.tarantula;

import software.bernie.geckolib.core.animation.RawAnimation;

/** Server ticks at 20 Hz. The impact frame also marks takeoff for a leap. */
enum SpiderAction {
    ROAR("phase2_roar", 50, 10, 0, 0, 0),
    QUAKE("quake", 42, 22, 0, 0, 180),
    RESTRAINT("predation_restraint", 60, 6, 140, 200, 150),
    WEB("web_snare", 32, 20, 24, 160, 115),
    LEAP("predation_leap", 26, 6, 100, 130, 90),
    VENOM("venom_fan", 30, 16, 65, 125, 95),
    SUMMON("summon", 30, 15, 160, 200, 140),
    SLASH("slash", 24, 10, 40, 70, 45),
    BITE("bite", 14, 6, 0, 20, 20);

    final RawAnimation animation;
    final int duration;
    final int impact;
    final int initialDelay;
    final int cooldown;
    final int enragedCooldown;

    SpiderAction(String clip, int duration, int impact, int initialDelay, int cooldown, int enragedCooldown) {
        this.animation = RawAnimation.begin().thenPlay("animation.goliath_tarantula." + clip);
        this.duration = duration;
        this.impact = impact;
        this.initialDelay = initialDelay;
        this.cooldown = cooldown;
        this.enragedCooldown = enragedCooldown;
    }

    boolean inRange(double distanceSq, boolean enraged) {
        return switch (this) {
            case ROAR -> false; // Phase transition only
            case QUAKE -> enraged && distanceSq <= 14 * 14;
            case RESTRAINT -> distanceSq <= 8 * 8;
            case WEB -> distanceSq > 8 * 8 && distanceSq <= 30 * 30;
            case LEAP -> distanceSq > 6 * 6 && distanceSq <= 22 * 22;
            case VENOM -> distanceSq <= 16 * 16;
            case SUMMON -> true;
            case SLASH -> distanceSq <= 9 * 9;
            case BITE -> distanceSq <= 4.5 * 4.5;
        };
    }
}
