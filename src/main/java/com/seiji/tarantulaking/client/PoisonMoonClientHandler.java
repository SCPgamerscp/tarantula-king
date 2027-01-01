package com.seiji.tarantulaking.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.seiji.tarantulaking.TarantulaKingMod;
import com.seiji.tarantulaking.core.network.BossDomainType;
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

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Handles Phase 2 Boss Domain visuals (sky, fog, moon overlay) and Boss BGM playback.
 * When multiple Phase 2 bosses are active simultaneously (e.g. Mob Battles),
 * prioritizes the boss closest to the player.
 */
@Mod.EventBusSubscriber(modid = TarantulaKingMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public class PoisonMoonClientHandler {
    private static final ResourceLocation MOON_TEXTURE =
            new ResourceLocation("minecraft", "textures/environment/moon_phases.png");

    private static final Map<Integer, BossDomainType> ACTIVE_DOMAINS = new HashMap<>();
    private static BossDomainType activeDomainType = BossDomainType.NONE;
    private static int activeBossId = -1;
    private static BossBgmSoundInstance currentBgm = null;

    public static boolean isPoisonMoonActive() {
        return activeDomainType != BossDomainType.NONE;
    }

    public static BossDomainType getActiveDomainType() {
        return activeDomainType;
    }

    public static void updateState(boolean active, int bossId, BossDomainType domainType) {
        if (active && domainType != BossDomainType.NONE) {
            ACTIVE_DOMAINS.put(bossId, domainType);
        } else {
            ACTIVE_DOMAINS.remove(bossId);
        }
        recomputeNearestDomain();
    }

    private static void recomputeNearestDomain() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            ACTIVE_DOMAINS.clear();
            setEffectiveDomain(BossDomainType.NONE, -1);
            return;
        }

        int nearestBossId = -1;
        BossDomainType nearestType = BossDomainType.NONE;
        double nearestDistSq = Double.MAX_VALUE;

        Iterator<Map.Entry<Integer, BossDomainType>> it = ACTIVE_DOMAINS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, BossDomainType> entry = it.next();
            Entity boss = mc.level.getEntity(entry.getKey());
            if (boss == null || !boss.isAlive()) {
                it.remove();
                continue;
            }
            double distSq = mc.player.distanceToSqr(boss);
            if (distSq < nearestDistSq) {
                nearestDistSq = distSq;
                nearestBossId = entry.getKey();
                nearestType = entry.getValue();
            }
        }

        setEffectiveDomain(nearestType, nearestBossId);
    }

    private static void setEffectiveDomain(BossDomainType newType, int newBossId) {
        activeDomainType = newType;
        activeBossId = newBossId;

        Minecraft mc = Minecraft.getInstance();
        if (newType == BossDomainType.NONE) {
            if (currentBgm != null) {
                mc.getSoundManager().stop(currentBgm);
                currentBgm = null;
            }
            return;
        }

        if (currentBgm == null || currentBgm.isStopped() || currentBgm.getDomainType() != newType) {
            if (currentBgm != null) {
                mc.getSoundManager().stop(currentBgm);
            }
            currentBgm = new BossBgmSoundInstance(newBossId, newType);
            mc.getSoundManager().play(currentBgm);
        }
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (ACTIVE_DOMAINS.isEmpty() && activeDomainType == BossDomainType.NONE) {
            return;
        }
        recomputeNearestDomain();
    }

    @SubscribeEvent
    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        if (activeDomainType == BossDomainType.POISON_MOON) {
            // Deep toxic purple-green night atmosphere
            event.setRed(0.14F);
            event.setGreen(0.28F);
            event.setBlue(0.18F);
        } else if (activeDomainType == BossDomainType.UNDERWORLD_MOON) {
            // Dark violet & pale soul-blue underworld mist
            event.setRed(0.11F);
            event.setGreen(0.08F);
            event.setBlue(0.22F);
        }
    }

    @SubscribeEvent
    public static void onRenderSky(RenderLevelStageEvent event) {
        if (activeDomainType == BossDomainType.NONE || event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.XP.rotationDegrees(mc.level.getTimeOfDay(event.getPartialTick()) * 360.0F));

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, MOON_TEXTURE);

        Matrix4f matrix = poseStack.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().getBuilder();

        if (activeDomainType == BossDomainType.POISON_MOON) {
            float size = 34.0F;
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int r = 110, g = 255, b = 95, a = 245;
            buffer.vertex(matrix, -size, -100.0F, size).uv(0.0F, 0.5F).color(r, g, b, a).endVertex();
            buffer.vertex(matrix, size, -100.0F, size).uv(0.25F, 0.5F).color(r, g, b, a).endVertex();
            buffer.vertex(matrix, size, -100.0F, -size).uv(0.25F, 0.0F).color(r, g, b, a).endVertex();
            buffer.vertex(matrix, -size, -100.0F, -size).uv(0.0F, 0.0F).color(r, g, b, a).endVertex();
            Tesselator.getInstance().end();
        } else if (activeDomainType == BossDomainType.UNDERWORLD_MOON) {
            // Outer violet-soul halo
            float haloSize = 44.0F;
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int hr = 135, hg = 85, hb = 245, ha = 120;
            buffer.vertex(matrix, -haloSize, -100.5F, haloSize).uv(0.0F, 0.5F).color(hr, hg, hb, ha).endVertex();
            buffer.vertex(matrix, haloSize, -100.5F, haloSize).uv(0.25F, 0.5F).color(hr, hg, hb, ha).endVertex();
            buffer.vertex(matrix, haloSize, -100.5F, -haloSize).uv(0.25F, 0.0F).color(hr, hg, hb, ha).endVertex();
            buffer.vertex(matrix, -haloSize, -100.5F, -haloSize).uv(0.0F, 0.0F).color(hr, hg, hb, ha).endVertex();
            Tesselator.getInstance().end();

            // Inner glowing soul-blue moon
            float size = 34.0F;
            buffer.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            int r = 115, g = 225, b = 255, a = 245;
            buffer.vertex(matrix, -size, -100.0F, size).uv(0.0F, 0.5F).color(r, g, b, a).endVertex();
            buffer.vertex(matrix, size, -100.0F, size).uv(0.25F, 0.5F).color(r, g, b, a).endVertex();
            buffer.vertex(matrix, size, -100.0F, -size).uv(0.25F, 0.0F).color(r, g, b, a).endVertex();
            buffer.vertex(matrix, -size, -100.0F, -size).uv(0.0F, 0.0F).color(r, g, b, a).endVertex();
            Tesselator.getInstance().end();
        }

        RenderSystem.disableBlend();
        poseStack.popPose();
    }
}
