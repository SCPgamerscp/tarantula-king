package com.seiji.tarantulaking.core.registry;

import com.seiji.tarantulaking.TarantulaKingMod;
import com.seiji.tarantulaking.boss.earwig.GroundPincerEntity;
import com.seiji.tarantulaking.boss.earwig.SmallEarwigEntity;
import com.seiji.tarantulaking.boss.earwig.UnderworldEarwigEntity;
import com.seiji.tarantulaking.boss.tarantula.PoisonSpiderGodEntity;
import com.seiji.tarantulaking.boss.tarantula.VenomMinionCaveSpiderEntity;
import com.seiji.tarantulaking.boss.tarantula.VenomMinionSpiderEntity;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, TarantulaKingMod.MOD_ID);

    // Boss #1: Poison Spider God
    public static final RegistryObject<EntityType<PoisonSpiderGodEntity>> POISON_SPIDER_GOD =
            ENTITY_TYPES.register("poison_spider_god",
                    () -> EntityType.Builder.of(PoisonSpiderGodEntity::new, MobCategory.MONSTER)
                            .sized(6.0F, 3.5F)
                            .fireImmune()
                            .clientTrackingRange(128)
                            .build(new ResourceLocation(TarantulaKingMod.MOD_ID, "poison_spider_god").toString()));

    public static final RegistryObject<EntityType<VenomMinionSpiderEntity>> VENOM_MINION_SPIDER =
            ENTITY_TYPES.register("venom_minion_spider",
                    () -> EntityType.Builder.of(VenomMinionSpiderEntity::new, MobCategory.MONSTER)
                            .sized(1.4F, 0.9F)
                            .clientTrackingRange(64)
                            .build(new ResourceLocation(TarantulaKingMod.MOD_ID, "venom_minion_spider").toString()));

    public static final RegistryObject<EntityType<VenomMinionCaveSpiderEntity>> VENOM_MINION_CAVE_SPIDER =
            ENTITY_TYPES.register("venom_minion_cave_spider",
                    () -> EntityType.Builder.of(VenomMinionCaveSpiderEntity::new, MobCategory.MONSTER)
                            .sized(0.7F, 0.5F)
                            .clientTrackingRange(64)
                            .build(new ResourceLocation(TarantulaKingMod.MOD_ID, "venom_minion_cave_spider").toString()));

    // Boss #2: Underworld Earwig (冥界ハサミムシ) - ~10-block single stable hitbox
    public static final RegistryObject<EntityType<UnderworldEarwigEntity>> UNDERWORLD_EARWIG =
            ENTITY_TYPES.register("underworld_earwig",
                    () -> EntityType.Builder.of(UnderworldEarwigEntity::new, MobCategory.MONSTER)
                            .sized(5.6F, 2.8F)
                            .fireImmune()
                            .clientTrackingRange(128)
                            .build(new ResourceLocation(TarantulaKingMod.MOD_ID, "underworld_earwig").toString()));

    // Boss #2 Minion: Small Earwig (小さなハサミムシ) - scaled ~0.22x
    public static final RegistryObject<EntityType<SmallEarwigEntity>> SMALL_EARWIG =
            ENTITY_TYPES.register("small_earwig",
                    () -> EntityType.Builder.of(SmallEarwigEntity::new, MobCategory.MONSTER)
                            .sized(1.3F, 0.85F)
                            .clientTrackingRange(64)
                            .build(new ResourceLocation(TarantulaKingMod.MOD_ID, "small_earwig").toString()));

    // Dedicated GeckoLib ground-emerging pincer restraint entity (ハサミムシの尻尾 weapon effect)
    public static final RegistryObject<EntityType<GroundPincerEntity>> GROUND_PINCER =
            ENTITY_TYPES.register("ground_pincer",
                    () -> EntityType.Builder.of(GroundPincerEntity::new, MobCategory.MISC)
                            .sized(1.8F, 2.2F)
                            .fireImmune()
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build(new ResourceLocation(TarantulaKingMod.MOD_ID, "ground_pincer").toString()));
}
