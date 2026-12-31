package com.seiji.tarantulaking.core.boss;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * Reusable foundation class for all bosses in the Insect Boss Series MOD
 * (Tarantula, future Mantis, Hornet, etc.).
 *
 * Implements:
 * - MobType.ARTHROPOD
 * - Irreversible multi-phase state machine
 * - Constant Regeneration X suppressed for a fixed duration (10s / 200 ticks) on Bane of Arthropods hits
 * - 99% damage reduction unless hit with Bane of Arthropods Lv.1+
 * - Per-hit damage cap (5% of max HP)
 */
public abstract class AbstractInsectBoss extends Monster {
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(AbstractInsectBoss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_REGEN_SUPPRESS_TICKS =
            SynchedEntityData.defineId(AbstractInsectBoss.class, EntityDataSerializers.INT);

    protected final ServerBossEvent bossEvent;

    protected AbstractInsectBoss(EntityType<? extends Monster> type, Level level, BossEvent.BossBarColor barColor) {
        super(type, level);
        this.bossEvent = new ServerBossEvent(this.getDisplayName(), barColor, BossEvent.BossBarOverlay.NOTCHED_10);
        this.xpReward = 500;
        this.setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_PHASE, 1);
        this.entityData.define(DATA_REGEN_SUPPRESS_TICKS, 0);
    }

    @Override
    public MobType getMobType() {
        return MobType.ARTHROPOD;
    }

    public int getPhase() {
        return this.entityData.get(DATA_PHASE);
    }

    /**
     * Irreversible phase transition: phase can only increase, never revert.
     */
    protected void advancePhase(int newPhase) {
        int current = getPhase();
        if (newPhase > current) {
            this.entityData.set(DATA_PHASE, newPhase);
            onPhaseTransition(current, newPhase);
        }
    }

    protected abstract void onPhaseTransition(int oldPhase, int newPhase);

    /**
     * Default per-hit damage cap: 5% of max HP.
     */
    protected float getMaxDamagePerHit() {
        return this.getMaxHealth() * 0.05F;
    }

    /**
     * Fixed regeneration suppression duration in ticks when struck by Bane of Arthropods (default: 10 seconds = 200 ticks).
     */
    protected int getRegenSuppressionTicks() {
        return 200;
    }

    public int getRemainingRegenSuppressTicks() {
        return this.entityData.get(DATA_REGEN_SUPPRESS_TICKS);
    }

    public void suppressRegeneration(int ticks) {
        this.entityData.set(DATA_REGEN_SUPPRESS_TICKS, Math.max(ticks, getRemainingRegenSuppressTicks()));
        this.removeEffect(MobEffects.REGENERATION);
    }

    public static boolean hasBaneOfArthropods(DamageSource source) {
        Entity attacker = source.getEntity();
        if (attacker instanceof LivingEntity living) {
            ItemStack mainHand = living.getMainHandItem();
            if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BANE_OF_ARTHROPODS, mainHand) >= 1) {
                return true;
            }
            ItemStack offHand = living.getOffhandItem();
            if (EnchantmentHelper.getItemEnchantmentLevel(Enchantments.BANE_OF_ARTHROPODS, offHand) >= 1) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source)) {
            return false;
        }
        // Prevent friendly fire from own summoned minions
        if (source.getEntity() instanceof InsectMinion minion && this.getUUID().equals(minion.getOwnerBossUUID())) {
            return false;
        }

        // Allow /kill and void damage to bypass boss caps
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }

        float adjustedAmount = amount;
        if (hasBaneOfArthropods(source)) {
            // Lv.1+ Bane of Arthropods completely removes 99% reduction and stops Regeneration X for fixed duration
            suppressRegeneration(getRegenSuppressionTicks());
        } else {
            // Without Bane of Arthropods: 99% damage reduction and Regeneration X continues uninterrupted
            adjustedAmount = amount * 0.01F;
        }

        // Enforce per-hit damage cap (5% of max HP)
        adjustedAmount = Math.min(adjustedAmount, getMaxDamagePerHit());

        return super.hurt(source, adjustedAmount);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();

        int suppress = getRemainingRegenSuppressTicks();
        if (suppress > 0) {
            this.entityData.set(DATA_REGEN_SUPPRESS_TICKS, suppress - 1);
            if (this.hasEffect(MobEffects.REGENERATION)) {
                this.removeEffect(MobEffects.REGENERATION);
            }
        } else {
            // Maintain constant Regeneration X (amplifier 9)
            MobEffectInstance current = this.getEffect(MobEffects.REGENERATION);
            if (current == null || current.getAmplifier() < 9 || current.getDuration() < 40) {
                this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 9, false, true));
            }
        }

        this.bossEvent.setProgress(this.getHealth() / this.getMaxHealth());
    }

    @Override
    public void setCustomName(@Nullable Component name) {
        super.setCustomName(name);
        this.bossEvent.setName(this.getDisplayName());
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        this.bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        this.bossEvent.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("InsectBossPhase", getPhase());
        tag.putInt("RegenSuppressTicks", getRemainingRegenSuppressTicks());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("InsectBossPhase")) {
            this.entityData.set(DATA_PHASE, Math.max(1, tag.getInt("InsectBossPhase")));
        }
        if (tag.contains("RegenSuppressTicks")) {
            this.entityData.set(DATA_REGEN_SUPPRESS_TICKS, Math.max(0, tag.getInt("RegenSuppressTicks")));
        }
        if (this.hasCustomName()) {
            this.bossEvent.setName(this.getDisplayName());
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean canChangeDimensions() {
        return false;
    }
}
