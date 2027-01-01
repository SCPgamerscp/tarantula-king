package com.seiji.tarantulaking.core.registry;

import com.seiji.tarantulaking.TarantulaKingMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, TarantulaKingMod.MOD_ID);

    public static final RegistryObject<SoundEvent> POISON_SPIDER_GOD_BGM =
            registerSound("music.poison_spider_god_bgm");
    public static final RegistryObject<SoundEvent> POISON_SPIDER_GOD_ROAR =
            registerSound("entity.poison_spider_god.roar");
    public static final RegistryObject<SoundEvent> POISON_SPIDER_GOD_SLASH =
            registerSound("entity.poison_spider_god.slash");

    public static final RegistryObject<SoundEvent> UNDERWORLD_EARWIG_BGM =
            registerSound("music.underworld_earwig_bgm");
    public static final RegistryObject<SoundEvent> UNDERWORLD_EARWIG_ROAR =
            registerSound("entity.underworld_earwig.roar");
    public static final RegistryObject<SoundEvent> UNDERWORLD_EARWIG_SNAP =
            registerSound("entity.underworld_earwig.snap");

    private static RegistryObject<SoundEvent> registerSound(String name) {
        return SOUND_EVENTS.register(name, () ->
                SoundEvent.createVariableRangeEvent(new ResourceLocation(TarantulaKingMod.MOD_ID, name)));
    }
}
