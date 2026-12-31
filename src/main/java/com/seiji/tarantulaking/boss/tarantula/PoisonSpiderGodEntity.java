package com.seiji.tarantulaking.boss.tarantula;

import com.seiji.tarantulaking.core.boss.AbstractInsectBoss;
import com.seiji.tarantulaking.core.boss.InsectMinion;
import com.seiji.tarantulaking.core.network.ModNetwork;
import com.seiji.tarantulaking.core.network.PoisonMoonSyncPacket;
import com.seiji.tarantulaking.core.registry.ModEffects;
import com.seiji.tarantulaking.core.registry.ModEntities;
import com.seiji.tarantulaking.core.registry.ModItems;
import com.seiji.tarantulaking.core.registry.ModSounds;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 毒蜘蛛の神 (Poison Spider God) - First boss of Tarantula King / Insect Boss Series.
 *
 * Specs:
 * - HP: 1,000 | Armor: 30 | Armor Toughness: 20 | Per-hit cap: 5% (50)
 * - 2 irreversible phases (Phase 2 at HP <= 500, continues at 500 HP)
 * - Constant Regeneration X (stopped 4s per Bane of Arthropods hit; 99% DR without Bane)
 * - Attacks: High-Speed Slash, Predation (Fang Restraint + Leap Bite), Summon, Poison Lv.20 + Lethal Poisoning
 * - Phase 2 Domain: Night + Poison Moon + Spider/Cave Spider swarm (ATK 15, HP 40, cap 120, despawn on death)
 * - Drops: Unbreakable Venom God Sword + 3 packed Shulker Boxes of Spider Legs (5,184 total)
 */
public class PoisonSpiderGodEntity extends AbstractInsectBoss implements GeoEntity {
    public static final int MAX_ACTIVE_MINIONS = 120;

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.goliath_tarantula.idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.goliath_tarantula.walk");
    private static final RawAnimation ANIM_SLASH = RawAnimation.begin().thenPlay("animation.goliath_tarantula.slash");
    private static final RawAnimation ANIM_RESTRAINT = RawAnimation.begin().thenPlay("animation.goliath_tarantula.predation_restraint");
    private static final RawAnimation ANIM_LEAP = RawAnimation.begin().thenPlay("animation.goliath_tarantula.predation_leap");
    private static final RawAnimation ANIM_ROAR = RawAnimation.begin().thenPlay("animation.goliath_tarantula.phase2_roar");
    private static final RawAnimation ANIM_SUMMON = RawAnimation.begin().thenPlay("animation.goliath_tarantula.summon");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.goliath_tarantula.death");

    private static final EntityDataAccessor<String> DATA_ACTION_ANIM =
            SynchedEntityData.defineId(PoisonSpiderGodEntity.class, EntityDataSerializers.STRING);

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private final Set<UUID> activeMinions = new HashSet<>();

    private int actionAnimTicks = 0;
    private int slashCooldown = 40;
    private int restraintCooldown = 140;
    private int leapCooldown = 100;
    private int summonCooldown = 160;
    private int phase2SwarmTicker = 0;

    // Fang Restraint state
    @Nullable
    private UUID restrainedTargetUUID;
    private int restraintTicksRemaining = 0;

    public PoisonSpiderGodEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.ARMOR, 30.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 20.0D)
                .add(Attributes.ATTACK_DAMAGE, 28.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.38D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ACTION_ANIM, "");
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                LivingEntity attacker = this.mob.getLastHurtByMob();
                if (attacker instanceof InsectMinion m && PoisonSpiderGodEntity.this.getUUID().equals(m.getOwnerBossUUID())) {
                    return false;
                }
                return super.canUse();
            }
        });
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    private void triggerActionAnim(String animKey, int durationTicks) {
        this.entityData.set(DATA_ACTION_ANIM, animKey);
        this.actionAnimTicks = durationTicks;
    }

    @Override
    protected void onPhaseTransition(int oldPhase, int newPhase) {
        if (newPhase == 2 && this.level() instanceof ServerLevel serverLevel) {
            this.bossEvent.setColor(BossEvent.BossBarColor.GREEN);
            triggerActionAnim("roar", 50);

            // Force night for the Poison Moon domain
            serverLevel.setDayTime(18000L);
            this.playSound(ModSounds.POISON_SPIDER_GOD_ROAR.get(), 4.0F, 0.8F);

            // Toxic burst particles
            serverLevel.sendParticles(ParticleTypes.ENTITY_EFFECT,
                    this.getX(), this.getY() + 2.5D, this.getZ(),
                    120, 4.0D, 2.5D, 4.0D, 0.2D);

            // Initial Phase 2 spider swarm wave
            summonSpiderWave(serverLevel, 16);
            syncPoisonMoonToNearbyPlayers(serverLevel, true);
        }
    }

    private void syncPoisonMoonToNearbyPlayers(ServerLevel serverLevel, boolean active) {
        PoisonMoonSyncPacket packet = new PoisonMoonSyncPacket(active, this.getId());
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(this) <= 128.0D * 128.0D) {
                ModNetwork.sendToPlayer(player, packet);
            }
        }
    }

    private void applyVenomDebuffs(LivingEntity target) {
        // Poison Lv.20 (amplifier 19)
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 19));
        // Lethal Poisoning: Lv.1 in Phase 1 (10x), Lv.2 in Phase 2 (20x)
        int lethalAmp = getPhase() >= 2 ? 1 : 0;
        target.addEffect(new MobEffectInstance(ModEffects.LETHAL_POISONING.get(), 200, lethalAmp));
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity living) {
            applyVenomDebuffs(living);
        }
        return hit;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();

        if (actionAnimTicks > 0) {
            actionAnimTicks--;
            if (actionAnimTicks == 0) {
                this.entityData.set(DATA_ACTION_ANIM, "");
            }
        }

        // Phase 2 trigger at HP <= 50% (500 HP), continuing at 500 HP
        if (getPhase() == 1 && this.getHealth() <= this.getMaxHealth() * 0.5F) {
            advancePhase(2);
        }

        ServerLevel serverLevel = (ServerLevel) this.level();

        // Keep night & Poison Moon active during Phase 2
        if (getPhase() >= 2) {
            if (this.tickCount % 40 == 0) {
                long dayTime = serverLevel.getDayTime() % 24000L;
                if (dayTime < 13000L || dayTime > 23000L) {
                    serverLevel.setDayTime(18000L);
                }
                syncPoisonMoonToNearbyPlayers(serverLevel, true);
            }

            phase2SwarmTicker++;
            if (phase2SwarmTicker >= 100) {
                phase2SwarmTicker = 0;
                summonSpiderWave(serverLevel, 8);
            }
        }

        // Handle active Fang Restraint predation
        if (restraintTicksRemaining > 0) {
            tickFangRestraint(serverLevel);
            return;
        }

        LivingEntity target = this.getTarget();
        if (target == null || !target.isAlive()) {
            return;
        }

        double distSqr = this.distanceToSqr(target);

        if (slashCooldown > 0) slashCooldown--;
        if (restraintCooldown > 0) restraintCooldown--;
        if (leapCooldown > 0) leapCooldown--;
        if (summonCooldown > 0) summonCooldown--;

        // Skill 1: High-Speed Slash (close/mid range)
        if (slashCooldown <= 0 && distSqr <= 81.0D) {
            performHighSpeedSlash(serverLevel, target);
            slashCooldown = getPhase() >= 2 ? 45 : 70;
            return;
        }

        // Skill 2: Predation ① - Fang Restraint (close range)
        if (restraintCooldown <= 0 && distSqr <= 64.0D) {
            startFangRestraint(target);
            restraintCooldown = getPhase() >= 2 ? 150 : 200;
            return;
        }

        // Skill 3: Predation ② - High-Speed Leap Bite (mid/long range)
        if (leapCooldown <= 0 && distSqr > 36.0D && distSqr <= 484.0D) {
            performLeapBite(serverLevel, target);
            leapCooldown = getPhase() >= 2 ? 90 : 130;
            return;
        }

        // Skill 4: Active Summon
        if (summonCooldown <= 0) {
            triggerActionAnim("summon", 30);
            summonSpiderWave(serverLevel, getPhase() >= 2 ? 10 : 5);
            summonCooldown = getPhase() >= 2 ? 140 : 200;
        }
    }

    private void performHighSpeedSlash(ServerLevel level, LivingEntity primaryTarget) {
        triggerActionAnim("slash", 25);
        this.playSound(ModSounds.POISON_SPIDER_GOD_SLASH.get(), 2.5F, 1.2F);

        AABB slashBox = this.getBoundingBox().inflate(5.5D, 2.0D, 5.5D);
        List<LivingEntity> targets = level.getEntitiesOfClass(LivingEntity.class, slashBox,
                e -> e != this && e.isAlive() && !(e instanceof InsectMinion m && this.getUUID().equals(m.getOwnerBossUUID())));

        float slashDmg = getPhase() >= 2 ? 32.0F : 24.0F;
        for (LivingEntity victim : targets) {
            victim.invulnerableTime = 0;
            victim.hurt(this.damageSources().mobAttack(this), slashDmg);
            applyVenomDebuffs(victim);
        }

        level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                primaryTarget.getX(), primaryTarget.getY() + 1.2D, primaryTarget.getZ(),
                8, 2.0D, 0.8D, 2.0D, 0.1D);
    }

    private void startFangRestraint(LivingEntity target) {
        this.restrainedTargetUUID = target.getUUID();
        this.restraintTicksRemaining = 60; // 3 seconds restraint
        triggerActionAnim("restraint", 60);
        this.playSound(SoundEvents.SPIDER_AMBIENT, 2.5F, 0.5F);
    }

    private void tickFangRestraint(ServerLevel level) {
        restraintTicksRemaining--;
        if (restrainedTargetUUID == null) {
            restraintTicksRemaining = 0;
            return;
        }
        Entity entity = level.getEntity(restrainedTargetUUID);
        if (!(entity instanceof LivingEntity victim) || !victim.isAlive()) {
            restrainedTargetUUID = null;
            restraintTicksRemaining = 0;
            return;
        }

        // Hold target directly in front of the chelicerae / fangs
        Vec3 look = Vec3.directionFromRotation(0.0F, this.getYRot()).normalize();
        double holdX = this.getX() + look.x * 3.8D;
        double holdY = this.getY() + 1.2D;
        double holdZ = this.getZ() + look.z * 3.8D;

        victim.teleportTo(holdX, holdY, holdZ);
        victim.setDeltaMovement(Vec3.ZERO);
        victim.hurtMarked = true;
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 9, false, false));

        if (restraintTicksRemaining % 15 == 0) {
            victim.invulnerableTime = 0;
            victim.hurt(this.damageSources().mobAttack(this), 18.0F);
            applyVenomDebuffs(victim);
            this.heal(20.0F);
            level.sendParticles(ParticleTypes.CRIMSON_SPORE, holdX, holdY, holdZ, 12, 0.5, 0.5, 0.5, 0.05);
        }

        if (restraintTicksRemaining <= 0) {
            restrainedTargetUUID = null;
        }
    }

    private void performLeapBite(ServerLevel level, LivingEntity target) {
        triggerActionAnim("leap", 24);
        Vec3 delta = target.position().subtract(this.position());
        Vec3 velocity = delta.normalize().scale(1.8D).add(0.0D, 0.45D, 0.0D);
        this.setDeltaMovement(velocity);
        this.hasImpulse = true;

        float biteDmg = getPhase() >= 2 ? 36.0F : 28.0F;
        if (this.distanceToSqr(target) <= 100.0D) {
            target.hurt(this.damageSources().mobAttack(this), biteDmg);
            applyVenomDebuffs(target);
            // HP drain / life-steal
            this.heal(biteDmg * 0.75F);
            level.sendParticles(ParticleTypes.DAMAGE_INDICATOR,
                    target.getX(), target.getY() + 1.0D, target.getZ(),
                    10, 0.6, 0.6, 0.6, 0.1);
        }
    }

    private void pruneMinionList(ServerLevel level) {
        Iterator<UUID> it = activeMinions.iterator();
        while (it.hasNext()) {
            Entity e = level.getEntity(it.next());
            if (e == null || !e.isAlive()) {
                it.remove();
            }
        }
    }

    private void summonSpiderWave(ServerLevel level, int requestedCount) {
        pruneMinionList(level);
        int availableSlots = MAX_ACTIVE_MINIONS - activeMinions.size();
        int toSpawn = Math.min(requestedCount, availableSlots);
        if (toSpawn <= 0) {
            return;
        }

        for (int i = 0; i < toSpawn; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0D;
            double radius = 6.0D + this.random.nextDouble() * 14.0D;
            double sx = this.getX() + Math.cos(angle) * radius;
            double sz = this.getZ() + Math.sin(angle) * radius;
            double sy = this.getY() + 1.0D;

            Mob minion = this.random.nextBoolean()
                    ? ModEntities.VENOM_MINION_SPIDER.get().create(level)
                    : ModEntities.VENOM_MINION_CAVE_SPIDER.get().create(level);

            if (minion != null) {
                minion.moveTo(sx, sy, sz, this.random.nextFloat() * 360.0F, 0.0F);
                if (minion instanceof InsectMinion im) {
                    im.setOwnerBossUUID(this.getUUID());
                }
                if (this.getTarget() != null) {
                    minion.setTarget(this.getTarget());
                }
                level.addFreshEntity(minion);
                activeMinions.add(minion.getUUID());
            }
        }
    }

    private void despawnAllMinions(ServerLevel level) {
        for (UUID uuid : activeMinions) {
            Entity e = level.getEntity(uuid);
            if (e != null && e.isAlive()) {
                e.discard();
            }
        }
        activeMinions.clear();
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        if (this.level() instanceof ServerLevel serverLevel) {
            despawnAllMinions(serverLevel);
            syncPoisonMoonToNearbyPlayers(serverLevel, false);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);

        // 1. Unique Sword
        this.spawnAtLocation(new ItemStack(ModItems.VENOM_GOD_SWORD.get()));

        // 2. 3 Shulker Boxes completely packed with 64-stacks of Spider Legs (3 * 27 * 64 = 5,184)
        for (int box = 0; box < 3; box++) {
            this.spawnAtLocation(createPackedSpiderLegShulkerBox());
        }
    }

    private ItemStack createPackedSpiderLegShulkerBox() {
        ItemStack shulker = new ItemStack(Items.SHULKER_BOX);
        NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
        for (int slot = 0; slot < 27; slot++) {
            items.set(slot, new ItemStack(ModItems.SPIDER_LEG.get(), 64));
        }
        CompoundTag blockEntityTag = new CompoundTag();
        ContainerHelper.saveAllItems(blockEntityTag, items);
        shulker.getOrCreateTag().put("BlockEntityTag", blockEntityTag);
        return shulker;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 4, state -> {
            if (this.isDeadOrDying()) {
                return state.setAndContinue(ANIM_DEATH);
            }
            String action = this.entityData.get(DATA_ACTION_ANIM);
            if (!action.isEmpty()) {
                return switch (action) {
                    case "slash" -> state.setAndContinue(ANIM_SLASH);
                    case "restraint" -> state.setAndContinue(ANIM_RESTRAINT);
                    case "leap" -> state.setAndContinue(ANIM_LEAP);
                    case "roar" -> state.setAndContinue(ANIM_ROAR);
                    case "summon" -> state.setAndContinue(ANIM_SUMMON);
                    default -> state.setAndContinue(ANIM_IDLE);
                };
            }
            if (state.isMoving()) {
                return state.setAndContinue(ANIM_WALK);
            }
            return state.setAndContinue(ANIM_IDLE);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animCache;
    }
}
