package com.adastra.dyson.registry;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.entity.PayloadModuleEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Entity types: physical payload modules travelling on the heavy-load track. */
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

    private ModEntities() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITIES.register(modEventBus);
    }
}
