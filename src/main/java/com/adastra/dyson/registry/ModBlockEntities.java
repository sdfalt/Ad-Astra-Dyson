package com.adastra.dyson.registry;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.blockentity.EnergyPipeBlockEntity;
import com.adastra.dyson.blockentity.HatchBlockEntity;
import com.adastra.dyson.blockentity.HeavyRailBlockEntity;
import com.adastra.dyson.blockentity.MachineBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, AdAstraDyson.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MachineBlockEntity>> MACHINE =
            BLOCK_ENTITIES.register("machine", () -> BlockEntityType.Builder.of(MachineBlockEntity::new,
                    ModRegistry.FRAME_CUTTING_MACHINE.get(),
                    ModRegistry.LAVA_FURNACE.get(),
                    ModRegistry.FLUID_TRANSPOSER.get(),
                    ModRegistry.ELECTROLYZER.get(),
                    ModRegistry.CRUSHER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnergyPipeBlockEntity>> ENERGY_PIPE =
            BLOCK_ENTITIES.register("energy_pipe", () -> BlockEntityType.Builder.of(EnergyPipeBlockEntity::new,
                    ModRegistry.REDSTONE_ENERGY_PIPE.get(),
                    ModRegistry.RESONANCE_ENERGY_PIPE.get(),
                    ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ControllerBlockEntity>> CONTROLLER =
            BLOCK_ENTITIES.register("controller", () -> BlockEntityType.Builder.of(ControllerBlockEntity::new,
                    ModRegistry.ORBITAL_FRAME_ASSEMBLER_CONTROLLER.get(),
                    ModRegistry.SOLAR_SAIL_ASSEMBLER_CONTROLLER.get(),
                    ModRegistry.ORBITAL_FUEL_SYNTHESIS_TOWER_CONTROLLER.get(),
                    ModRegistry.ADVANCED_ENGINEER_ASSEMBLY_STATION_CONTROLLER.get(),
                    ModRegistry.DYSON_MODULE_DECONSTRUCTOR_CONTROLLER.get(),
                    ModRegistry.LASER_RECEIVER_CONTROLLER.get(),
                    ModRegistry.SPACE_STATION_RECEIVING_MODULE_CONTROLLER.get(),
                    ModRegistry.LAUNCH_MATRIX_CONTROLLER.get(),
                    ModRegistry.LAUNCH_PAD_CONTROLLER.get(),
                    ModRegistry.MAGLEV_TURNTABLE_CORE.get(),
                    ModRegistry.ADVANCED_LASER_RECEIVER_CONTROLLER.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HatchBlockEntity>> HATCH =
            BLOCK_ENTITIES.register("hatch", () -> BlockEntityType.Builder.of(HatchBlockEntity::new,
                    ModRegistry.ITEM_INPUT_HATCH.get(),
                    ModRegistry.ITEM_OUTPUT_HATCH.get(),
                    ModRegistry.ENERGY_INPUT_HATCH.get(),
                    ModRegistry.ENERGY_OUTPUT_HATCH.get(),
                    ModRegistry.ENERGY_FLUID_INPUT_HATCH.get(),
                    ModRegistry.FLUID_OUTPUT_HATCH.get(),
                    ModRegistry.ORBITAL_DOCKING_PORT_MODULE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HeavyRailBlockEntity>> HEAVY_RAIL =
            BLOCK_ENTITIES.register("heavy_rail", () -> BlockEntityType.Builder.of(HeavyRailBlockEntity::new,
                    ModRegistry.HEAVY_LOAD_TRACK_STRAIGHT.get()).build(null));

    private ModBlockEntities() {
    }

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITIES.register(modEventBus);
    }
}
