package com.seiji.tarantulaking.item;

import com.seiji.tarantulaking.core.registry.ModEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 毒蜘蛛の神の専用剣:
 * - 攻撃力 40 (player base 1 + 39)
 * - 攻撃速度 6 (player base 4 + 2.0)
 * - 破壊不可 (Unbreakable)
 * - 右クリック: HP40回復 (クールダウン5秒 = 100 ticks)
 * - 攻撃時: 致死毒化 + 毒Lv.20 を付与
 */
public class VenomGodSwordItem extends SwordItem {
    private static final int HEAL_COOLDOWN_TICKS = 100; // 5 seconds
    private static final float HEAL_AMOUNT = 40.0F;

    private static final Tier VENOM_GOD_TIER = new Tier() {
        @Override public int getUses() { return 0; }
        @Override public float getSpeed() { return 12.0F; }
        @Override public float getAttackDamageBonus() { return 36.0F; }
        @Override public int getLevel() { return 5; }
        @Override public int getEnchantmentValue() { return 25; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    };

    // Total attack damage = 1 (base) + 36 (tier) + 3 = 40
    // Total attack speed  = 4 (base) + 2.0 = 6.0
    public VenomGodSwordItem() {
        super(VENOM_GOD_TIER, 3, 2.0F, new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    }

    @Override
    public boolean isDamageable(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return false;
    }

    @Override
    public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        // Inflict Lethal Poisoning Lv.1 + Poison Lv.20 (amplifier 19)
        target.addEffect(new MobEffectInstance(ModEffects.LETHAL_POISONING.get(), 200, 0));
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 19));
        return true;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.fail(stack);
        }

        if (!level.isClientSide) {
            player.heal(HEAL_AMOUNT);
            player.getCooldowns().addCooldown(this, HEAL_COOLDOWN_TICKS);
            level.playSound(null, player.blockPosition(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.3F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.HEART,
                        player.getX(), player.getY() + 1.5D, player.getZ(),
                        12, 0.5D, 0.5D, 0.5D, 0.1D);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tarantulaking.venom_god_sword.hit").withStyle(ChatFormatting.DARK_GREEN));
        tooltip.add(Component.translatable("tooltip.tarantulaking.venom_god_sword.heal").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.tarantulaking.venom_god_sword.unbreakable").withStyle(ChatFormatting.GOLD));
    }
}
