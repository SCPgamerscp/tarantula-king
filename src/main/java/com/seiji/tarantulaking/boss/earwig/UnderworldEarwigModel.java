package com.seiji.tarantulaking.boss.earwig;

import com.seiji.tarantulaking.TarantulaKingMod;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class UnderworldEarwigModel extends GeoModel<UnderworldEarwigEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(TarantulaKingMod.MOD_ID, "geo/earwig.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(TarantulaKingMod.MOD_ID, "textures/entity/earwig.png");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation(TarantulaKingMod.MOD_ID, "animations/earwig.animation.json");

    @Override
    public ResourceLocation getModelResource(UnderworldEarwigEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(UnderworldEarwigEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(UnderworldEarwigEntity animatable) {
        return ANIMATION;
    }
}
