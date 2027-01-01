package com.seiji.tarantulaking.boss.earwig;

import com.seiji.tarantulaking.core.boss.AbstractInsectBoss;
import com.seiji.tarantulaking.core.boss.BossAnimationController;
import com.seiji.tarantulaking.core.boss.InsectMinion;
import com.seiji.tarantulaking.core.network.BossDomainType;
import com.seiji.tarantulaking.core.network.ModNetwork;
import com.seiji.tarantulaking.core.network.PoisonMoonSyncPacket;
import com.seiji.tarantulaking.core.registry.ModEntities;
import com.seiji.tarantulaking.core.registry.ModItems;
import com.seiji.tarantulaking.core.registry.ModSounds;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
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
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * 虫ボスシリーズ 第2弾ボス『冥界ハサミムシ』(Underworld Earwig):
 * - HP 1,000 / 防御力 30 / 防具強度 20 / 単発上限5% (50)
 * - 虫特効ギミック継承（特効なし99%軽減+常時再生10、特効Lv.1+で軽減解除&10秒再生阻害）
 * - 全攻撃がバニラ標準の魔法ダメージ (DamageTypes.MAGIC: 12〜15) + 弱体化III (10〜15秒)
 * - HP50% (500以下) で不可逆の第2フェーズ移行（HP500のまま続行）:
 *   - 暗紫〜蒼白い霧・魂色の月・専用BGM
 *   - 耐性III・再生IIの小さなハサミムシを4体召喚（倒されても一定時間ごとに最大4体まで再召喚）
 *   - ボス撃破で眷属消滅 + モブバトル互換
 * - ドロップ: 専用武器『ハサミムシの尻尾』 + シュルカーボックス2箱満タンの『ハサミムシの肉』(3,456個)
 */
public class UnderworldEarwigEntity extends AbstractInsectBoss implements GeoEntity {
    // Last closed pose before attack_pincer starts retracting.
    private static final int CLAMP_HOLD_FRAME = 30;
    private static final int MAX_MINIONS = 4;
    private static final int MINION_RESUMMON_INTERVAL = 240; // 12 seconds
    private static final int CLAMP_HOLD_TICKS = 60; // 3 seconds

    private static final EntityDataAccessor<Integer> DATA_ACTION =
            SynchedEntityData.defineId(UnderworldEarwigEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_SERIAL =
            SynchedEntityData.defineId(UnderworldEarwigEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTION_FRAME =
            SynchedEntityData.defineId(UnderworldEarwigEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("animation.earwig.idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("animation.earwig.walk");
    private static final RawAnimation HURT_ANIM = RawAnimation.begin().thenPlay("animation.earwig.hurt");
    private static final RawAnimation DEATH_ANIM = RawAnimation.begin().thenPlayAndHold("animation.earwig.death");

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);

    private final EnumMap<EarwigAction, Integer> cooldowns = new EnumMap<>(EarwigAction.class);
    @Nullable
    private EarwigAction currentAction;
    private int actionStartedAt;

    @Nullable
    private UUID clampedTargetUUID;
    private int clampRemainingTicks;

    private int minionResummonTimer = MINION_RESUMMON_INTERVAL;
    private int domainSyncTimer = 0;

    // Client-side tracking for re-triggering repeating actions
    private int clientLastSerial = -1;

    public UnderworldEarwigEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE);
        this.setMaxUpStep(2.0F);
        for (EarwigAction a : EarwigAction.values()) {
            cooldowns.put(a, a.initialDelay);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.ARMOR, 30.0D)
                .add(Attributes.ARMOR_TOUGHNESS, 20.0D)
                .add(Attributes.ATTACK_DAMAGE, 14.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.33D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.95D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    /**
     * Vanilla DamageTypes.MAGIC attributed to the given attacker (bypasses armor, respects Protection/Resistance,
     * and preserves Mob Battle aggro & kill credit).
     */
    public static DamageSource magicAttack(LivingEntity attacker) {
        return new DamageSource(
                attacker.level().registryAccess()
                        .registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(DamageTypes.MAGIC),
                attacker);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ACTION, -1);
        this.entityData.define(DATA_ACTION_SERIAL, 0);
        this.entityData.define(DATA_ACTION_FRAME, -1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new EarwigCombatGoal());
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 24.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void onPhaseTransition(int oldPhase, int newPhase) {
        if (newPhase == 2 && this.level() instanceof ServerLevel serverLevel) {
            // Shift to night if daytime so the Soul-Colored Moon shines
            long dayTime = serverLevel.getDayTime() % 24000L;
            if (dayTime < 13000L || dayTime > 23000L) {
                serverLevel.setDayTime((serverLevel.getDayTime() / 24000L) * 24000L + 18000L);
            }

            syncUnderworldDomainToNearbyPlayers(serverLevel, true);
            startAction(EarwigAction.MIASMA);
            serverLevel.playSound(null, this.blockPosition(), ModSounds.UNDERWORLD_EARWIG_ROAR.get(),
                    SoundSource.HOSTILE, 3.5F, 0.75F);
            serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    this.getX(), this.getY() + 2.0D, this.getZ(),
                    120, 4.5D, 2.5D, 4.5D, 0.12D);

            // Summon 4 Small Earwigs immediately
            summonMinionsUpToCap(serverLevel);
            this.minionResummonTimer = MINION_RESUMMON_INTERVAL;
        }
    }

    private void syncUnderworldDomainToNearbyPlayers(ServerLevel serverLevel, boolean active) {
        PoisonMoonSyncPacket packet = new PoisonMoonSyncPacket(active, this.getId(), BossDomainType.UNDERWORLD_MOON);
        for (ServerPlayer player : serverLevel.players()) {
            if (!active || player.distanceToSqr(this) <= 128.0D * 128.0D) {
                ModNetwork.sendToPlayer(player, packet);
            }
        }
    }

    private void summonMinionsUpToCap(ServerLevel serverLevel) {
        List<SmallEarwigEntity> existing = serverLevel.getEntitiesOfClass(
                SmallEarwigEntity.class,
                this.getBoundingBox().inflate(96.0D),
                m -> m.isAlive() && this.getUUID().equals(m.getOwnerBossUUID()));

        int needed = MAX_MINIONS - existing.size();
        for (int i = 0; i < needed; i++) {
            SmallEarwigEntity minion = ModEntities.SMALL_EARWIG.get().create(serverLevel);
            if (minion != null) {
                double angle = (Math.PI * 2.0D * i) / Math.max(1, needed) + this.random.nextDouble() * 0.6D;
                double dist = 4.5D + this.random.nextDouble() * 3.0D;
                double sx = this.getX() + Math.cos(angle) * dist;
                double sz = this.getZ() + Math.sin(angle) * dist;
                minion.moveTo(sx, this.getY() + 0.3D, sz, this.getYRot(), 0.0F);
                minion.setOwnerBossUUID(this.getUUID());
                if (this.getTarget() != null && this.getTarget().isAlive()) {
                    minion.setTarget(this.getTarget());
                }
                serverLevel.addFreshEntity(minion);
                serverLevel.sendParticles(ParticleTypes.SOUL, sx, this.getY() + 0.8D, sz,
                        16, 0.5D, 0.5D, 0.5D, 0.05D);
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();

        // Phase 2 trigger at HP <= 50% (500 HP), keeping HP at 500
        if (this.getPhase() == 1 && this.getHealth() <= this.getMaxHealth() * 0.5F) {
            advancePhase(2);
        }

        // Goal.tick() can run only every other tick. Advance the clip on the same
        // 20 Hz clock as damage and restraint, skipping the tick that selected it.
        if (currentAction != null && actionStartedAt != tickCount) {
            tickAction();
        }

        // Tick down action cooldowns
        for (EarwigAction a : EarwigAction.values()) {
            int cd = cooldowns.get(a);
            if (cd > 0) {
                cooldowns.put(a, cd - 1);
            }
        }

        // Handle active clamp restraint (冥界挟殺)
        if (this.level() instanceof ServerLevel serverLevel) {
            tickClampHold(serverLevel);

            if (this.getPhase() >= 2) {
                // Periodically resync Underworld Moon domain to players entering range
                if (++domainSyncTimer >= 40) {
                    domainSyncTimer = 0;
                    syncUnderworldDomainToNearbyPlayers(serverLevel, true);
                }

                // Periodically resummon Small Earwigs up to 4
                if (--minionResummonTimer <= 0) {
                    minionResummonTimer = MINION_RESUMMON_INTERVAL;
                    summonMinionsUpToCap(serverLevel);
                }
            }
        }
    }

    private void tickClampHold(ServerLevel serverLevel) {
        if (clampedTargetUUID == null || clampRemainingTicks <= 0) {
            clampedTargetUUID = null;
            clampRemainingTicks = 0;
            return;
        }
        Entity entity = serverLevel.getEntity(clampedTargetUUID);
        if (!(entity instanceof LivingEntity target) || !target.isAlive() || this.isDeadOrDying()) {
            clampedTargetUUID = null;
            clampRemainingTicks = 0;
            return;
        }

        // Hold target rigidly in front of the earwig
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(4.2D);
        double holdX = this.getX() + forward.x;
        double holdY = this.getY() + 1.0D;
        double holdZ = this.getZ() + forward.z;
        target.setDeltaMovement(Vec3.ZERO);
        target.hurtMarked = true;
        target.fallDistance = 0.0F;
        target.teleportTo(holdX, holdY, holdZ);

        // Deal magic damage ticks every 15 ticks (4 ticks over 60t -> ~14-15 total magic damage)
        if (clampRemainingTicks % 15 == 0) {
            float tickDmg = this.getPhase() >= 2 ? 4.0F : 3.5F;
            target.hurt(magicAttack(this), tickDmg);
            applyWeakness(target, 300); // 15s Weakness III
            serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    holdX, holdY + 0.6D, holdZ, 10, 0.4D, 0.4D, 0.4D, 0.04D);
            serverLevel.playSound(null, target.blockPosition(), ModSounds.UNDERWORLD_EARWIG_SNAP.get(),
                    SoundSource.HOSTILE, 1.4F, 0.9F);
        }

        clampRemainingTicks--;
        if (clampRemainingTicks <= 0) {
            clampedTargetUUID = null;
        }
    }

    private void applyWeakness(LivingEntity target, int durationTicks) {
        // Weakness III (amplifier 2), 10-15 seconds
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, durationTicks, 2));
    }

    private boolean isAlliedMinion(Entity entity) {
        return entity instanceof InsectMinion minion && this.getUUID().equals(minion.getOwnerBossUUID());
    }

    private void startAction(EarwigAction action) {
        // A phase change can replace an active clamp. Do not deal invisible hold damage.
        this.clampedTargetUUID = null;
        this.clampRemainingTicks = 0;
        this.currentAction = action;
        this.actionStartedAt = tickCount;
        this.entityData.set(DATA_ACTION_FRAME, 0);
        this.entityData.set(DATA_ACTION, action.ordinal());
        this.entityData.set(DATA_ACTION_SERIAL, this.entityData.get(DATA_ACTION_SERIAL) + 1);
    }

    private void tickAction() {
        int frame = entityData.get(DATA_ACTION_FRAME);
        if (currentAction == EarwigAction.CLAMP && frame == CLAMP_HOLD_FRAME && clampRemainingTicks > 0) {
            return; // tickClampHold keeps running until release, including all four damage pulses.
        }
        frame++;
        entityData.set(DATA_ACTION_FRAME, frame);
        if (frame == currentAction.impact) {
            executeActionImpact(currentAction, getTarget());
        }
        if (frame >= currentAction.duration) {
            finishAction();
        }
    }

    private void finishAction() {
        if (this.currentAction != null) {
            boolean enraged = this.getPhase() >= 2;
            int cd = enraged ? this.currentAction.enragedCooldown : this.currentAction.cooldown;
            cooldowns.put(this.currentAction, cd);
        }
        this.currentAction = null;
        this.entityData.set(DATA_ACTION_FRAME, -1);
        this.entityData.set(DATA_ACTION, -1);
    }

    private void executeActionImpact(EarwigAction action, @Nullable LivingEntity target) {
        if (!(this.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        boolean enraged = this.getPhase() >= 2;

        switch (action) {
            case SWEEP -> {
                // ハサミ薙ぎ払い: wide 150° frontal sweep, 13.5–15 magic dmg + Weakness III (12s)
                serverLevel.playSound(null, this.blockPosition(), ModSounds.UNDERWORLD_EARWIG_SNAP.get(),
                        SoundSource.HOSTILE, 2.4F, 0.8F);
                Vec3 look = Vec3.directionFromRotation(0.0F, this.yBodyRot).normalize();
                AABB box = this.getBoundingBox().inflate(7.0D, 2.5D, 7.0D);
                float dmg = enraged ? 15.0F : 13.5F;
                for (LivingEntity victim : serverLevel.getEntitiesOfClass(LivingEntity.class, box,
                        e -> e != this && e.isAlive() && !isAlliedMinion(e))) {
                    Vec3 toVictim = victim.position().subtract(this.position());
                    double dist = toVictim.horizontalDistance();
                    if (dist <= 9.0D) {
                        Vec3 dir = new Vec3(toVictim.x, 0, toVictim.z).normalize();
                        if (look.dot(dir) >= -0.25D || dist <= 3.5D) {
                            victim.hurt(magicAttack(this), dmg);
                            applyWeakness(victim, 240);
                            victim.push(dir.x * 1.1D, 0.35D, dir.z * 1.1D);
                        }
                    }
                }
                for (int i = -4; i <= 4; i++) {
                    double yawRad = Math.toRadians(this.yBodyRot + i * 18.0D);
                    double px = this.getX() - Math.sin(yawRad) * 6.0D;
                    double pz = this.getZ() + Math.cos(yawRad) * 6.0D;
                    serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, px, this.getY() + 1.4D, pz,
                            6, 0.3D, 0.2D, 0.3D, 0.04D);
                }
            }
            case CLAMP -> {
                // 冥界挟殺: clamp primary target if within range (initial strike + 3s restraint hold)
                serverLevel.playSound(null, this.blockPosition(), ModSounds.UNDERWORLD_EARWIG_SNAP.get(),
                        SoundSource.HOSTILE, 2.6F, 0.65F);
                LivingEntity victim = target;
                if (victim == null || !victim.isAlive() || this.distanceToSqr(victim) > 8.5D * 8.5D) {
                    List<LivingEntity> nearby = serverLevel.getEntitiesOfClass(LivingEntity.class,
                            this.getBoundingBox().inflate(5.5D, 2.0D, 5.5D),
                            e -> e != this && e.isAlive() && !isAlliedMinion(e));
                    victim = nearby.isEmpty() ? null : nearby.get(0);
                }
                if (victim != null) {
                    this.clampedTargetUUID = victim.getUUID();
                    this.clampRemainingTicks = CLAMP_HOLD_TICKS;
                    applyWeakness(victim, 300);
                    serverLevel.sendParticles(ParticleTypes.WITCH,
                            victim.getX(), victim.getY() + 1.0D, victim.getZ(),
                            24, 0.6D, 0.6D, 0.6D, 0.08D);
                }
            }
            case SLASH_WAVE -> {
                // 冥界斬波: mid-range piercing magic shockwave (up to 24 blocks)
                serverLevel.playSound(null, this.blockPosition(), ModSounds.UNDERWORLD_EARWIG_SNAP.get(),
                        SoundSource.HOSTILE, 2.5F, 1.25F);
                Vec3 origin = this.position().add(0.0D, 1.6D, 0.0D);
                Vec3 dir;
                if (target != null && target.isAlive()) {
                    dir = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D).subtract(origin).normalize();
                } else {
                    dir = Vec3.directionFromRotation(0.0F, this.yBodyRot).normalize();
                }
                float dmg = enraged ? 14.5F : 12.5F;
                java.util.Set<UUID> hitIds = new java.util.HashSet<>();
                for (int step = 2; step <= 24; step++) {
                    Vec3 pt = origin.add(dir.scale(step));
                    serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pt.x, pt.y, pt.z,
                            5, 0.35D, 0.35D, 0.35D, 0.03D);
                    if (step % 3 == 0) {
                        serverLevel.sendParticles(ParticleTypes.SONIC_BOOM, pt.x, pt.y, pt.z,
                                1, 0.0D, 0.0D, 0.0D, 0.0D);
                    }
                    AABB slice = new AABB(pt.x - 1.6D, pt.y - 1.6D, pt.z - 1.6D,
                            pt.x + 1.6D, pt.y + 1.6D, pt.z + 1.6D);
                    for (LivingEntity victim : serverLevel.getEntitiesOfClass(LivingEntity.class, slice,
                            e -> e != this && e.isAlive() && !isAlliedMinion(e))) {
                        if (hitIds.add(victim.getUUID())) {
                            victim.hurt(magicAttack(this), dmg);
                            applyWeakness(victim, 240);
                        }
                    }
                }
            }
            case MIASMA -> {
                // 冥界の瘴気: surrounding AoE (12-block radius) dealing 14–15 magic dmg + Weakness III (15s)
                serverLevel.playSound(null, this.blockPosition(), ModSounds.UNDERWORLD_EARWIG_ROAR.get(),
                        SoundSource.HOSTILE, 3.0F, 0.85F);
                float dmg = enraged ? 15.0F : 14.0F;
                AABB box = this.getBoundingBox().inflate(10.0D, 4.0D, 10.0D);
                for (LivingEntity victim : serverLevel.getEntitiesOfClass(LivingEntity.class, box,
                        e -> e != this && e.isAlive() && !isAlliedMinion(e))) {
                    if (this.distanceToSqr(victim) <= 12.5D * 12.5D) {
                        victim.hurt(magicAttack(this), dmg);
                        applyWeakness(victim, 300);
                    }
                }
                for (int ring = 0; ring < 36; ring++) {
                    double rad = (Math.PI * 2.0D * ring) / 36.0D;
                    double px = this.getX() + Math.cos(rad) * 8.0D;
                    double pz = this.getZ() + Math.sin(rad) * 8.0D;
                    serverLevel.sendParticles(ParticleTypes.WITCH, px, this.getY() + 1.2D, pz,
                            4, 0.5D, 0.6D, 0.5D, 0.08D);
                    serverLevel.sendParticles(ParticleTypes.SOUL, px, this.getY() + 0.8D, pz,
                            2, 0.4D, 0.5D, 0.4D, 0.04D);
                }
            }
            case BITE -> {
                // Fast close-range magic bite (12–13 magic dmg + Weakness III 10s)
                serverLevel.playSound(null, this.blockPosition(), SoundEvents.RAVAGER_ATTACK,
                        SoundSource.HOSTILE, 1.5F, 1.3F);
                float dmg = enraged ? 13.0F : 12.0F;
                if (target != null && target.isAlive() && this.distanceToSqr(target) <= 6.2D * 6.2D) {
                    target.hurt(magicAttack(this), dmg);
                    applyWeakness(target, 200);
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !this.level().isClientSide && this.isAlive() && currentAction == null) {
            this.triggerAnim("hurt_controller", "hurt");
        }
        return hurt;
    }

    @Override
    public boolean doHurtTarget(Entity entity) {
        if (entity instanceof LivingEntity living && !isAlliedMinion(living)) {
            float dmg = this.getPhase() >= 2 ? 14.0F : 12.0F;
            boolean ok = living.hurt(magicAttack(this), dmg);
            if (ok) {
                applyWeakness(living, 220);
            }
            return ok;
        }
        return false;
    }

    @Override
    protected void tickDeath() {
        ++this.deathTime;
        if (this.deathTime >= 60 && !this.level().isClientSide() && !this.isRemoved()) {
            this.level().broadcastEntityEvent(this, (byte) 60);
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    public void die(DamageSource cause) {
        super.die(cause);
        this.clampedTargetUUID = null;
        this.clampRemainingTicks = 0;
        if (this.level() instanceof ServerLevel serverLevel) {
            // Despawn all summoned Small Earwigs immediately
            List<SmallEarwigEntity> minions = serverLevel.getEntitiesOfClass(
                    SmallEarwigEntity.class,
                    this.getBoundingBox().inflate(128.0D),
                    m -> this.getUUID().equals(m.getOwnerBossUUID()));
            for (SmallEarwigEntity m : minions) {
                m.discard();
            }
            syncUnderworldDomainToNearbyPlayers(serverLevel, false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (this.level() instanceof ServerLevel serverLevel) {
            syncUnderworldDomainToNearbyPlayers(serverLevel, false);
        }
    }

    @Override
    protected void dropCustomDeathLoot(DamageSource source, int looting, boolean recentlyHit) {
        super.dropCustomDeathLoot(source, looting, recentlyHit);

        // 1. Unique Weapon: ハサミムシの尻尾
        this.spawnAtLocation(new ItemStack(ModItems.EARWIG_TAIL_WEAPON.get()));

        // 2. 2 Shulker Boxes completely packed with 64-stacks of ハサミムシの肉 (2 * 27 * 64 = 3,456)
        for (int box = 0; box < 2; box++) {
            this.spawnAtLocation(createPackedMeatShulkerBox());
        }
    }

    private ItemStack createPackedMeatShulkerBox() {
        ItemStack shulker = new ItemStack(Items.PURPLE_SHULKER_BOX);
        NonNullList<ItemStack> contents = NonNullList.withSize(27, ItemStack.EMPTY);
        for (int slot = 0; slot < 27; slot++) {
            contents.set(slot, new ItemStack(ModItems.EARWIG_MEAT.get(), 64));
        }
        CompoundTag blockEntityTag = new CompoundTag();
        ContainerHelper.saveAllItems(blockEntityTag, contents);
        BlockItem.setBlockEntityData(shulker, BlockEntityType.SHULKER_BOX, blockEntityTag);
        return shulker;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.SPIDER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ModSounds.UNDERWORLD_EARWIG_ROAR.get();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new BossAnimationController<>(this, 4,
                () -> isDeadOrDying() ? -1 : entityData.get(DATA_ACTION_FRAME), state -> {
            if (this.isDeadOrDying()) {
                return state.setAndContinue(DEATH_ANIM);
            }
            int actionOrdinal = this.entityData.get(DATA_ACTION);
            int serial = this.entityData.get(DATA_ACTION_SERIAL);
            if (actionOrdinal >= 0 && actionOrdinal < EarwigAction.values().length) {
                EarwigAction action = EarwigAction.values()[actionOrdinal];
                if (serial != clientLastSerial) {
                    clientLastSerial = serial;
                    state.getController().forceAnimationReset();
                }
                return state.setAndContinue(action.animation);
            }
            if (state.isMoving()) {
                return state.setAndContinue(WALK_ANIM);
            }
            return state.setAndContinue(IDLE_ANIM);
        }));

        controllers.add(new AnimationController<>(this, "hurt_controller", 0, state ->
                !isDeadOrDying() && entityData.get(DATA_ACTION) < 0 && state.getController().isPlayingTriggeredAnimation()
                        ? PlayState.CONTINUE : PlayState.STOP)
                .triggerableAnim("hurt", HURT_ANIM).receiveTriggeredAnimations());
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animCache;
    }

    private class EarwigCombatGoal extends Goal {
        EarwigCombatGoal() {
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = UnderworldEarwigEntity.this.getTarget();
            return (target != null && target.isAlive()) || currentAction != null;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void tick() {
            LivingEntity target = UnderworldEarwigEntity.this.getTarget();

            if (currentAction != null) {
                UnderworldEarwigEntity.this.getNavigation().stop();
                if (target != null && target.isAlive()) {
                    UnderworldEarwigEntity.this.getLookControl().setLookAt(target, 30.0F, 30.0F);
                }
                return;
            }

            if (target == null || !target.isAlive()) {
                return;
            }

            UnderworldEarwigEntity.this.getLookControl().setLookAt(target, 30.0F, 30.0F);
            double distSq = UnderworldEarwigEntity.this.distanceToSqr(target);
            boolean enraged = UnderworldEarwigEntity.this.getPhase() >= 2;

            // Pick highest-priority ready action in range
            EarwigAction chosen = null;
            for (EarwigAction candidate : EarwigAction.values()) {
                if (cooldowns.get(candidate) <= 0 && candidate.inRange(distSq, enraged)) {
                    chosen = candidate;
                    break;
                }
            }

            if (chosen != null) {
                startAction(chosen);
                return;
            }

            // Otherwise chase target
            if (distSq > 4.0D * 4.0D) {
                UnderworldEarwigEntity.this.getNavigation().moveTo(target, enraged ? 1.15D : 1.0D);
            } else {
                UnderworldEarwigEntity.this.getNavigation().stop();
            }
        }
    }
}
