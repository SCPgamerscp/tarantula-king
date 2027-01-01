package com.seiji.tarantulaking;

import com.mojang.logging.LogUtils;
import com.seiji.tarantulaking.boss.earwig.SmallEarwigEntity;
import com.seiji.tarantulaking.boss.earwig.UnderworldEarwigEntity;
import com.seiji.tarantulaking.boss.tarantula.PoisonSpiderGodEntity;
import com.seiji.tarantulaking.boss.tarantula.VenomMinionCaveSpiderEntity;
import com.seiji.tarantulaking.boss.tarantula.VenomMinionSpiderEntity;
import com.seiji.tarantulaking.core.network.ModNetwork;
import com.seiji.tarantulaking.core.registry.ModCreativeTabs;
import com.seiji.tarantulaking.core.registry.ModEffects;
import com.seiji.tarantulaking.core.registry.ModEntities;
import com.seiji.tarantulaking.core.registry.ModItems;
import com.seiji.tarantulaking.core.registry.ModSounds;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import software.bernie.geckolib.GeckoLib;

@Mod(TarantulaKingMod.MOD_ID)
public class TarantulaKingMod {
    public static final String MOD_ID = "tarantulaking";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TarantulaKingMod() {
        IEventBus modEventBus = FMLJavaModLoadingContext.get().getModEventBus();

        GeckoLib.initialize();

        ModEffects.MOB_EFFECTS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerAttributes);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        event.enqueueWork(ModNetwork::register);
    }

    private void registerAttributes(final EntityAttributeCreationEvent event) {
        event.put(ModEntities.POISON_SPIDER_GOD.get(), PoisonSpiderGodEntity.createAttributes().build());
        event.put(ModEntities.VENOM_MINION_SPIDER.get(), VenomMinionSpiderEntity.createAttributes().build());
        event.put(ModEntities.VENOM_MINION_CAVE_SPIDER.get(), VenomMinionCaveSpiderEntity.createAttributes().build());
        event.put(ModEntities.UNDERWORLD_EARWIG.get(), UnderworldEarwigEntity.createAttributes().build());
        event.put(ModEntities.SMALL_EARWIG.get(), SmallEarwigEntity.createAttributes().build());
    }
}
