package com.seiji.tarantulaking.core.registry;

import com.seiji.tarantulaking.TarantulaKingMod;
import com.seiji.tarantulaking.core.effect.LethalPoisoningEffect;
import com.seiji.tarantulaking.core.effect.SpiderLegBuffEffect;
import com.seiji.tarantulaking.core.effect.UnderworldRegenEffect;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEffects {
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, TarantulaKingMod.MOD_ID);

    public static final RegistryObject<MobEffect> LETHAL_POISONING = MOB_EFFECTS.register(
            "lethal_poisoning", LethalPoisoningEffect::new);

    public static final RegistryObject<MobEffect> SPIDER_LEG_BLESSING = MOB_EFFECTS.register(
            "spider_leg_blessing", SpiderLegBuffEffect::new);

    public static final RegistryObject<MobEffect> UNDERWORLD_REGEN = MOB_EFFECTS.register(
            "underworld_regen", UnderworldRegenEffect::new);
}
