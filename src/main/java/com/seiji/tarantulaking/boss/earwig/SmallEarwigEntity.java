package com.seiji.tarantulaking.boss.earwig;

import com.seiji.tarantulaking.core.boss.AbstractInsectBoss;
import com.seiji.tarantulaking.core.boss.InsectMinion;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobType;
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
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 冥界ハサミムシの眷属『小さなハサミムシ』:
 * - HP 40 / 常時 耐性III (amplifier 2) + 再生II (amplifier 1)
 * - 攻撃は魔法ダメージ 8〜10 + 弱体化
 * - 親ボスモデルを縮小表示 (0.22倍)
 * - ボス撃破で消滅・モブバトル互換（同士討ちなし・タゲ同期）
 */
public class SmallEarwigEntity extends Monster implements GeoEntity, InsectMinion {
    private static final RawAnimation IDLE_ANIM = RawAnimation.begin().thenLoop("animation.earwig.idle");
    private static final RawAnimation WALK_ANIM = RawAnimation.begin().thenLoop("animation.earwig.walk");
    private static final RawAnimation BITE_ANIM = RawAnimation.begin().thenPlay("animation.earwig.attack_bite");
    private static final RawAnimation DEATH_ANIM = RawAnimation.begin().thenPlayAndHold("animation.earwig.death");

    private final AnimatableInstanceCache animCache = GeckoLibUtil.createInstanceCache(this);

    @Nullable
    private UUID ownerBossUUID;

    public SmallEarwigEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    public MobType getMobType() {
        return MobType.ARTHROPOD;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, true));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8D));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 16.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    @Nullable
    public UUID getOwnerBossUUID() {
        return ownerBossUUID;
    }

    @Override
    public void setOwnerBossUUID(@Nullable UUID uuid) {
        this.ownerBossUUID = uuid;
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        if (target != null && ownerBossUUID != null) {
            if (target.getUUID().equals(ownerBossUUID)) {
                return;
            }
            if (target instanceof InsectMinion other && ownerBossUUID.equals(other.getOwnerBossUUID())) {
                return;
            }
        }
        super.setTarget(target);
    }

    @Override
    public boolean doHurtTarget(Entity entity) {
        if (entity instanceof LivingEntity living) {
            if (ownerBossUUID != null && (living.getUUID().equals(ownerBossUUID)
                    || (living instanceof InsectMinion m && ownerBossUUID.equals(m.getOwnerBossUUID())))) {
                return false;
            }
            float magicDmg = 8.0F + this.random.nextFloat() * 2.0F; // 8–10 magic damage
            boolean hit = living.hurt(UnderworldEarwigEntity.magicAttack(this), magicDmg);
            if (hit) {
                // Weakness II (10s)
                living.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200, 1));
                this.triggerAnim("attack_controller", "bite");
            }
            return hit;
        }
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();

        // Maintain Resistance III (amplifier 2) and Regeneration II (amplifier 1)
        MobEffectInstance res = this.getEffect(MobEffects.DAMAGE_RESISTANCE);
        if (res == null || res.getAmplifier() < 2 || res.getDuration() < 40) {
            this.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, 2, false, true));
        }
        MobEffectInstance reg = this.getEffect(MobEffects.REGENERATION);
        if (reg == null || reg.getAmplifier() < 1 || reg.getDuration() < 40) {
            this.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1, false, true));
        }

        if (ownerBossUUID != null && this.level() instanceof ServerLevel serverLevel) {
            Entity owner = serverLevel.getEntity(ownerBossUUID);
            if (!(owner instanceof AbstractInsectBoss boss) || !boss.isAlive()) {
                this.discard();
                return;
            }
            LivingEntity bossTarget = boss.getTarget();
            if (bossTarget != null && bossTarget.isAlive() && this.getTarget() != bossTarget) {
                this.setTarget(bossTarget);
            }
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerBossUUID != null) {
            tag.putUUID("OwnerBossUUID", ownerBossUUID);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("OwnerBossUUID")) {
            this.ownerBossUUID = tag.getUUID("OwnerBossUUID");
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main_controller", 4, state -> {
            if (this.isDeadOrDying()) {
                return state.setAndContinue(DEATH_ANIM);
            }
            if (state.isMoving()) {
                return state.setAndContinue(WALK_ANIM);
            }
            return state.setAndContinue(IDLE_ANIM);
        }));
        controllers.add(new AnimationController<>(this, "attack_controller", 0, state -> PlayState.STOP)
                .triggerableAnim("bite", BITE_ANIM));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.animCache;
    }
}
