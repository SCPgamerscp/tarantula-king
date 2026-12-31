package com.seiji.tarantulaking.item;

import com.seiji.tarantulaking.boss.tarantula.PoisonSpiderGodEntity;
import com.seiji.tarantulaking.core.registry.ModEntities;
import com.seiji.tarantulaking.core.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

public class TarantulaSummonItem extends Item {
    public TarantulaSummonItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockPos spawnPos = context.getClickedPos().relative(context.getClickedFace());
        ServerLevel serverLevel = (ServerLevel) level;

        PoisonSpiderGodEntity boss = ModEntities.POISON_SPIDER_GOD.get().create(serverLevel);
        if (boss != null) {
            boss.moveTo(spawnPos.getX() + 0.5D, spawnPos.getY(), spawnPos.getZ() + 0.5D,
                    context.getPlayer() != null ? context.getPlayer().getYRot() + 180.0F : 0.0F, 0.0F);
            serverLevel.addFreshEntity(boss);
            serverLevel.playSound(null, spawnPos, ModSounds.POISON_SPIDER_GOD_ROAR.get(), SoundSource.HOSTILE, 3.0F, 0.85F);
            serverLevel.sendParticles(ParticleTypes.ENTITY_EFFECT,
                    spawnPos.getX() + 0.5D, spawnPos.getY() + 1.5D, spawnPos.getZ() + 0.5D,
                    60, 2.5D, 1.5D, 2.5D, 0.15D);

            if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tarantulaking.tarantula_summon_idol").withStyle(ChatFormatting.DARK_PURPLE));
    }
}
