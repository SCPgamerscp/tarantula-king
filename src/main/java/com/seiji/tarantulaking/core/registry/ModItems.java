package com.seiji.tarantulaking.core.registry;

import com.seiji.tarantulaking.TarantulaKingMod;
import com.seiji.tarantulaking.item.SpiderLegFoodItem;
import com.seiji.tarantulaking.item.TarantulaSummonItem;
import com.seiji.tarantulaking.item.VenomGodSwordItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, TarantulaKingMod.MOD_ID);

    public static final RegistryObject<Item> TARANTULA_SUMMON_IDOL = ITEMS.register(
            "tarantula_summon_idol",
            () -> new TarantulaSummonItem(new Item.Properties().stacksTo(16).rarity(Rarity.EPIC)));

    public static final RegistryObject<Item> VENOM_GOD_SWORD = ITEMS.register(
            "venom_god_sword",
            VenomGodSwordItem::new);

    public static final RegistryObject<Item> SPIDER_LEG = ITEMS.register(
            "spider_leg",
            SpiderLegFoodItem::new);

    public static final RegistryObject<Item> POISON_SPIDER_GOD_SPAWN_EGG = ITEMS.register(
            "poison_spider_god_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.POISON_SPIDER_GOD, 0x3B2314, 0x39FF14,
                    new Item.Properties()));
}
