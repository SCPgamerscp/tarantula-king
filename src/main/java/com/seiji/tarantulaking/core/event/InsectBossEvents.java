package com.seiji.tarantulaking.core.event;

import com.seiji.tarantulaking.TarantulaKingMod;
import com.seiji.tarantulaking.core.boss.AbstractInsectBoss;
import com.seiji.tarantulaking.core.boss.InsectMinion;
import com.seiji.tarantulaking.core.registry.ModEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

@Mod.EventBusSubscriber(modid = TarantulaKingMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class InsectBossEvents {

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();

        // 1. Prevent friendly fire between InsectBoss and its minions (Mob Battle compatible)
        if (attacker instanceof InsectMinion attackerMinion) {
            UUID owner = attackerMinion.getOwnerBossUUID();
            if (owner != null) {
                if (victim.getUUID().equals(owner)) {
                    event.setCanceled(true);
                    return;
                }
                if (victim instanceof InsectMinion victimMinion && owner.equals(victimMinion.getOwnerBossUUID())) {
                    event.setCanceled(true);
                    return;
                }
            }
        }
        if (attacker instanceof AbstractInsectBoss boss && victim instanceof InsectMinion victimMinion) {
            if (boss.getUUID().equals(victimMinion.getOwnerBossUUID())) {
                event.setCanceled(true);
                return;
            }
        }

        // 2. Spider Leg Buff: 3x outgoing attack damage
        if (attacker instanceof LivingEntity livingAttacker
                && livingAttacker.hasEffect(ModEffects.SPIDER_LEG_BLESSING.get())) {
            event.setAmount(event.getAmount() * 3.0F);
        }

        // 3. Spider Leg Buff: 95% incoming damage reduction
        if (victim.hasEffect(ModEffects.SPIDER_LEG_BLESSING.get())) {
            event.setAmount(event.getAmount() * 0.05F);
        }
    }

    /**
     * Vanilla Honey Bottle only removes MobEffects.POISON.
     * Ensure drinking a Honey Bottle also cures Lethal Poisoning (致死毒化).
     */
    @SubscribeEvent
    public static void onUseItemFinish(LivingEntityUseItemEvent.Finish event) {
        if (!event.getEntity().level().isClientSide && event.getItem().is(Items.HONEY_BOTTLE)) {
            if (event.getEntity().hasEffect(ModEffects.LETHAL_POISONING.get())) {
                event.getEntity().removeEffect(ModEffects.LETHAL_POISONING.get());
            }
        }
    }
}
