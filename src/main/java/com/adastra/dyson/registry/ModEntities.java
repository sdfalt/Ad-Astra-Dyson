package com.adastra.dyson.registry;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.entity.PayloadModuleEntity;
import com.adastra.dyson.entity.RocketCollisionEntity;
import com.adastra.dyson.entity.TurntableCollisionEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Entity types: physical payload modules travelling on the heavy-load track and the invisible collision entities of the parked launch vehicle and the turntable disc. */
public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, AdAstraDyson.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<PayloadModuleEntity>> PAYLOAD_MODULE =
            ENTITIES.register("payload_module", () -> EntityType.Builder
                    .of(PayloadModuleEntity::new, MobCategory.MISC)
                    .sized(6.0F, 3.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build(AdAstraDyson.MOD_ID + ":payload_module"));

    /** Invisible collision box of the launch vehicle parked on a launch pad. */
    public static final DeferredHolder<EntityType<?>, EntityType<RocketCollisionEntity>> ROCKET_COLLISION =
            ENTITIES.register("rocket_collision", () -> EntityType.Builder
                    .<RocketCollisionEntity>of(RocketCollisionEntity::new, MobCategory.MISC)
                    .sized((float) (RocketCollisionEntity.HALF_WIDTH * 2.0), (float) RocketCollisionEntity.HEIGHT)
                    .clientTrackingRange(10)
                    .updateInterval(20)
                    .build(AdAstraDyson.MOD_ID + ":rocket_collision"));

    /** Invisible collision slab of the 7x7 maglev turntable disc. */
    public static final DeferredHolder<EntityType<?>, EntityType<TurntableCollisionEntity>> TURNTABLE_COLLISION =
            ENTITIES.register("turntable_collision", () -> EntityType.Builder
                    .<TurntableCollisionEntity>of(TurntableCollisionEntity::new, MobCategory.MISC)
                    .sized((float) (TurntableCollisionEntity.HALF * 2.0), (float) TurntableCollisionEntity.THICKNESS)
                    .clientTrackingRange(10)
                    .updateInterval(20)
                    .build(AdAstraDyson.MOD_ID + ":turntable_collision"));

    private ModEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
    }
}
