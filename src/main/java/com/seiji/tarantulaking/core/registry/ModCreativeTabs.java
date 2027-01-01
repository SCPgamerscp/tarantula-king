package com.seiji.tarantulaking.core.registry;

import com.seiji.tarantulaking.TarantulaKingMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TarantulaKingMod.MOD_ID);

    public static final RegistryObject<CreativeModeTab> INSECT_BOSS_TAB = CREATIVE_MODE_TABS.register(
            "insect_boss_tab",
            () -> CreativeModeTab.builder()
                    .icon(() -> new ItemStack(ModItems.TARANTULA_SUMMON_IDOL.get()))
                    .title(Component.translatable("creativetab.tarantulaking.insect_boss_tab"))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.TARANTULA_SUMMON_IDOL.get());
                        output.accept(ModItems.VENOM_GOD_SWORD.get());
                        output.accept(ModItems.SPIDER_LEG.get());
                        output.accept(ModItems.POISON_SPIDER_GOD_SPAWN_EGG.get());

                        output.accept(ModItems.EARWIG_SUMMON_IDOL.get());
                        output.accept(ModItems.EARWIG_TAIL_WEAPON.get());
                        output.accept(ModItems.EARWIG_MEAT.get());
                        output.accept(ModItems.UNDERWORLD_EARWIG_SPAWN_EGG.get());
                    })
                    .build());
}
