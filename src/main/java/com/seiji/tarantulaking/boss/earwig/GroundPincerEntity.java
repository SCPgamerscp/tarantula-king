package com.seiji.tarantulaking.boss.earwig;

import com.seiji.tarantulaking.core.registry.ModEntities;
import com.seiji.tarantulaking.core.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.List;
import java.util.UUID;

/**
 * 専用武器『ハサミムシの尻尾』で殴った相手の足元から突き出てバチンと挟む拘束エンティティ。
 * - 20秒間 (400 ticks) の完全位置固定・移動不能のみ（追加スリップダメージなし）
 * - 他MODボスを含め複数体を同時に拘束可能
 */
public class GroundPincerEntity extends Entity implements GeoEntity {
    public static final int DEFAULT_DURATION_TICKS = 400; // 20 seconds
    private static final int RETRACT_TICKS = 8;

    private static final EntityDataAccessor<Float> DATA_VISUAL_SCALE =
            SynchedEntityData.defineId(GroundPincerEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_RETRACTING =
            SynchedEntityData.defineId(GroundPincerEntity.class, EntityDataSerializers.BOOLEAN);

    private static final RawAnimation EMERGE_AND_HOLD = RawAnimation.begin()
            .thenPlay("animation.ground_pincer.emerge_clamp")
            .thenLoop("animation.ground_pincer.hold");
    private static final RawAnimation RETRACT_ANIM = RawAnimation.begin()
            .thenPlayAndHold("animation.ground_pincer.retract");

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);

    @Nullable
    private UUID targetUUID;
    private double anchorX;
    private double anchorY;
    private double anchorZ;
    private int remainingTicks = DEFAULT_DURATION_TICKS;

    public GroundPincerEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /**
     * Spawns a new GroundPincerEntity under the target, or refreshes an existing one on the same target.
     * Supports restraining multiple distinct targets simultaneously.
     */
    public static void clampTarget(ServerLevel level, LivingEntity target, int durationTicks) {
        List<GroundPincerEntity> existing = level.getEntitiesOfClass(
                GroundPincerEntity.class,
                target.getBoundingBox().inflate(4.0D),
                p -> target.getUUID().equals(p.targetUUID) && !p.isRemoved());
        if (!existing.isEmpty()) {
            GroundPincerEntity pincer = existing.get(0);
            pincer.remainingTicks = Math.max(durationTicks, RETRACT_TICKS + 1);
            pincer.entityData.set(DATA_RETRACTING, false);
            level.playSound(null, target.blockPosition(), ModSounds.UNDERWORLD_EARWIG_SNAP.get(),
                    SoundSource.PLAYERS, 1.4F, 1.1F);
            return;
        }

        GroundPincerEntity pincer = ModEntities.GROUND_PINCER.get().create(level);
        if (pincer != null) {
            pincer.targetUUID = target.getUUID();
            pincer.anchorX = target.getX();
            pincer.anchorY = target.getY();
            pincer.anchorZ = target.getZ();
            pincer.remainingTicks = durationTicks;
            float scale = Mth.clamp(Math.max(target.getBbWidth() * 0.9F, target.getBbHeight() * 0.55F), 0.95F, 4.0F);
            pincer.entityData.set(DATA_VISUAL_SCALE, scale);
            pincer.moveTo(pincer.anchorX, pincer.anchorY, pincer.anchorZ, target.getYRot(), 0.0F);
            level.addFreshEntity(pincer);
            level.playSound(null, target.blockPosition(), ModSounds.UNDERWORLD_EARWIG_SNAP.get(),
                    SoundSource.PLAYERS, 1.6F, 0.95F);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    pincer.anchorX, pincer.anchorY + 0.5D, pincer.anchorZ,
                    18, 0.6D, 0.3D, 0.6D, 0.06D);
        }
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DATA_VISUAL_SCALE, 1.0F);
        this.entityData.define(DATA_RETRACTING, false);
    }

    public float getVisualScale() {
        return this.entityData.get(DATA_VISUAL_SCALE);
    }

    public boolean isRetracting() {
        return this.entityData.get(DATA_RETRACTING);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        ServerLevel serverLevel = (ServerLevel) this.level();
        Entity targetEntity = targetUUID != null ? serverLevel.getEntity(targetUUID) : null;

        if (!(targetEntity instanceof LivingEntity target) || !target.isAlive()) {
            if (!isRetracting()) {
                this.entityData.set(DATA_RETRACTING, true);
                this.remainingTicks = Math.min(this.remainingTicks, RETRACT_TICKS);
            }
        } else if (remainingTicks > RETRACT_TICKS) {
            // Pure complete position lock & immobilization (no extra damage)
            target.setDeltaMovement(Vec3.ZERO);
            target.hurtMarked = true;
            target.fallDistance = 0.0F;
            if (target.distanceToSqr(anchorX, anchorY, anchorZ) > 0.01D) {
                target.teleportTo(anchorX, anchorY, anchorZ);
            }
            if (target instanceof Mob mob) {
                mob.getNavigation().stop();
            }
            if (this.tickCount % 10 == 0) {
                serverLevel.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        anchorX, anchorY + 0.4D, anchorZ,
                        3, 0.45D, 0.25D, 0.45D, 0.02D);
            }
        } else {
            this.entityData.set(DATA_RETRACTING, true);
        }

        remainingTicks--;
        if (remainingTicks <= 0) {
            this.discard();
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("TargetUUID")) {
            this.targetUUID = tag.getUUID("TargetUUID");
        }
        this.anchorX = tag.getDouble("AnchorX");
        this.anchorY = tag.getDouble("AnchorY");
        this.anchorZ = tag.getDouble("AnchorZ");
        this.remainingTicks = tag.getInt("RemainingTicks");
        if (tag.contains("VisualScale")) {
            this.entityData.set(DATA_VISUAL_SCALE, tag.getFloat("VisualScale"));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (this.targetUUID != null) {
            tag.putUUID("TargetUUID", this.targetUUID);
        }
        tag.putDouble("AnchorX", this.anchorX);
        tag.putDouble("AnchorY", this.anchorY);
        tag.putDouble("AnchorZ", this.anchorZ);
        tag.putInt("RemainingTicks", this.remainingTicks);
        tag.putFloat("VisualScale", this.getVisualScale());
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "pincer_controller", 2, state -> {
            if (this.isRetracting()) {
                return state.setAndContinue(RETRACT_ANIM);
            }
            return state.setAndContinue(EMERGE_AND_HOLD);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animCache;
    }
}
