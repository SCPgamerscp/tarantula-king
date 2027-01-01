package com.seiji.tarantulaking.item;

import com.seiji.tarantulaking.boss.earwig.GroundPincerEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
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
 * 冥界ハサミムシの専用武器『ハサミムシの尻尾』:
 * - 攻撃力 30 (player base 1 + tier 26 + bonus 3 = 30)
 * - 攻撃速度 7.0 (player base 4 + 3.0 = 7.0)
 * - 破壊不可 (Unbreakable)
 * - 右クリック: HPを50回復 (クールダウン5秒 = 100 ticks)
 * - 攻撃時: 地面からハサミムシの尻尾が出現し、対象を20秒間完全拘束（複数体同時拘束可）
 */
public class EarwigTailWeaponItem extends SwordItem {
    private static final int HEAL_COOLDOWN_TICKS = 100; // 5 seconds
    private static final float HEAL_AMOUNT = 50.0F;

    private static final Tier EARWIG_TAIL_TIER = new Tier() {
        @Override public int getUses() { return 0; }
        @Override public float getSpeed() { return 12.0F; }
        @Override public float getAttackDamageBonus() { return 26.0F; }
        @Override public int getLevel() { return 5; }
        @Override public int getEnchantmentValue() { return 25; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    };

    public EarwigTailWeaponItem() {
        super(EARWIG_TAIL_TIER, 3, 3.0F, new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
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
        if (!target.level().isClientSide && target.level() instanceof ServerLevel serverLevel && target.isAlive()) {
            GroundPincerEntity.clampTarget(serverLevel, target, GroundPincerEntity.DEFAULT_DURATION_TICKS);
        }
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
            level.playSound(null, player.blockPosition(), SoundEvents.SOUL_ESCAPE, SoundSource.PLAYERS, 1.4F, 1.2F);
            if (level instanceof ServerLevel serverLevel) {
                serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        player.getX(), player.getY() + 1.4D, player.getZ(),
                        16, 0.5D, 0.5D, 0.5D, 0.08D);
                serverLevel.sendParticles(ParticleTypes.HEART,
                        player.getX(), player.getY() + 1.6D, player.getZ(),
                        12, 0.5D, 0.5D, 0.5D, 0.1D);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tarantulaking.earwig_tail_weapon.hit").withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.tarantulaking.earwig_tail_weapon.heal").withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.tarantulaking.earwig_tail_weapon.unbreakable").withStyle(ChatFormatting.GOLD));
    }
}
