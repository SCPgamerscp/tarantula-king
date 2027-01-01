package com.seiji.tarantulaking.boss.tarantula;

import com.seiji.tarantulaking.core.boss.AbstractInsectBoss;
import com.seiji.tarantulaking.core.boss.InsectMinion;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.UUID;

public class VenomMinionSpiderEntity extends Spider implements InsectMinion {
    @Nullable
    private UUID ownerBossUUID;

    public VenomMinionSpiderEntity(EntityType<? extends Spider> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Spider.createAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.ATTACK_DAMAGE, 15.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.26D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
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
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (ownerBossUUID != null && this.level() instanceof ServerLevel serverLevel) {
            Entity owner = serverLevel.getEntity(ownerBossUUID);
            if (!(owner instanceof AbstractInsectBoss boss) || !boss.isAlive()) {
                // Despawn immediately when boss is defeated
                this.discard();
                return;
            }
            // Mob Battle compatible automatic target sync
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
}
