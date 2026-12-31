package com.seiji.tarantulaking.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.seiji.tarantulaking.TarantulaKingMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

/**
 * Handles Phase 2 Poison Moon visuals (toxic moon overlay + toxic night fog) and Boss BGM playback.
 */
@Mod.EventBusSubscriber(modid = TarantulaKingMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class PoisonMoonClientHandler {
    private static final ResourceLocation MOON_TEXTURE =
            new ResourceLocation("minecraft", "textures/environment/moon_phases.png");

    private static boolean poisonMoonActive = false;
    private static int activeBossId = -1;
    private static BossBgmSoundInstance currentBgm = null;

    public static boolean isPoisonMoonActive() {
        return poisonMoonActive;
    }

    public static void updateState(boolean active, int bossId) {
        poisonMoonActive = active;
        activeBossId = active ? bossId : -1;

        Minecraft mc = Minecraft.getInstance();
        if (active) {
            if (currentBgm == null || currentBgm.isStopped()) {
                currentBgm = new BossBgmSoundInstance(bossId);
                mc.getSoundManager().play(currentBgm);
            }
        } else if (currentBgm != null) {
            mc.getSoundManager().stop(currentBgm);
            currentBgm = null;
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !poisonMoonActive) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            updateState(false, -1);
            return;
        }
        Entity boss = mc.level.getEntity(activeBossId);
        if (boss == null || !boss.isAlive()) {
            updateState(false, -1);
        }
    }

    @SubscribeEvent
    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        if (!poisonMoonActive) {
            return;
        }
        // Deep toxic purple-green night atmosphere
        event.setRed(0.14F);
        event.setGreen(0.28F);
        event.setBlue(0.18F);
    }

    @SubscribeEvent
    public static void onRenderSky(RenderLevelStageEvent event) {
        if (!poisonMoonActive || event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        // Render an enlarged glowing toxic-green/purple Poison Moon in the night sky
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(mc.level.getTimeOfDay(event.getPartialTick()) * 360.0F));

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, MOON_TEXTURE);

        Matrix4f matrix = poseStack.last().pose();
        float size = 34.0F;
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();
        buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        // Toxic neon green-purple tint (RGBA)
        int r = 110, g = 255, b = 95, a = 245;
        buffer.vertex(matrix, -size, -100.0F, size).uv(0.0F, 0.5F).color(r, g, b, a).endVertex();
        buffer.vertex(matrix, size, -100.0F, size).uv(0.25F, 0.5F).color(r, g, b, a).endVertex();
        buffer.vertex(matrix, size, -100.0F, -size).uv(0.25F, 0.0F).color(r, g, b, a).endVertex();
        buffer.vertex(matrix, -size, -100.0F, -size).uv(0.0F, 0.0F).color(r, g, b, a).endVertex();
        Tesselator.getInstance().end();

        RenderSystem.disableBlend();
        poseStack.popPose();
    }
}
