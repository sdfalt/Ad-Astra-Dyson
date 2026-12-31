package com.adastra.dyson.registry;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.block.EnergyConduitBlock;
import com.adastra.dyson.block.EnergyPipeBlock;
import com.adastra.dyson.block.HatchBlock;
import com.adastra.dyson.block.HeavyRailBlock;
import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.item.CreativeStructurePlacerItem;
import com.adastra.dyson.item.PayloadDismantlerItem;
import com.adastra.dyson.item.ProjectionToolItem;
import com.adastra.dyson.item.RocketItem;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.multiblock.MultiblockType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/** Full v0.21 registry: every item, block, machine, pipe, component, controller and hatch. */
public final class ModRegistry {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AdAstraDyson.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AdAstraDyson.MOD_ID);
    public static final List<Supplier<? extends Item>> CREATIVE_ITEMS = new ArrayList<>();

    // ---- items ------------------------------------------------------------------------
    public static final DeferredItem<Item> SILVER_INGOT = simpleItem("silver_ingot");
    public static final DeferredItem<Item> TIN_INGOT = simpleItem("tin_ingot");
    public static final DeferredItem<Item> PLATINUM_INGOT = simpleItem("platinum_ingot");
    public static final DeferredItem<Item> CRUSHER_HAMMER = ITEMS.registerItem(
            "crusher_hammer", Item::new, new Item.Properties().durability(512));
    public static final DeferredItem<Item> GOLD_POWDER = simpleItem("gold_powder");
    public static final DeferredItem<Item> SILVER_POWDER = simpleItem("silver_powder");
    public static final DeferredItem<Item> TIN_POWDER = simpleItem("tin_powder");
    public static final DeferredItem<Item> PLATINUM_POWDER = simpleItem("platinum_powder");
    public static final DeferredItem<Item> COAL_POWDER = simpleItem("coal_powder");
    public static final DeferredItem<Item> CHARCOAL_POWDER = simpleItem("charcoal_powder");
    public static final DeferredItem<Item> STEEL_POWDER = simpleItem("steel_powder");
    public static final DeferredItem<Item> DESH_POWDER = simpleItem("desh_powder");
    public static final DeferredItem<Item> NETHERITE_BLADE = simpleItem("netherite_blade");
    public static final DeferredItem<Item> ELECTRUM_POWDER = simpleItem("electrum_powder");
    public static final DeferredItem<Item> ELECTRUM_INGOT = simpleItem("electrum_ingot");
    public static final DeferredItem<Item> ENDER_POWDER = simpleItem("ender_powder");
    public static final DeferredItem<Item> ENDER_INGOT = simpleItem("ender_ingot");
    public static final DeferredItem<Item> SPECIAL_STEEL_POWDER = simpleItem("special_steel_powder");
    public static final DeferredItem<Item> SPECIAL_STEEL_INGOT = simpleItem("special_steel_ingot");
    /** Heat-resistant coronal alloy: the only building material that survives the solar station. */
    public static final DeferredItem<Item> SOLAR_ALLOY_INGOT = simpleItem("solar_alloy_ingot");
    public static final DeferredItem<Item> DIAMOND_POWDER = simpleItem("diamond_powder");
    public static final DeferredItem<Item> OBSIDIAN_POWDER = simpleItem("obsidian_powder");
    public static final DeferredItem<Item> CRYOTHEUM_POWDER = simpleItem("cryotheum_powder");
    public static final DeferredItem<Item> CRYOTHEUM = simpleItem("cryotheum");
    /** Advanced laser receiver materials: a coronal photon crystal and the photon-conducting alloy made from it. */
    public static final DeferredItem<Item> CORONA_CRYSTAL = simpleItem("corona_crystal");
    public static final DeferredItem<Item> PHOTON_ALLOY_INGOT = simpleItem("photon_alloy_ingot");
    // Steel and desh are provided by Ad Astra through the c: tags; no duplicate items here.
    // Payload modules and the reusable launch vehicle.
    public static final DeferredItem<Item> ORBITAL_FRAME_MODULE = simpleItem("orbital_frame_module");
    public static final DeferredItem<Item> SOLAR_SAIL_MODULE = simpleItem("solar_sail_module");
    public static final DeferredItem<Item> LAUNCH_VEHICLE = ITEMS.registerItem(
            "launch_vehicle", RocketItem::new, new Item.Properties().stacksTo(1));
    // Built-in projection: blueprint preview tool and creative one-click placer.
    public static final DeferredItem<Item> PROJECTION_TOOL = ITEMS.registerItem(
            "projection_tool", ProjectionToolItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> CREATIVE_STRUCTURE_PLACER = ITEMS.registerItem(
            "creative_structure_placer", CreativeStructurePlacerItem::new, new Item.Properties().stacksTo(1));
    /** Right-click a payload module entity to dismantle it back into all raw materials. */
    public static final DeferredItem<Item> PAYLOAD_DISMANTLER = ITEMS.registerItem(
            "payload_dismantler", PayloadDismantlerItem::new, new Item.Properties().stacksTo(1));

    static {
        // Items registered through ITEMS.registerItem are not added by simpleItem(), so list them here.
        CREATIVE_ITEMS.add(CRUSHER_HAMMER::get);
        CREATIVE_ITEMS.add(LAUNCH_VEHICLE::get);
        CREATIVE_ITEMS.add(PROJECTION_TOOL::get);
        CREATIVE_ITEMS.add(CREATIVE_STRUCTURE_PLACER::get);
        CREATIVE_ITEMS.add(PAYLOAD_DISMANTLER::get);
    }

    // ---- plain blocks -------------------------------------------------------------------
    public static final DeferredBlock<Block> SILVER_ORE = oreBlock("silver_ore");
    public static final DeferredBlock<Block> TIN_ORE = oreBlock("tin_ore");
    public static final DeferredBlock<Block> PLATINUM_ORE = oreBlock("platinum_ore");
    public static final DeferredBlock<Block> DEEPSLATE_SILVER_ORE = oreBlock("deepslate_silver_ore");
    public static final DeferredBlock<Block> DEEPSLATE_TIN_ORE = oreBlock("deepslate_tin_ore");
    public static final DeferredBlock<Block> DEEPSLATE_PLATINUM_ORE = oreBlock("deepslate_platinum_ore");
    public static final DeferredBlock<Block> HARDENED_GLASS = plainBlock("hardened_glass", machineProps());
    public static final DeferredBlock<Block> SPECIAL_STEEL_BLOCK = plainBlock("special_steel_block", machineProps());
    public static final DeferredBlock<Block> SOLAR_ALLOY_BLOCK = plainBlock("solar_alloy_block", machineProps());
    public static final DeferredBlock<Block> PHOTON_ALLOY_BLOCK = plainBlock("photon_alloy_block", machineProps());
    public static final DeferredBlock<Block> SPECIAL_STEEL_FRAME = plainBlock("special_steel_frame",
            machineProps().noOcclusion());

    // ---- single-block machines ------------------------------------------------------------
    public static final DeferredBlock<Block> FRAME_CUTTING_MACHINE = block("frame_cutting_machine",
            p -> new MachineBlock(p, MachineBlock.Kind.FRAME_CUTTER), machineProps());
    public static final DeferredBlock<Block> LAVA_FURNACE = block("lava_furnace",
            p -> new MachineBlock(p, MachineBlock.Kind.LAVA_FURNACE), machineProps());
    public static final DeferredBlock<Block> FLUID_TRANSPOSER = block("fluid_transposer",
            p -> new MachineBlock(p, MachineBlock.Kind.FLUID_TRANSPOSER), machineProps());
    public static final DeferredBlock<Block> ELECTROLYZER = block("electrolyzer",
            p -> new MachineBlock(p, MachineBlock.Kind.ELECTROLYZER), machineProps());
    public static final DeferredBlock<Block> CRUSHER = block("crusher",
            p -> new MachineBlock(p, MachineBlock.Kind.CRUSHER), machineProps());

    // ---- energy pipes ---------------------------------------------------------------------
    public static final DeferredBlock<Block> REDSTONE_ENERGY_PIPE_EMPTY = block("redstone_energy_pipe_empty",
            EnergyPipeBlock::new, pipeProps());
    public static final DeferredBlock<Block> REDSTONE_ENERGY_PIPE = block("redstone_energy_pipe",
            EnergyConduitBlock::new, pipeProps());
    public static final DeferredBlock<Block> RESONANCE_ENERGY_PIPE = block("resonance_energy_pipe",
            EnergyConduitBlock::new, pipeProps());
    public static final DeferredBlock<Block> CRYO_INFUSED_ENERGY_PIPE_EMPTY = block("cryo_infused_energy_pipe_empty",
            EnergyPipeBlock::new, pipeProps());
    public static final DeferredBlock<Block> CRYO_INFUSED_ENERGY_PIPE = block("cryo_infused_energy_pipe",
            EnergyConduitBlock::new, pipeProps());

    // ---- 21 multiblock components -----------------------------------------------------------
    public static final DeferredBlock<Block> ELECTROMAGNETIC_ACCELERATION_RAIL = plainBlock("electromagnetic_acceleration_rail", machineProps());
    public static final DeferredBlock<Block> LOADING_BAY_LOCK_CLAMP = plainBlock("loading_bay_lock_clamp", machineProps());
    public static final DeferredBlock<Block> LAUNCH_FOCUSING_RING = plainBlock("launch_focusing_ring", machineProps());
    public static final DeferredBlock<Block> HIGH_PRESSURE_SYNTHESIS_CORE = plainBlock("high_pressure_synthesis_core", machineProps());
    public static final DeferredBlock<Block> CONDENSER_BLOCK = plainBlock("condenser_block", machineProps());
    public static final DeferredBlock<Block> TOWER_HEAT_SHIELD = plainBlock("tower_heat_shield", machineProps());
    public static final DeferredBlock<Block> ROCKET_DOCKING_PAD = plainBlock("rocket_docking_pad", machineProps());
    public static final DeferredBlock<Block> CARGO_TRANSFER_ARM = plainBlock("cargo_transfer_arm", machineProps());
    public static final DeferredBlock<Block> FUEL_QUICK_DOCKING_VALVE = plainBlock("fuel_quick_docking_valve", machineProps());
    public static final DeferredBlock<Block> ROCKET_ASSEMBLY_BASE = plainBlock("rocket_assembly_base", machineProps());
    public static final DeferredBlock<Block> ASSEMBLY_ROBOTIC_ARM = plainBlock("assembly_robotic_arm", machineProps());
    public static final DeferredBlock<Block> ROCKET_CONTROL_CORE_ASSEMBLY_STATION = plainBlock("rocket_control_core_assembly_station", machineProps());
    public static final DeferredBlock<Block> DISMANTLING_CUTTING_HEAD = plainBlock("dismantling_cutting_head", machineProps());
    public static final DeferredBlock<Block> RECYCLING_ROBOTIC_ARM = plainBlock("recycling_robotic_arm", machineProps());
    public static final DeferredBlock<Block> MATERIAL_SORTING_OUTPUT = plainBlock("material_sorting_output", machineProps());
    public static final DeferredBlock<Block> LASER_RECEIVER_LENS = plainBlock("laser_receiver_lens", machineProps());
    public static final DeferredBlock<Block> PHOTON_CONVERSION_CORE = plainBlock("photon_conversion_core", machineProps());
    public static final DeferredBlock<Block> CRYOTHEUM_RADIATOR = plainBlock("cryotheum_radiator", machineProps());
    public static final DeferredBlock<Block> SOLAR_SAIL_MEMBRANE = plainBlock("solar_sail_membrane", machineProps());
    public static final DeferredBlock<Block> LIGHTWEIGHT_SAIL_FRAME = plainBlock("lightweight_sail_frame", machineProps());
    public static final DeferredBlock<Block> SAIL_ENERGY_CORE = plainBlock("sail_energy_core", machineProps());
    /** Advanced laser receiver components (photon alloy tier). */
    public static final DeferredBlock<Block> ADVANCED_LASER_LENS = plainBlock("advanced_laser_lens", machineProps());
    public static final DeferredBlock<Block> ADVANCED_PHOTON_CORE = plainBlock("advanced_photon_core", machineProps());
    public static final DeferredBlock<Block> PHOTON_RADIATOR = plainBlock("photon_radiator", machineProps());

    // ---- 10 dedicated controllers --------------------------------------------------------------
    public static final DeferredBlock<Block> ORBITAL_FRAME_ASSEMBLER_CONTROLLER = controller("orbital_frame_assembler_controller");
    public static final DeferredBlock<Block> SOLAR_SAIL_ASSEMBLER_CONTROLLER = controller("solar_sail_assembler_controller");
    public static final DeferredBlock<Block> ORBITAL_FUEL_SYNTHESIS_TOWER_CONTROLLER = controller("orbital_fuel_synthesis_tower_controller");
    public static final DeferredBlock<Block> ADVANCED_ENGINEER_ASSEMBLY_STATION_CONTROLLER = controller("advanced_engineer_assembly_station_controller");
    public static final DeferredBlock<Block> DYSON_MODULE_DECONSTRUCTOR_CONTROLLER = controller("dyson_module_deconstructor_controller");
    public static final DeferredBlock<Block> LASER_RECEIVER_CONTROLLER = controller("laser_receiver_controller");
    public static final DeferredBlock<Block> SPACE_STATION_RECEIVING_MODULE_CONTROLLER = controller("space_station_receiving_module_controller");
    public static final DeferredBlock<Block> LAUNCH_MATRIX_CONTROLLER = controller("launch_matrix_controller");
    public static final DeferredBlock<Block> LAUNCH_PAD_CONTROLLER = controller("launch_pad_controller");
    public static final DeferredBlock<Block> MAGLEV_TURNTABLE_CORE = controller("maglev_turntable_core");
    public static final DeferredBlock<Block> ADVANCED_LASER_RECEIVER_CONTROLLER = controller("advanced_laser_receiver_controller");

    // ---- 7 interface hatches -------------------------------------------------------------------
    public static final DeferredBlock<Block> ITEM_INPUT_HATCH = hatch("item_input_hatch");
    public static final DeferredBlock<Block> ITEM_OUTPUT_HATCH = hatch("item_output_hatch");
    public static final DeferredBlock<Block> ENERGY_INPUT_HATCH = hatch("energy_input_hatch");
    public static final DeferredBlock<Block> ENERGY_OUTPUT_HATCH = hatch("energy_output_hatch");
    public static final DeferredBlock<Block> ENERGY_FLUID_INPUT_HATCH = hatch("energy_fluid_input_hatch");
    public static final DeferredBlock<Block> FLUID_OUTPUT_HATCH = hatch("fluid_output_hatch");
    public static final DeferredBlock<Block> ORBITAL_DOCKING_PORT_MODULE = hatch("orbital_docking_port_module");

    // ---- transport & misc ------------------------------------------------------------------------
    public static final DeferredBlock<Block> HEAVY_LOAD_TRACK_STRAIGHT = block("heavy_load_track_straight",
            HeavyRailBlock::new, machineProps());

    private ModRegistry() {
    }

    private static BlockBehaviour.Properties machineProps() {
        return BlockBehaviour.Properties.of().strength(3.5F, 8.0F).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties oreProps() {
        return BlockBehaviour.Properties.of().strength(3.0F, 3.0F).requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties pipeProps() {
        return BlockBehaviour.Properties.of().strength(1.5F, 3.0F).noOcclusion().requiresCorrectToolForDrops();
    }

    private static DeferredItem<Item> simpleItem(String id) {
        DeferredItem<Item> item = ITEMS.registerSimpleItem(id);
        CREATIVE_ITEMS.add(item::get);
        return item;
    }

    private static DeferredBlock<Block> plainBlock(String id, BlockBehaviour.Properties properties) {
        DeferredBlock<Block> block = BLOCKS.registerSimpleBlock(id, properties);
        CREATIVE_ITEMS.add(ITEMS.registerSimpleBlockItem(block)::get);
        return block;
    }

    private static DeferredBlock<Block> oreBlock(String id) {
        return plainBlock(id, oreProps());
    }

    private static <B extends Block> DeferredBlock<Block> block(String id, Function<BlockBehaviour.Properties, B> factory,
                                                                 BlockBehaviour.Properties properties) {
        DeferredBlock<Block> block = BLOCKS.register(id, () -> factory.apply(properties));
        CREATIVE_ITEMS.add(ITEMS.registerSimpleBlockItem(block)::get);
        return block;
    }

    private static DeferredBlock<Block> controller(String id) {
        MultiblockType type = MultiblockType.byControllerId(id);
        if (type == null) {
            throw new IllegalStateException("No multiblock type for controller " + id);
        }
        return block(id, properties -> new ControllerBlock(properties, type),
                BlockBehaviour.Properties.of().strength(4.5F, 10.0F).requiresCorrectToolForDrops());
    }

    private static DeferredBlock<Block> hatch(String id) {
        HatchKind kind = HatchKind.byBlockId(id);
        if (kind == null) {
            throw new IllegalStateException("No hatch kind for " + id);
        }
        return block(id, properties -> new HatchBlock(properties, kind), machineProps());
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }
}
