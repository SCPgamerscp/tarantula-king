package com.seiji.tarantulaking.core.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * 致死毒化 (Lethal Poisoning):
 * - Amplifies poison damage by 10 * level (Lv.1 = 10x, Lv.2 = 20x).
 * - Overrides vanilla Poison's 1-HP floor so poison kills down to 0 HP.
 * - Curable with Milk Bucket or Honey Bottle.
 */
public class LethalPoisoningEffect extends MobEffect {
    public LethalPoisoningEffect() {
        super(MobEffectCategory.HARMFUL, 0x6B00B3);
    }

    @Override
    public void applyEffectTick(LivingEntity entity, int amplifier) {
        if (entity.level().isClientSide) {
            return;
        }
        // Only deals lethal amplified ticks while the victim is poisoned
        if (entity.hasEffect(MobEffects.POISON)) {
            int level = amplifier + 1;
            float lethalDamage = 10.0F * level;
            // Bypass vanilla's 1-HP poison floor by applying magic damage directly
            entity.invulnerableTime = 0;
            entity.hurt(entity.damageSources().magic(), lethalDamage);
        }
    }

    @Override
    public boolean isDurationEffectTick(int duration, int amplifier) {
        // Trigger every 10 ticks (0.5 seconds) so lethal poison melts targets rapidly while remaining readable
        return duration % 10 == 0;
    }

    @Override
    public List<ItemStack> getCurativeItems() {
        List<ItemStack> items = new ArrayList<>();
        items.add(new ItemStack(Items.MILK_BUCKET));
        items.add(new ItemStack(Items.HONEY_BOTTLE));
        return items;
    }
}
