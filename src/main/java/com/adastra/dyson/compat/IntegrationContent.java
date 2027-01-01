package com.adastra.dyson.compat;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.Config;
import com.adastra.dyson.block.HatchBlock;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.multiblock.MultiblockBlueprint;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.recipe.ProcessTable;
import com.adastra.dyson.registry.ModRegistry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Info-page and structure data shared by the optional JEI and EMI integrations.
 *
 * <p>Machine and multiblock process recipes are no longer duplicated here: every recipe method
 * delegates to {@link ProcessTable}, the same table the block entities execute. This class only
 * adds the presentation-side content (info pages, structure requirement pages and the blueprint
 * based structure recipes).</p>
 */
public final class IntegrationContent {
    public record InfoEntry(ItemLike item, String key) {
    }

    /** One multiblock structure as a JEI/EMI recipe: the controller plus every block of its blueprint. */
    public record StructureRecipe(MultiblockType type, ItemStack controller, List<ItemStack> materials) {
    }

    private IntegrationContent() {
    }

    // ---- process recipes (delegates to the single runtime table) ------------------------------

    /** Human-readable duration for a tick count: whole seconds when possible, else one decimal. */
    public static String secondsText(int ticks) {
        return MachineProcess.secondsText(ticks);
    }

    public static List<MachineProcess> frameCutterRecipes() {
        return ProcessTable.frameCutterRecipes();
    }

    public static List<MachineProcess> lavaFurnaceRecipes() {
        return ProcessTable.lavaFurnaceRecipes();
    }

    public static List<MachineProcess> fluidTransposerRecipes() {
        return ProcessTable.fluidTransposerRecipes();
    }

    public static List<MachineProcess> electrolyzerRecipes() {
        return ProcessTable.electrolyzerRecipes();
    }

    public static List<MachineProcess> frameAssemblerRecipes() {
        return ProcessTable.frameAssemblerRecipes();
    }

    public static List<MachineProcess> sailAssemblerRecipes() {
        return ProcessTable.sailAssemblerRecipes();
    }

    public static List<MachineProcess> fuelTowerRecipes() {
        return ProcessTable.fuelTowerRecipes();
    }

    public static List<MachineProcess> assemblyTableRecipes() {
        return ProcessTable.assemblyTableRecipes();
    }

    public static List<MachineProcess> deconstructorRecipes() {
        return ProcessTable.deconstructorRecipes();
    }

    /**
     * Recipes a formed multiblock controller produces: what the structure crafts, not the recipe
     * that builds the structure itself. Structures without an item/fluid recipe return an empty list.
     */
    public static List<MachineProcess> structureProcesses(MultiblockType type) {
        return ProcessTable.structureProcesses(type);
    }

    // ---- info pages -------------------------------------------------------------------------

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
            if (type.kind == MultiblockType.Kind.LAUNCH_PAD
                    || type.kind == MultiblockType.Kind.STATION_RECEIVER) {
                // Show the live config values instead of only the default numbers in the text above.
                components.add(Component.translatable("jei.ad_astra_dyson.info.current_config",
                        Config.ROCKET_FUEL_CAPACITY.get(), Config.ROCKET_CARGO_FUEL_CAPACITY.get(),
                        Config.STATION_FUEL_CAPACITY.get()));
            }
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
