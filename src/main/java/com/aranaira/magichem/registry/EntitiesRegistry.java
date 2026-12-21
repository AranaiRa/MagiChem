package com.aranaira.magichem.registry;

import com.aranaira.magichem.MagiChemMod;
import com.aranaira.magichem.entities.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(
    modid = MagiChemMod.MODID,
    bus = Mod.EventBusSubscriber.Bus.MOD
)
public class EntitiesRegistry {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES;
    public static final RegistryObject<EntityType<ShlorpEntity>> SHLORP_ENTITY;
    public static final RegistryObject<EntityType<ItemShlorpEntity>> ITEM_SHLORP_ENTITY;
    public static final RegistryObject<EntityType<SublimationRitualVFXEntity>> SUBLIMATION_RITUAL_VFX_ENTITY;
    public static final RegistryObject<EntityType<ThrownThunderstoneEntity>> THROWN_THUNDERSTONE_ENTITY;
    public static final RegistryObject<EntityType<ThrownSonicBombEntity>> THROWN_SONIC_BOMB_ENTITY;
    public static final RegistryObject<EntityType<DestructiveHarmonicsEntity>> DESTRUCTIVE_HARMONICS_ENTITY;
    public static final RegistryObject<EntityType<ThrownTreasureBombEntity>> THROWN_TREASURE_BOMB_ENTITY;
    public static final RegistryObject<EntityType<TreasureBombExplosionEntity>> TREASURE_BOMB_EXPLOSION_ENTITY;
    public static final RegistryObject<EntityType<ThrownAcidFlaskEntity>> THROWN_ACID_FLASK_ENTITY;
    public static final RegistryObject<EntityType<GnosticOrbExecutorEntity>> GNOSTIC_ORB_EXECUTOR_ENTITY;

    public static void register(IEventBus eventBus) {
        ENTITY_TYPES.register(eventBus);
    }

    static {
        ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MagiChemMod.MODID);

        SHLORP_ENTITY = ENTITY_TYPES.register("shlorp", () ->
                Builder.of(ShlorpEntity::new, MobCategory.MISC)
                .sized(0.2f, 0.2f)
                .build(MagiChemMod.MODID+":shlorp")
        );

        ITEM_SHLORP_ENTITY = ENTITY_TYPES.register("item_shlorp", () ->
                Builder.of(ItemShlorpEntity::new, MobCategory.MISC)
                .sized(0.2f, 0.2f)
                .build(MagiChemMod.MODID+":item_shlorp")
        );

        SUBLIMATION_RITUAL_VFX_ENTITY = ENTITY_TYPES.register("infusion_ritual_vfx", () ->
                Builder.of(SublimationRitualVFXEntity::new, MobCategory.MISC)
                .sized(0.1f, 0.8f)
                .build(MagiChemMod.MODID+":infusion_ritual_vfx")
        );

        THROWN_THUNDERSTONE_ENTITY = ENTITY_TYPES.register("thrown_thunderstone", () ->
                Builder.of(ThrownThunderstoneEntity::new, MobCategory.MISC)
                .sized(0.1f, 0.8f)
                .build(MagiChemMod.MODID+":thrown_thunderstone")
        );

        THROWN_SONIC_BOMB_ENTITY = ENTITY_TYPES.register("thrown_sonic_bomb", () ->
                Builder.of(ThrownSonicBombEntity::new, MobCategory.MISC)
                .sized(0.1f, 0.8f)
                .build(MagiChemMod.MODID+":thrown_sonic_bomb")
        );

        DESTRUCTIVE_HARMONICS_ENTITY = ENTITY_TYPES.register("destructive_harmonics", () ->
                Builder.of(DestructiveHarmonicsEntity::new, MobCategory.MISC)
                .sized(0.2f, 0.2f)
                .build(MagiChemMod.MODID+":destructive_harmonics")
        );

        THROWN_TREASURE_BOMB_ENTITY = ENTITY_TYPES.register("thrown_treasure_bomb", () ->
                Builder.of(ThrownTreasureBombEntity::new, MobCategory.MISC)
                .sized(0.1f, 0.8f)
                .build(MagiChemMod.MODID+":thrown_treasure_bomb")
        );

        TREASURE_BOMB_EXPLOSION_ENTITY = ENTITY_TYPES.register("treasure_bomb_explosion", () ->
                Builder.of(TreasureBombExplosionEntity::new, MobCategory.MISC)
                .sized(0.2f, 0.2f)
                .build(MagiChemMod.MODID+":treasure_bomb_explosion")
        );

        THROWN_ACID_FLASK_ENTITY = ENTITY_TYPES.register("thrown_acid_flask", () ->
                Builder.of(ThrownAcidFlaskEntity::new, MobCategory.MISC)
                        .sized(0.1f, 0.8f)
                        .build(MagiChemMod.MODID+":thrown_acid_flask")
        );

        GNOSTIC_ORB_EXECUTOR_ENTITY = ENTITY_TYPES.register("gnostic_orb_executor", () ->
                Builder.of(GnosticOrbExecutorEntity::new, MobCategory.MISC)
                .sized(0.2f, 0.2f)
                .build(MagiChemMod.MODID+":gnostic_orb_executor")
        );
    }
}
