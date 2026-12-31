package com.seiji.tarantulaking.core.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * クモの足のバフ効果:
 * - 被ダメージ95%軽減 (InsectBossEvents で適用)
 * - 攻撃力3倍 (InsectBossEvents で適用)
 */
public class SpiderLegBuffEffect extends MobEffect {
    public SpiderLegBuffEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x8B4513);
    }
}
