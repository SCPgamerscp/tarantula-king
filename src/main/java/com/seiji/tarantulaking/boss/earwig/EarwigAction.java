package com.seiji.tarantulaking.boss.earwig;

import software.bernie.geckolib.core.animation.RawAnimation;

/**
 * Animation-synced combat actions for the Underworld Earwig (冥界ハサミムシ).
 * Server ticks at 20 Hz, mirroring SpiderAction.
 */
enum EarwigAction {
    // 冥界の瘴気 (fan-wing AoE + Phase 2 transition)
    MIASMA("threat_wings", 68, 30, 80, 200, 145),
    // 冥界挟殺 (tail pincer clamp & restraint)
    CLAMP("attack_pincer", 44, 23, 100, 180, 130),
    // ハサミ薙ぎ払い (wide frontal pincer sweep)
    SWEEP("attack_pincer", 44, 22, 35, 85, 60),
    // 冥界斬波 (mid-range piercing magic shockwave)
    SLASH_WAVE("attack_pincer", 44, 23, 50, 120, 85),
    // 噛みつき (fast close-range magic bite)
    BITE("attack_bite", 22, 11, 0, 24, 20);

    final RawAnimation animation;
    final int duration;
    final int impact;
    final int initialDelay;
    final int cooldown;
    final int enragedCooldown;

    EarwigAction(String clip, int duration, int impact, int initialDelay, int cooldown, int enragedCooldown) {
        this.animation = RawAnimation.begin().thenPlay("animation.earwig." + clip);
        this.duration = duration;
        this.impact = impact;
        this.initialDelay = initialDelay;
        this.cooldown = cooldown;
        this.enragedCooldown = enragedCooldown;
    }

    boolean inRange(double distanceSq, boolean enraged) {
        return switch (this) {
            case MIASMA -> distanceSq <= 13.0 * 13.0;
            case CLAMP -> distanceSq <= 8.0 * 8.0;
            case SWEEP -> distanceSq <= 9.0 * 9.0;
            case SLASH_WAVE -> distanceSq > 6.5 * 6.5 && distanceSq <= 25.0 * 25.0;
            case BITE -> distanceSq <= 5.5 * 5.5;
        };
    }
}
