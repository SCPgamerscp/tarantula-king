package com.seiji.tarantulaking.boss.tarantula;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class PoisonSpiderGodRenderer extends GeoEntityRenderer<PoisonSpiderGodEntity> {
    public PoisonSpiderGodRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new PoisonSpiderGodModel());
        this.shadowRadius = 4.0F;
        // Automatically renders goliath_tarantula_glowmask.png for glowing red eyes in the dark
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }
}
