package com.seiji.tarantulaking.client;

import com.seiji.tarantulaking.core.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

public class BossBgmSoundInstance extends AbstractTickableSoundInstance {
    private final int bossEntityId;

    public BossBgmSoundInstance(int bossEntityId) {
        super(ModSounds.POISON_SPIDER_GOD_BGM.get(), SoundSource.MUSIC, SoundInstance.createUnseededRandom());
        this.bossEntityId = bossEntityId;
        this.looping = true;
        this.delay = 0;
        this.volume = 0.85F;
        this.relative = true;
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !PoisonMoonClientHandler.isPoisonMoonActive()) {
            this.stop();
            return;
        }
        Entity boss = mc.level.getEntity(bossEntityId);
        if (boss == null || !boss.isAlive()) {
            this.stop();
        }
    }
}
