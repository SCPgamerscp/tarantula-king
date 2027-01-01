package com.seiji.tarantulaking.client;

import com.seiji.tarantulaking.TarantulaKingMod;
import com.seiji.tarantulaking.boss.earwig.GroundPincerRenderer;
import com.seiji.tarantulaking.boss.earwig.SmallEarwigRenderer;
import com.seiji.tarantulaking.boss.earwig.UnderworldEarwigRenderer;
import com.seiji.tarantulaking.boss.tarantula.PoisonSpiderGodRenderer;
import com.seiji.tarantulaking.core.registry.ModEntities;
import net.minecraft.client.renderer.entity.CaveSpiderRenderer;
import net.minecraft.client.renderer.entity.SpiderRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TarantulaKingMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientModEvents {
    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.POISON_SPIDER_GOD.get(), PoisonSpiderGodRenderer::new);
        event.registerEntityRenderer(ModEntities.VENOM_MINION_SPIDER.get(), SpiderRenderer::new);
        event.registerEntityRenderer(ModEntities.VENOM_MINION_CAVE_SPIDER.get(), CaveSpiderRenderer::new);

        event.registerEntityRenderer(ModEntities.UNDERWORLD_EARWIG.get(), UnderworldEarwigRenderer::new);
        event.registerEntityRenderer(ModEntities.SMALL_EARWIG.get(), SmallEarwigRenderer::new);
        event.registerEntityRenderer(ModEntities.GROUND_PINCER.get(), GroundPincerRenderer::new);
    }
}
