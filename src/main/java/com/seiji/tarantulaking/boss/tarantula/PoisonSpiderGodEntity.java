package com.seiji.tarantulaking.boss.tarantula;

import com.seiji.tarantulaking.core.boss.AbstractInsectBoss;
import com.seiji.tarantulaking.core.boss.BossAnimationController;
import com.seiji.tarantulaking.core.boss.InsectMinion;
import com.seiji.tarantulaking.core.network.ModNetwork;
import com.seiji.tarantulaking.core.network.PoisonMoonSyncPacket;
import com.seiji.tarantulaking.core.registry.ModEffects;
import com.seiji.tarantulaking.core.registry.ModEntities;
import com.seiji.tarantulaking.core.registry.ModItems;
import com.seiji.tarantulaking.core.registry.ModSounds;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleOptions;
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
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.EnumMap;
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
 * - Constant Regeneration X (stopped 10s per Bane of Arthropods hit; 99% DR without Bane)
 * - Attacks: Bite, Slash, Predation, Summon, Web Snare, Venom Fan, Phase 2 Quake
 * - Phase 2 Domain: Night + Poison Moon + Spider/Cave Spider swarm (ATK 15, HP 40, cap 120, despawn on death)
 * - Drops: Unbreakable Venom God Sword + 3 packed Shulker Boxes of Spider Legs (5,184 total)
 */
public class PoisonSpiderGodEntity extends AbstractInsectBoss implements GeoEntity {
    public static final int MAX_ACTIVE_MINIONS = 120;

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("animation.goliath_tarantula.idle");
    private static final RawAnimation ANIM_WALK = RawAnimation.begin().thenLoop("animation.goliath_tarantula.walk");
    private static final RawAnimation ANIM_DEATH = RawAnimation.begin().thenPlayAndHold("animation.goliath_tarantula.death");

    private static final EntityDataAccessor<String> DATA_ACTION_ANIM =
            SynchedEntityData.defineId(PoisonSpiderGodEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> DATA_ACTION_FRAME =
            SynchedEntityData.defineId(PoisonSpiderGodEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);
    private final Set<UUID> activeMinions = new HashSet<>();

    private static final SpiderAction[] ACTIONS = SpiderAction.values();
    private static final float FAN_ANGLE = 25;
    private final EnumMap<SpiderAction, Integer> readyAt = new EnumMap<>(SpiderAction.class);
    private final Set<UUID> struck = new HashSet<>();
    private int combatTicks;
    private int phase2SwarmTicker;
    @Nullable private SpiderAction currentAction;
    @Nullable private LivingEntity actionTarget;
    private float actionYaw;
    private Vec3 aim = Vec3.ZERO;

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
        this.entityData.define(DATA_ACTION_FRAME, -1);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15D, true) {
            @Override
            public void tick() {
                if (currentAction == null) super.tick();
            }

            @Override
            protected void checkAndPerformAttack(LivingEntity target, double distanceSq) {
                // Use vanilla pursuit only. Even basic attacks have a timed bite frame.
            }
        });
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

    @Override
    protected void onPhaseTransition(int oldPhase, int newPhase) {
        if (newPhase == 2 && this.level() instanceof ServerLevel serverLevel) {
            this.bossEvent.setColor(BossEvent.BossBarColor.GREEN);
            startAction(SpiderAction.ROAR, getTarget());

            // Force night for the Poison Moon domain
            serverLevel.setDayTime(18000L);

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

    private boolean validVictim(@Nullable LivingEntity victim) {
        return victim != null && victim != this && victim.isAlive() && victim.level() == level()
                && canAttack(victim) && !isAlliedTo(victim)
                && !(victim instanceof InsectMinion m && getUUID().equals(m.getOwnerBossUUID()));
    }

    private void startAction(SpiderAction action, @Nullable LivingEntity target) {
        currentAction = action;
        entityData.set(DATA_ACTION_FRAME, 0);
        actionTarget = target;
        aim = target == null ? position() : target.position();
        actionYaw = target == null ? getYRot() :
                (float) Math.toDegrees(Math.atan2(getX() - aim.x, aim.z - getZ()));
        struck.clear();
        getNavigation().stop();
        faceAim();
        entityData.set(DATA_ACTION_ANIM, action.name());
        readyAt.put(action, combatTicks + (getPhase() >= 2 ? action.enragedCooldown : action.cooldown));
    }

    private void faceAim() {
        setYRot(actionYaw);
        setYHeadRot(actionYaw);
        setYBodyRot(actionYaw);
        setSpeed(0);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        if (getPhase() == 1 && getHealth() <= getMaxHealth() * 0.5F) {
            advancePhase(2);
            return;
        }

        if (getPhase() >= 2) {
            if (tickCount % 40 == 0) {
                long dayTime = level.getDayTime() % 24000L;
                if (dayTime < 13000L || dayTime > 23000L) {
                    level.setDayTime(18000L);
                }
                syncPoisonMoonToNearbyPlayers(level, true);
            }
            if (++phase2SwarmTicker >= 100) {
                phase2SwarmTicker = 0;
                summonSpiderWave(level, 8);
            }
        }

        LivingEntity target = getTarget();
        if (validVictim(target)) combatTicks++;
        if (currentAction != null) {
            getNavigation().stop();
            faceAim();
            int actionTick = entityData.get(DATA_ACTION_FRAME) + 1;
            entityData.set(DATA_ACTION_FRAME, actionTick);
            tickAction(level, currentAction, actionTick);
            if (actionTick >= currentAction.duration) {
                currentAction = null;
                actionTarget = null;
                entityData.set(DATA_ACTION_ANIM, "");
                entityData.set(DATA_ACTION_FRAME, -1);
            }
            return;
        }
        if (!validVictim(target) || !hasLineOfSight(target)) return;

        double distanceSq = distanceToSqr(target);
        // Declaration order gives special attacks priority over a normal bite.
        for (SpiderAction action : ACTIONS) {
            if (combatTicks >= readyAt.getOrDefault(action, action.initialDelay)
                    && action.inRange(distanceSq, getPhase() >= 2)
                    && (action != SpiderAction.LEAP || onGround())) {
                startAction(action, target);
                break;
            }
        }
    }

    private void tickAction(ServerLevel level, SpiderAction action, int tick) {
        int offset = tick - action.impact;
        switch (action) {
            case BITE -> {
                if (offset == 0 && canReachTarget(4.5)) doHurtTarget(actionTarget);
            }
            case SLASH -> {
                if (offset == 0) performHighSpeedSlash(level);
            }
            case RESTRAINT -> tickFangRestraint(level, offset);
            case LEAP -> tickLeapBite(level, offset);
            case WEB -> tickWeb(level, offset);
            case VENOM -> tickVenom(level, offset);
            case QUAKE -> tickQuake(level, offset);
            case SUMMON -> {
                if (offset == 0) summonSpiderWave(level, getPhase() >= 2 ? 10 : 5);
            }
            case ROAR -> {
                if (offset == 0) playSound(ModSounds.POISON_SPIDER_GOD_ROAR.get(), 4, 0.8F);
            }
        }
    }

    private boolean canReachTarget(double reach) {
        return validVictim(actionTarget) && distanceToSqr(actionTarget) <= reach * reach
                && hasLineOfSight(actionTarget);
    }

    private void performHighSpeedSlash(ServerLevel level) {
        playSound(ModSounds.POISON_SPIDER_GOD_SLASH.get(), 2.5F, 1.2F);
        for (LivingEntity victim : nearby(level, position(), 9, 3)) {
            if (victim.hurt(damageSources().mobAttack(this), getPhase() >= 2 ? 32 : 24)) {
                applyVenomDebuffs(victim);
            }
        }
        ring(level, ParticleTypes.SWEEP_ATTACK, position().add(0, 1, 0), 5, 12);
    }

    private void tickFangRestraint(ServerLevel level, int offset) {
        if (offset == -5) playSound(SoundEvents.SPIDER_AMBIENT, 2.5F, 0.5F);
        if (offset < 0 || offset > 48 || actionTarget == null) return;
        Vec3 hold = position().add(Vec3.directionFromRotation(0, actionYaw).scale(3.8)).add(0, 1.2, 0);
        if (!canReachTarget(offset == 0 ? 8 : 6)
                || !level.noCollision(actionTarget, actionTarget.getBoundingBox().move(hold.subtract(actionTarget.position())))) {
            actionTarget = null;
            return;
        }
        actionTarget.teleportTo(hold.x, hold.y, hold.z);
        actionTarget.setDeltaMovement(Vec3.ZERO);
        actionTarget.hurtMarked = true;
        actionTarget.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 9, false, false));
        if (offset % 15 == 0 && actionTarget.hurt(damageSources().mobAttack(this), 18)) {
            applyVenomDebuffs(actionTarget);
            heal(20);
            level.sendParticles(ParticleTypes.CRIMSON_SPORE, hold.x, hold.y, hold.z, 12, 0.5, 0.5, 0.5, 0.05);
        }
    }

    private void tickLeapBite(ServerLevel level, int offset) {
        if (offset == 0) {
            Vec3 direction = Vec3.directionFromRotation(0, actionYaw);
            double speed = Math.min(3.8, aim.subtract(position()).horizontalDistance() / 5.3);
            setDeltaMovement(direction.scale(speed).add(0, 0.52, 0));
            hasImpulse = true;
        }
        if (offset > 0 && offset <= 14 && canReachTarget(4.5)) {
            float damage = getPhase() >= 2 ? 36 : 28;
            if (actionTarget.hurt(damageSources().mobAttack(this), damage)) {
                applyVenomDebuffs(actionTarget);
                heal(damage * 0.75F);
                level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, actionTarget.getX(), actionTarget.getY() + 1,
                        actionTarget.getZ(), 10, 0.6, 0.6, 0.6, 0.1);
            }
            actionTarget = null; // One bite per flight, even if blocked.
        }
    }

    private List<LivingEntity> nearby(ServerLevel level, Vec3 center, double radius, double height) {
        AABB box = new AABB(center, center).inflate(radius, height, radius);
        return level.getEntitiesOfClass(LivingEntity.class, box, e -> validVictim(e)
                && e.position().subtract(center).horizontalDistanceSqr() <= radius * radius
                && hasLineOfSight(e));
    }

    private void ring(ServerLevel level, ParticleOptions particle, Vec3 center, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double angle = i * 2 * Math.PI / points;
            level.sendParticles(particle, center.x + radius * Math.cos(angle), center.y + 0.15,
                    center.z + radius * Math.sin(angle), 1, 0, 0, 0, 0);
        }
    }

    private void tickWeb(ServerLevel level, int offset) {
        if (offset < 0 && offset % 4 == 0) {
            ring(level, ParticleTypes.END_ROD, aim, 3, 16);
        }
        if (offset != 0) return;
        level.playSound(null, aim.x, aim.y, aim.z, SoundEvents.SLIME_SQUISH, getSoundSource(), 2, 1.4F);
        level.sendParticles(ParticleTypes.POOF, aim.x, aim.y + 0.5, aim.z, 40, 1.4, 0.5, 1.4, 0.02);
        for (LivingEntity victim : nearby(level, aim, 3, 2)) {
            if (victim.hurt(damageSources().mobAttack(this), 8)) {
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 3));
            }
        }
    }

    private void tickVenom(ServerLevel level, int offset) {
        if (offset > 0) return;
        Vec3 forward = Vec3.directionFromRotation(0, actionYaw);
        if (offset < 0) {
            if (offset % 4 != 0) return;
            // Trace both edges of the locked cone during the wind-up.
            for (int side : new int[]{-1, 1}) {
                Vec3 edge = Vec3.directionFromRotation(0, actionYaw + side * FAN_ANGLE);
                for (int r = 4; r <= 16; r += 2) {
                    Vec3 p = position().add(edge.scale(r));
                    level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.x, p.y + 0.35, p.z, 1, 0, 0, 0, 0);
                }
            }
            return;
        }
        playSound(SoundEvents.LLAMA_SPIT, 3, 0.65F);
        for (int i = -5; i <= 5; i++) {
            Vec3 ray = Vec3.directionFromRotation(0, actionYaw + i * FAN_ANGLE / 5);
            for (int r = 3; r <= 16; r += 2) {
                Vec3 p = position().add(ray.scale(r));
                level.sendParticles(ParticleTypes.ITEM_SLIME, p.x, p.y + 1, p.z, 4, 0.35, 0.4, 0.35, 0.05);
            }
        }
        for (LivingEntity victim : nearby(level, position(), 16, 3)) {
            Vec3 delta = victim.position().subtract(position());
            if (forward.dot(delta) >= Math.cos(Math.toRadians(FAN_ANGLE)) * delta.horizontalDistance()
                    && victim.hurt(damageSources().mobAttack(this), getPhase() >= 2 ? 16 : 12)) {
                victim.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1));
            }
        }
    }

    private void tickQuake(ServerLevel level, int offset) {
        if (offset < 0) {
            if (offset % 5 == 0) ring(level, ParticleTypes.FLAME, position(), 3, 16);
            return;
        }
        if (offset == 0) playSound(SoundEvents.GENERIC_EXPLODE, 3, 0.65F);
        if (offset > 11) return;
        double radius = 3 + offset;
        ring(level, ParticleTypes.CLOUD, position(), radius, 32);
        for (LivingEntity victim : nearby(level, position(), radius, 0.6)) {
            Vec3 delta = victim.position().subtract(position());
            if ((offset == 0 || delta.horizontalDistance() > radius - 1)
                    && victim.onGround() && struck.add(victim.getUUID())
                    && victim.hurt(damageSources().mobAttack(this), 22)) {
                victim.knockback(1.4, -delta.x, -delta.z);
            }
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
        controllers.add(new BossAnimationController<>(this, 1,
                () -> isDeadOrDying() ? -1 : entityData.get(DATA_ACTION_FRAME), state -> {
            if (this.isDeadOrDying()) {
                return state.setAndContinue(ANIM_DEATH);
            }
            String action = this.entityData.get(DATA_ACTION_ANIM);
            if (!action.isEmpty()) {
                return state.setAndContinue(SpiderAction.valueOf(action).animation);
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
