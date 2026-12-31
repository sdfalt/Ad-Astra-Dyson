package com.adastra.dyson.registry;

import com.adastra.dyson.AdAstraDyson;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModComponents {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, AdAstraDyson.MOD_ID);

    /** Remaining advanced rocket fuel (mB) inside a launch vehicle item. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ROCKET_FUEL =
            COMPONENTS.register("rocket_fuel", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    /**
     * Cargo loaded into a launch vehicle: 0 = empty, 1 = one orbital frame module, -N = N solar
     * sail modules (1..6). A launch carries either one frame or up to six sails, never both.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> ROCKET_CARGO =
            COMPONENTS.register("rocket_cargo", () -> DataComponentType.<Integer>builder()
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT)
                    .build());

    private ModComponents() {
    }

    public static void register(IEventBus modEventBus) {
        COMPONENTS.register(modEventBus);
    }
}
