package com.seiji.tarantulaking.boss.earwig;

import com.seiji.tarantulaking.TarantulaKingMod;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class GroundPincerModel extends GeoModel<GroundPincerEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(TarantulaKingMod.MOD_ID, "geo/ground_pincer.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(TarantulaKingMod.MOD_ID, "textures/entity/ground_pincer.png");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation(TarantulaKingMod.MOD_ID, "animations/ground_pincer.animation.json");

    @Override
    public ResourceLocation getModelResource(GroundPincerEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(GroundPincerEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(GroundPincerEntity animatable) {
        return ANIMATION;
    }
}
