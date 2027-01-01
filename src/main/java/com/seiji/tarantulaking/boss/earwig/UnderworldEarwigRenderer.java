package com.seiji.tarantulaking.boss.earwig;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class UnderworldEarwigRenderer extends GeoEntityRenderer<UnderworldEarwigEntity> {
    public UnderworldEarwigRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new UnderworldEarwigModel());
        this.shadowRadius = 3.5F;
        // Automatically renders earwig_glowmask.png for glowing eyes & carapace accents
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    protected float getDeathMaxRotation(UnderworldEarwigEntity entity) {
        // Play custom animation.earwig.death roll-onto-back without vanilla sideways flip
        return 0.0F;
    }
}
