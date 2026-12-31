package com.seiji.tarantulaking.boss.tarantula;

import com.seiji.tarantulaking.TarantulaKingMod;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

public class PoisonSpiderGodModel extends GeoModel<PoisonSpiderGodEntity> {
    private static final ResourceLocation MODEL =
            new ResourceLocation(TarantulaKingMod.MOD_ID, "geo/goliath_tarantula.geo.json");
    private static final ResourceLocation TEXTURE =
            new ResourceLocation(TarantulaKingMod.MOD_ID, "textures/entity/goliath_tarantula.png");
    private static final ResourceLocation ANIMATION =
            new ResourceLocation(TarantulaKingMod.MOD_ID, "animations/goliath_tarantula.animation.json");

    @Override
    public ResourceLocation getModelResource(PoisonSpiderGodEntity animatable) {
        return MODEL;
    }

    @Override
    public ResourceLocation getTextureResource(PoisonSpiderGodEntity animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(PoisonSpiderGodEntity animatable) {
        return ANIMATION;
    }
}
