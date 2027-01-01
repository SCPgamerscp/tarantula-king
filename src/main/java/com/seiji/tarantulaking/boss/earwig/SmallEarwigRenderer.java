package com.seiji.tarantulaking.boss.earwig;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

public class SmallEarwigRenderer extends GeoEntityRenderer<SmallEarwigEntity> {
    private static final float MINION_SCALE = 0.22F;

    public SmallEarwigRenderer(EntityRendererProvider.Context renderManager) {
        super(renderManager, new SmallEarwigModel());
        this.shadowRadius = 0.7F;
        this.addRenderLayer(new AutoGlowingGeoLayer<>(this));
    }

    @Override
    public void render(SmallEarwigEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        poseStack.scale(MINION_SCALE, MINION_SCALE, MINION_SCALE);
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
        poseStack.popPose();
    }

    @Override
    protected float getDeathMaxRotation(SmallEarwigEntity entity) {
        return 0.0F;
    }
}
