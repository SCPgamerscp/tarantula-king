package com.seiji.tarantulaking.core.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * ハサミムシの肉専用バフ『冥界の再生』:
 * 0.5秒（10 ticks）ごとにHPを5回復する。
 */
public class UnderworldRegenEffect extends MobEffect {
    public UnderworldRegenEffect() {
        super(MobEffectCategory.BENEFICIAL, 0x6EEBFF);
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        return duration % 10 == 0;
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (!entity.level().isClientSide && entity.isAlive() && entity.getHealth() < entity.getMaxHealth()) {
            entity.heal(5.0F);
        }
    }
}
