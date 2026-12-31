package com.adastra.dyson.compat;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.HatchBlock;
import com.adastra.dyson.blockentity.MachineBlockEntity;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.multiblock.MultiblockBlueprint;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.registry.ModRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Recipe and info-page data shared by the optional JEI and EMI integrations.
 *
 * <p>Machine processes mirror the built-in tables in {@link MachineBlockEntity}; the info pages
 * describe controllers, hatches, pipes and tools using translation keys
 * {@code jei.ad_astra_dyson.info.<id>}.</p>
 */
public final class IntegrationContent {
    /**
     * One machine/structure process: inputs, outputs, and the processing time and energy draw
     * (ticks and FE per tick, mirroring the runtime tables in MachineBlockEntity /
     * ControllerBlockEntity) so JEI and EMI can show them on the recipe page.
     */
    public record MachineProcess(List<ItemStack> itemInputs, List<FluidStack> fluidInputs,
                                 List<ItemStack> itemOutputs, List<FluidStack> fluidOutputs,
                                 int ticks, int energyPerTick) {
        public static MachineProcess of(List<ItemStack> itemIn, List<FluidStack> fluidIn,
                                        List<ItemStack> itemOut, List<FluidStack> fluidOut,
                                        int ticks, int energyPerTick) {
            return new MachineProcess(List.copyOf(itemIn), List.copyOf(fluidIn),
                    List.copyOf(itemOut), List.copyOf(fluidOut), ticks, energyPerTick);
        }

        /** True when this process has a positive duration and can show a stats line. */
        public boolean hasStats() {
            return ticks > 0;
        }
    }

    /** Human-readable duration for a tick count: whole seconds when possible, else one decimal. */
    public static String secondsText(int ticks) {
        if (ticks % 20 == 0) {
            return (ticks / 20) + "s";
        }
        return String.format(Locale.ROOT, "%.1fs", ticks / 20.0);
    }

    public record InfoEntry(ItemLike item, String key) {
    }

    /** One multiblock structure as a JEI/EMI recipe: the controller plus every block of its blueprint. */
    public record StructureRecipe(MultiblockType type, ItemStack controller, List<ItemStack> materials) {
    }

    private IntegrationContent() {
    }

    private static ItemStack stack(ItemLike item, int count) {
        return new ItemStack(item, count);
    }

    private static FluidStack fluid(Fluid fluid, int mb) {
        return new FluidStack(fluid, mb);
    }

    public static List<MachineProcess> frameCutterRecipes() {
        // 40 ticks, 20 FE/t (MachineBlockEntity.FRAME_CUTTER_TICKS / _ENERGY).
        return List.of(MachineProcess.of(
                List.of(stack(ModRegistry.SPECIAL_STEEL_BLOCK.get(), 1)), List.of(),
                List.of(stack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 9)), List.of(), 40, 20));
    }

    public static List<MachineProcess> lavaFurnaceRecipes() {
        List<MachineProcess> list = new ArrayList<>();
        for (MachineBlockEntity.MeltRecipe recipe : MachineBlockEntity.meltRecipes()) {
            list.add(MachineProcess.of(
                    List.of(new ItemStack(recipe.input())), List.of(),
                    List.of(), List.of(fluid(recipe.fluid().get(), recipe.amount())),
                    recipe.ticks(), recipe.energyPerTick()));
        }
        return List.copyOf(list);
    }

    public static List<MachineProcess> fluidTransposerRecipes() {
        List<MachineProcess> list = new ArrayList<>();
        // Fill: empty bucket + 1000 mB of any mod fluid -> matching bucket (20 ticks, 10 FE/t).
        for (ModFluids.Entry entry : ModFluids.ALL.values()) {
            list.add(MachineProcess.of(
                    List.of(new ItemStack(Items.BUCKET)), List.of(fluid(entry.source(), 1000)),
                    List.of(new ItemStack(entry.bucketItem())), List.of(), 20, 10));
        }
        // Fill: empty pipe shells -> filled pipes (40 ticks, 10 FE/t).
        list.add(MachineProcess.of(
                List.of(stack(ModRegistry.REDSTONE_ENERGY_PIPE_EMPTY.get(), 1)),
                List.of(fluid(ModFluids.MOLTEN_REDSTONE.source(), 200)),
                List.of(stack(ModRegistry.REDSTONE_ENERGY_PIPE.get(), 1)), List.of(), 40, 10));
        list.add(MachineProcess.of(
                List.of(stack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE_EMPTY.get(), 1)),
                List.of(fluid(ModFluids.CRYOTHEUM_SOLUTION.source(), 500)),
                List.of(stack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 1)), List.of(), 40, 10));
        // Empty: one of our buckets back into the tank (20 ticks, no energy).
        for (ModFluids.Entry entry : ModFluids.ALL.values()) {
            list.add(MachineProcess.of(
                    List.of(new ItemStack(entry.bucketItem())), List.of(),
                    List.of(new ItemStack(Items.BUCKET)), List.of(fluid(entry.source(), 1000)), 20, 0));
        }
        return List.copyOf(list);
    }

    public static List<MachineProcess> electrolyzerRecipes() {
        // 100 ticks, 40 FE/t.
        List<FluidStack> outputs = List.of(
                fluid(ModFluids.LIQUID_HYDROGEN.source(), 1000),
                fluid(ModFluids.LIQUID_OXYGEN.source(), 1000));
        return List.of(
                MachineProcess.of(List.of(), List.of(fluid(Fluids.WATER, 1000)), List.of(), outputs, 100, 40),
                MachineProcess.of(List.of(new ItemStack(Items.ICE)), List.of(), List.of(), outputs, 100, 40),
                MachineProcess.of(List.of(new ItemStack(Items.PACKED_ICE)), List.of(), List.of(), outputs, 100, 40));
    }

    public static List<MachineProcess> frameAssemblerRecipes() {
        // 200 ticks, 25 FE/t.
        return List.of(MachineProcess.of(
                List.of(stack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 32),
                        stack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 6)),
                List.of(),
                List.of(stack(ModRegistry.ORBITAL_FRAME_MODULE.get(), 1)), List.of(), 200, 25));
    }

    public static List<MachineProcess> sailAssemblerRecipes() {
        // 150 ticks, 20 FE/t.
        return List.of(MachineProcess.of(
                List.of(stack(ModRegistry.LIGHTWEIGHT_SAIL_FRAME.get(), 4),
                        stack(ModRegistry.SOLAR_SAIL_MEMBRANE.get(), 4),
                        stack(ModRegistry.SAIL_ENERGY_CORE.get(), 1)),
                List.of(),
                List.of(stack(ModRegistry.SOLAR_SAIL_MODULE.get(), 1)), List.of(), 150, 20));
    }

    public static List<MachineProcess> deconstructorRecipes() {
        // 100 ticks, 20 FE/t.
        return List.of(
                MachineProcess.of(
                        List.of(stack(ModRegistry.ORBITAL_FRAME_MODULE.get(), 1)), List.of(),
                        List.of(stack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 24),
                                stack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 4)), List.of(), 100, 20),
                MachineProcess.of(
                        List.of(stack(ModRegistry.SOLAR_SAIL_MODULE.get(), 1)), List.of(),
                        List.of(stack(ModRegistry.LIGHTWEIGHT_SAIL_FRAME.get(), 2),
                                stack(ModRegistry.SOLAR_SAIL_MEMBRANE.get(), 2)), List.of(), 100, 20));
    }

    /** Fuel synthesis tower: 1000 mB liquid hydrogen + 1000 mB liquid oxygen + 1 desh powder -> 2000 mB rocket fuel (200 ticks, 50 FE/t). */
    public static List<MachineProcess> fuelTowerRecipes() {
        return List.of(MachineProcess.of(
                List.of(stack(ModRegistry.DESH_POWDER.get(), 1)),
                List.of(fluid(ModFluids.LIQUID_HYDROGEN.source(), 1000),
                        fluid(ModFluids.LIQUID_OXYGEN.source(), 1000)),
                List.of(),
                List.of(fluid(ModFluids.ROCKET_FUEL.source(), 2000)), 200, 50));
    }

    /** Advanced engineer assembly table: builds one launch vehicle from frames, glass, ingots and a control core (400 ticks, 50 FE/t). */
    public static List<MachineProcess> assemblyTableRecipes() {
        return List.of(MachineProcess.of(
                List.of(stack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 6),
                        stack(ModRegistry.HARDENED_GLASS.get(), 4),
                        stack(ModRegistry.ELECTRUM_INGOT.get(), 4),
                        stack(ModRegistry.ENDER_INGOT.get(), 2),
                        stack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 2),
                        stack(ModRegistry.ROCKET_CONTROL_CORE_ASSEMBLY_STATION.get(), 1)),
                List.of(),
                List.of(stack(ModRegistry.LAUNCH_VEHICLE.get(), 1)),
                List.of(), 400, 50));
    }

    /**
     * Recipes a formed multiblock controller produces: what the structure crafts, not the recipe
     * that builds the structure itself. Structures without an item/fluid recipe return an empty list.
     */
    public static List<MachineProcess> structureProcesses(MultiblockType type) {
        if (type == null) {
            return List.of();
        }
        return switch (type.kind) {
            case FRAME_ASSEMBLER -> frameAssemblerRecipes();
            case SAIL_ASSEMBLER -> sailAssemblerRecipes();
            case FUEL_TOWER -> fuelTowerRecipes();
            case ASSEMBLY_TABLE -> assemblyTableRecipes();
            case DECONSTRUCTOR -> deconstructorRecipes();
            default -> List.of();
        };
    }

    private static String key(String id) {
        return "jei.ad_astra_dyson.info." + id;
    }

    /** Controller block item of a multiblock type, or AIR when it is not registered. */
    private static Item controllerItem(MultiblockType type) {
        Block block = BuiltInRegistries.BLOCK.get(AdAstraDyson.id(type.controllerId));
        return block.asItem();
    }

    /** Multiblock type whose controller block item equals the given item, or null. */
    public static MultiblockType typeFor(ItemLike item) {
        Item target = item.asItem();
        if (target == Items.AIR) {
            return null;
        }
        for (MultiblockType type : MultiblockType.values()) {
            if (controllerItem(type) == target) {
                return type;
            }
        }
        return null;
    }

    private static String blockName(String id) {
        return BuiltInRegistries.BLOCK.get(AdAstraDyson.id(id)).getName().getString();
    }

    private static String joinBlockNames(List<String> ids) {
        List<String> names = new ArrayList<>();
        for (String id : ids) {
            names.add(blockName(id));
        }
        return String.join(" / ", names);
    }

    /**
     * One structure per multiblock type: the controller and the exact block counts of its
     * blueprint, so the material list is always sufficient to build and matches the projection.
     */
    public static List<StructureRecipe> structureRecipes() {
        List<StructureRecipe> recipes = new ArrayList<>();
        for (MultiblockType type : MultiblockType.values()) {
            Item controllerItem = controllerItem(type);
            if (controllerItem == Items.AIR) {
                continue;
            }
            Map<Item, Integer> counts = new LinkedHashMap<>();
            for (MultiblockBlueprint.Cell cell : MultiblockBlueprint.blueprint(type)) {
                Item item = cell.state().getBlock().asItem();
                if (item != Items.AIR) {
                    counts.merge(item, 1, Integer::sum);
                }
            }
            counts.remove(controllerItem);
            List<Item> sorted = new ArrayList<>(counts.keySet());
            sorted.sort(Comparator.comparing(item -> BuiltInRegistries.ITEM.getKey(item).getPath()));
            List<ItemStack> materials = new ArrayList<>();
            for (Item item : sorted) {
                materials.add(new ItemStack(item, counts.get(item)));
            }
            recipes.add(new StructureRecipe(type, new ItemStack(controllerItem), List.copyOf(materials)));
        }
        return List.copyOf(recipes);
    }

    /** Total number of blocks placed by the projection blueprint (including the controller). */
    public static int structureBlockCount(MultiblockType type) {
        return MultiblockBlueprint.blueprint(type).size();
    }

    /** "What is needed" page for a multiblock: size, casing, components, hatches, fixed ports and total. */
    public static Component structureRequirements(MultiblockType type) {
        StringBuilder sb = new StringBuilder();
        sb.append(Component.translatable("jei.ad_astra_dyson.structure.header",
                Component.translatable(MultiblockBlueprint.nameKey(type)), type.sizeText()).getString());
        if (MultiblockBlueprint.openTop(type)) {
            sb.append('\n').append(Component.translatable("jei.ad_astra_dyson.structure.open_top").getString());
        }
        sb.append('\n').append(Component.translatable("jei.ad_astra_dyson.structure.casing",
                joinBlockNames(type.casing)).getString());

        List<String> parts = new ArrayList<>();
        List<Map.Entry<String, Integer>> required = new ArrayList<>(type.requiredCounts.entrySet());
        required.sort(Map.Entry.comparingByKey());
        for (Map.Entry<String, Integer> entry : required) {
            Block block = BuiltInRegistries.BLOCK.get(AdAstraDyson.id(entry.getKey()));
            if (block instanceof HatchBlock) {
                continue;
            }
            parts.add(Component.translatable("jei.ad_astra_dyson.structure.entry",
                    block.getName(), entry.getValue()).getString());
        }
        if (!parts.isEmpty()) {
            sb.append('\n').append(Component.translatable("jei.ad_astra_dyson.structure.parts",
                    String.join(", ", parts)).getString());
        }

        List<String> hatches = new ArrayList<>();
        for (Map.Entry<HatchKind, Integer> entry : type.requiredHatchCounts().entrySet()) {
            HatchKind kind = entry.getKey();
            Block block = BuiltInRegistries.BLOCK.get(AdAstraDyson.id(kind.blockId));
            int count = Math.max(entry.getValue(), type.requiredCounts.getOrDefault(kind.blockId, 1));
            hatches.add(Component.translatable("jei.ad_astra_dyson.structure.entry",
                    block.getName(), count).getString());
        }
        if (!hatches.isEmpty()) {
            sb.append('\n').append(Component.translatable("jei.ad_astra_dyson.structure.hatches",
                    String.join(", ", hatches)).getString());
        }

        String portKey = "jei.ad_astra_dyson.structure.ports." + type.name().toLowerCase(Locale.ROOT);
        sb.append('\n').append(Component.translatable("jei.ad_astra_dyson.structure.ports",
                Component.translatable(portKey)).getString());
        sb.append('\n').append(Component.translatable("jei.ad_astra_dyson.structure.total",
                structureBlockCount(type)).getString());
        return Component.literal(sb.toString());
    }

    /** Info pages for an entry: its description plus, for multiblock controllers, the requirements page. */
    public static List<Component> infoComponents(InfoEntry entry) {
        List<Component> components = new ArrayList<>();
        components.add(Component.translatable(entry.key()));
        MultiblockType type = typeFor(entry.item());
        if (type != null) {
            components.add(structureRequirements(type));
        }
        return components;
    }

    public static List<InfoEntry> infoEntries() {
        List<InfoEntry> list = new ArrayList<>();
        // Single-block machines.
        list.add(new InfoEntry(ModRegistry.FRAME_CUTTING_MACHINE.get(), key("frame_cutting_machine")));
        list.add(new InfoEntry(ModRegistry.LAVA_FURNACE.get(), key("lava_furnace")));
        list.add(new InfoEntry(ModRegistry.FLUID_TRANSPOSER.get(), key("fluid_transposer")));
        list.add(new InfoEntry(ModRegistry.ELECTROLYZER.get(), key("electrolyzer")));
        list.add(new InfoEntry(ModRegistry.CRUSHER.get(), key("crusher")));
        // Controllers.
        list.add(new InfoEntry(ModRegistry.ORBITAL_FRAME_ASSEMBLER_CONTROLLER.get(), key("orbital_frame_assembler_controller")));
        list.add(new InfoEntry(ModRegistry.SOLAR_SAIL_ASSEMBLER_CONTROLLER.get(), key("solar_sail_assembler_controller")));
        list.add(new InfoEntry(ModRegistry.ORBITAL_FUEL_SYNTHESIS_TOWER_CONTROLLER.get(), key("orbital_fuel_synthesis_tower_controller")));
        list.add(new InfoEntry(ModRegistry.ADVANCED_ENGINEER_ASSEMBLY_STATION_CONTROLLER.get(), key("advanced_engineer_assembly_station_controller")));
        list.add(new InfoEntry(ModRegistry.DYSON_MODULE_DECONSTRUCTOR_CONTROLLER.get(), key("dyson_module_deconstructor_controller")));
        list.add(new InfoEntry(ModRegistry.LASER_RECEIVER_CONTROLLER.get(), key("laser_receiver_controller")));
        list.add(new InfoEntry(ModRegistry.ADVANCED_LASER_RECEIVER_CONTROLLER.get(), key("advanced_laser_receiver_controller")));
        list.add(new InfoEntry(ModRegistry.SPACE_STATION_RECEIVING_MODULE_CONTROLLER.get(), key("space_station_receiving_module_controller")));
        list.add(new InfoEntry(ModRegistry.LAUNCH_MATRIX_CONTROLLER.get(), key("launch_matrix_controller")));
        list.add(new InfoEntry(ModRegistry.LAUNCH_PAD_CONTROLLER.get(), key("launch_pad_controller")));
        list.add(new InfoEntry(ModRegistry.MAGLEV_TURNTABLE_CORE.get(), key("maglev_turntable_core")));
        // Hatches.
        list.add(new InfoEntry(ModRegistry.ITEM_INPUT_HATCH.get(), key("item_input_hatch")));
        list.add(new InfoEntry(ModRegistry.ITEM_OUTPUT_HATCH.get(), key("item_output_hatch")));
        list.add(new InfoEntry(ModRegistry.ENERGY_INPUT_HATCH.get(), key("energy_input_hatch")));
        list.add(new InfoEntry(ModRegistry.ENERGY_OUTPUT_HATCH.get(), key("energy_output_hatch")));
        list.add(new InfoEntry(ModRegistry.ENERGY_FLUID_INPUT_HATCH.get(), key("energy_fluid_input_hatch")));
        list.add(new InfoEntry(ModRegistry.FLUID_OUTPUT_HATCH.get(), key("fluid_output_hatch")));
        list.add(new InfoEntry(ModRegistry.ORBITAL_DOCKING_PORT_MODULE.get(), key("orbital_docking_port_module")));
        // Pipes.
        list.add(new InfoEntry(ModRegistry.REDSTONE_ENERGY_PIPE_EMPTY.get(), key("redstone_energy_pipe_empty")));
        list.add(new InfoEntry(ModRegistry.REDSTONE_ENERGY_PIPE.get(), key("redstone_energy_pipe")));
        list.add(new InfoEntry(ModRegistry.RESONANCE_ENERGY_PIPE.get(), key("resonance_energy_pipe")));
        list.add(new InfoEntry(ModRegistry.CRYO_INFUSED_ENERGY_PIPE_EMPTY.get(), key("cryo_infused_energy_pipe_empty")));
        list.add(new InfoEntry(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), key("cryo_infused_energy_pipe")));
        // Tools, vehicles and special blocks.
        list.add(new InfoEntry(ModRegistry.PROJECTION_TOOL.get(), key("projection_tool")));
        list.add(new InfoEntry(ModRegistry.CREATIVE_STRUCTURE_PLACER.get(), key("creative_structure_placer")));
        list.add(new InfoEntry(ModRegistry.PAYLOAD_DISMANTLER.get(), key("payload_dismantler")));
        list.add(new InfoEntry(ModRegistry.LAUNCH_VEHICLE.get(), key("launch_vehicle")));
        list.add(new InfoEntry(ModRegistry.HEAVY_LOAD_TRACK_STRAIGHT.get(), key("heavy_load_track_straight")));
        list.add(new InfoEntry(ModRegistry.ORBITAL_FRAME_MODULE.get(), key("orbital_frame_module")));
        list.add(new InfoEntry(ModRegistry.SOLAR_SAIL_MODULE.get(), key("solar_sail_module")));
        list.add(new InfoEntry(ModRegistry.SOLAR_ALLOY_BLOCK.get(), key("solar_alloy_block")));
        // Advanced laser receiver materials and components.
        list.add(new InfoEntry(ModRegistry.CORONA_CRYSTAL.get(), key("corona_crystal")));
        list.add(new InfoEntry(ModRegistry.PHOTON_ALLOY_INGOT.get(), key("photon_alloy_ingot")));
        list.add(new InfoEntry(ModRegistry.PHOTON_ALLOY_BLOCK.get(), key("photon_alloy_block")));
        list.add(new InfoEntry(ModRegistry.ADVANCED_LASER_LENS.get(), key("advanced_laser_lens")));
        list.add(new InfoEntry(ModRegistry.ADVANCED_PHOTON_CORE.get(), key("advanced_photon_core")));
        list.add(new InfoEntry(ModRegistry.PHOTON_RADIATOR.get(), key("photon_radiator")));
        return List.copyOf(list);
    }
}
