package com.seiji.tarantulaking.item;

import com.seiji.tarantulaking.core.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * バフ食べ物『ハサミムシの肉』:
 * - 満腹でも食べられる (alwaysEat)
 * - 効果時間20分 (24,000 ticks)
 * - 0.5秒ごとにHPを5回復する専用バフ『冥界の再生』を付与
 * - 1スタック64個
 */
public class EarwigMeatFoodItem extends Item {
    private static final int BUFF_DURATION_TICKS = 24000; // 20 minutes

    public EarwigMeatFoodItem() {
        super(new Properties()
                .stacksTo(64)
                .rarity(Rarity.EPIC)
                .food(new FoodProperties.Builder()
                        .nutrition(8)
                        .saturationMod(0.9F)
                        .alwaysEat()
                        .fast()
                        .effect(() -> new MobEffectInstance(ModEffects.UNDERWORLD_REGEN.get(), BUFF_DURATION_TICKS, 0), 1.0F)
                        .build()));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tarantulaking.earwig_meat").withStyle(ChatFormatting.AQUA));
    }
}
