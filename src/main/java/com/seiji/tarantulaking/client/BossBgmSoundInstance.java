package com.seiji.tarantulaking.client;

import com.seiji.tarantulaking.core.network.BossDomainType;
import com.seiji.tarantulaking.core.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

public class BossBgmSoundInstance extends AbstractTickableSoundInstance {
    private final int bossEntityId;
    private final BossDomainType domainType;

    public BossBgmSoundInstance(int bossEntityId, BossDomainType domainType) {
        super(resolveSound(domainType), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
        this.bossEntityId = bossEntityId;
        this.domainType = domainType;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.85F;
        this.relative = true;
    }

    private static SoundEvent resolveSound(BossDomainType type) {
        return switch (type) {
            case UNDERWORLD_MOON -> ModSounds.UNDERWORLD_EARWIG_BGM.get();
            default -> ModSounds.POISON_SPIDER_GOD_BGM.get();
        };
    }

    public BossDomainType getDomainType() {
        return domainType;
    }

    public int getBossEntityId() {
        return bossEntityId;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || PoisonMoonClientHandler.getActiveDomainType() != this.domainType) {
            this.stop();
            return;
        }
        Entity boss = mc.level.getEntity(bossEntityId);
        if (boss == null || !boss.isAlive()) {
            this.stop();
        }
    }
}
