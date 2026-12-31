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
 * バフ食べ物『クモの足』:
 * - 満腹でも食べられる (alwaysEat)
 * - 効果時間30分 (36,000 ticks)
 * - 被ダメージ95%軽減 + 攻撃力3倍
 * - 1スタック64個
 */
public class SpiderLegFoodItem extends Item {
    private static final int BUFF_DURATION_TICKS = 36000; // 30 minutes

    public SpiderLegFoodItem() {
        super(new Properties()
                .stacksTo(64)
                .rarity(Rarity.EPIC)
                .food(new FoodProperties.Builder()
                        .nutrition(6)
                        .saturationMod(0.8F)
                        .alwaysEat()
                        .fast()
                        .effect(() -> new MobEffectInstance(ModEffects.SPIDER_LEG_BLESSING.get(), BUFF_DURATION_TICKS, 0), 1.0F)
                        .build()));
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tarantulaking.spider_leg").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
