package com.adastra.dyson.compat.emi;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.client.ControllerScreen;
import com.adastra.dyson.client.HatchScreen;
import com.adastra.dyson.client.MachineScreen;
import com.adastra.dyson.compat.IntegrationContent;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.recipe.CrushingRecipe;
import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.recipe.ProcessTable;
import com.adastra.dyson.registry.ModMenus;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.RecipeFill;
import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * EMI plugin: custom crushing category, machine process categories and info pages.
 * Only discovered and loaded by EMI through {@link EmiEntrypoint} when EMI is installed.
 */
@EmiEntrypoint
public final class AdAstraEmiPlugin implements EmiPlugin {
    static final EmiRecipeCategory CRUSHING = new EmiRecipeCategory(
            AdAstraDyson.id("crushing"), EmiStack.of(ModRegistry.CRUSHER_HAMMER.get()));
    static final EmiRecipeCategory FRAME_CUTTER = category("frame_cutter", ModRegistry.FRAME_CUTTING_MACHINE.get());
    static final EmiRecipeCategory CRUSHER =
            category("crusher", ModRegistry.CRUSHER.get());
    static final EmiRecipeCategory LAVA_FURNACE = category("lava_furnace", ModRegistry.LAVA_FURNACE.get());
    static final EmiRecipeCategory FLUID_TRANSPOSER = category("fluid_transposer", ModRegistry.FLUID_TRANSPOSER.get());
    static final EmiRecipeCategory ELECTROLYZER = category("electrolyzer", ModRegistry.ELECTROLYZER.get());
    static final EmiRecipeCategory FRAME_ASSEMBLER =
            category("frame_assembler", ModRegistry.ORBITAL_FRAME_ASSEMBLER_CONTROLLER.get());
    static final EmiRecipeCategory SAIL_ASSEMBLER =
            category("sail_assembler", ModRegistry.SOLAR_SAIL_ASSEMBLER_CONTROLLER.get());
    static final EmiRecipeCategory FUEL_TOWER =
            category("fuel_tower", ModRegistry.ORBITAL_FUEL_SYNTHESIS_TOWER_CONTROLLER.get());
    static final EmiRecipeCategory ASSEMBLY_TABLE =
            category("assembly_table", ModRegistry.ADVANCED_ENGINEER_ASSEMBLY_STATION_CONTROLLER.get());
    static final EmiRecipeCategory DECONSTRUCTOR =
            category("deconstructor", ModRegistry.DYSON_MODULE_DECONSTRUCTOR_CONTROLLER.get());
    static final EmiRecipeCategory MULTIBLOCK_STRUCTURE =
            category("multiblock_structure", ModRegistry.ORBITAL_FRAME_ASSEMBLER_CONTROLLER.get());

    private static EmiRecipeCategory category(String id, net.minecraft.world.level.ItemLike icon) {
        return new EmiRecipeCategory(AdAstraDyson.id(id), EmiStack.of(icon));
    }

    @Override
    public void register(EmiRegistry registry) {
        registry.addCategory(CRUSHING);
        registry.addCategory(CRUSHER);
        registry.addCategory(FRAME_CUTTER);
        registry.addCategory(LAVA_FURNACE);
        registry.addCategory(FLUID_TRANSPOSER);
        registry.addCategory(ELECTROLYZER);
        registry.addCategory(FRAME_ASSEMBLER);
        registry.addCategory(SAIL_ASSEMBLER);
        registry.addCategory(FUEL_TOWER);
        registry.addCategory(ASSEMBLY_TABLE);
        registry.addCategory(DECONSTRUCTOR);
        registry.addCategory(MULTIBLOCK_STRUCTURE);

        registry.addWorkstation(CRUSHING, EmiStack.of(ModRegistry.CRUSHER_HAMMER.get()));
        registry.addWorkstation(CRUSHER, EmiStack.of(ModRegistry.CRUSHER.get()));
        registry.addWorkstation(FRAME_CUTTER, EmiStack.of(ModRegistry.FRAME_CUTTING_MACHINE.get()));
        registry.addWorkstation(LAVA_FURNACE, EmiStack.of(ModRegistry.LAVA_FURNACE.get()));
        registry.addWorkstation(FLUID_TRANSPOSER, EmiStack.of(ModRegistry.FLUID_TRANSPOSER.get()));
        registry.addWorkstation(ELECTROLYZER, EmiStack.of(ModRegistry.ELECTROLYZER.get()));
        registry.addWorkstation(FRAME_ASSEMBLER, EmiStack.of(ModRegistry.ORBITAL_FRAME_ASSEMBLER_CONTROLLER.get()));
        registry.addWorkstation(SAIL_ASSEMBLER, EmiStack.of(ModRegistry.SOLAR_SAIL_ASSEMBLER_CONTROLLER.get()));
        registry.addWorkstation(FUEL_TOWER, EmiStack.of(ModRegistry.ORBITAL_FUEL_SYNTHESIS_TOWER_CONTROLLER.get()));
        registry.addWorkstation(ASSEMBLY_TABLE, EmiStack.of(ModRegistry.ADVANCED_ENGINEER_ASSEMBLY_STATION_CONTROLLER.get()));
        registry.addWorkstation(DECONSTRUCTOR, EmiStack.of(ModRegistry.DYSON_MODULE_DECONSTRUCTOR_CONTROLLER.get()));

        int index = 0;
        for (RecipeHolder<CraftingRecipe> holder : RecipeFill.sortedCrushingHolders(registry.getRecipeManager())) {
            if (holder.value() instanceof CrushingRecipe crushing) {
                // Hammer page (crafting-table crushing, durability based).
                registry.addRecipe(new EmiCategories.ProcessEmiRecipe(CRUSHING,
                        AdAstraDyson.id("emi/crushing/" + index),
                        "crushing", index, null, List.of(),
                        List.of(EmiIngredient.of(crushing.ingredient()),
                                EmiStack.of(ModRegistry.CRUSHER_HAMMER.get())),
                        List.of(),
                        List.of(EmiStack.of(crushing.result())),
                        List.of(), 0, 0));
                // Crusher machine page (FE powered, same recipes, no hammer).
                registry.addRecipe(new EmiCategories.ProcessEmiRecipe(CRUSHER,
                        AdAstraDyson.id("emi/crusher/" + index),
                        RecipeFill.CRUSHER, index, crushing.ingredient(), List.of(),
                        List.of(EmiIngredient.of(crushing.ingredient())),
                        List.of(),
                        List.of(EmiStack.of(crushing.result())),
                        List.of(), ProcessTable.CRUSHER_TICKS, ProcessTable.CRUSHER_ENERGY));
                index++;
            }
        }

        addProcesses(registry, FRAME_CUTTER, "frame_cutter", IntegrationContent.frameCutterRecipes());
        addProcesses(registry, LAVA_FURNACE, "lava_furnace", IntegrationContent.lavaFurnaceRecipes());
        addProcesses(registry, FLUID_TRANSPOSER, "fluid_transposer", IntegrationContent.fluidTransposerRecipes());
        addProcesses(registry, ELECTROLYZER, "electrolyzer", IntegrationContent.electrolyzerRecipes());
        addProcesses(registry, FRAME_ASSEMBLER, "frame_assembler", IntegrationContent.frameAssemblerRecipes());
        addProcesses(registry, SAIL_ASSEMBLER, "sail_assembler", IntegrationContent.sailAssemblerRecipes());
        addProcesses(registry, FUEL_TOWER, "fuel_tower", IntegrationContent.fuelTowerRecipes());
        addProcesses(registry, ASSEMBLY_TABLE, "assembly_table", IntegrationContent.assemblyTableRecipes());
        addProcesses(registry, DECONSTRUCTOR, "deconstructor", IntegrationContent.deconstructorRecipes());

        for (IntegrationContent.StructureRecipe recipe : IntegrationContent.structureRecipes()) {
            registry.addWorkstation(MULTIBLOCK_STRUCTURE, EmiStack.of(recipe.controller()));
            registry.addRecipe(new EmiCategories.StructureEmiRecipe(recipe));
        }

        for (IntegrationContent.InfoEntry entry : IntegrationContent.infoEntries()) {
            String path = BuiltInRegistries.ITEM.getKey(entry.item().asItem()).getPath();
            registry.addRecipe(new EmiInfoRecipe(
                    List.of(EmiStack.of(entry.item())),
                    IntegrationContent.infoComponents(entry),
                    AdAstraDyson.id("emi/info/" + path)));
        }

        registry.addRecipeHandler(ModMenus.MACHINE.get(), new EmiHandlers.MachineFillHandler());
        registry.addRecipeHandler(ModMenus.HATCH.get(), new EmiHandlers.HatchFillHandler());
        registry.addDragDropHandler(MachineScreen.class, new EmiHandlers.MachineDragDropHandler());
        registry.addDragDropHandler(HatchScreen.class, new EmiHandlers.HatchDragDropHandler());
        // The launch pad / station receiver / turntable screens draw a side information box beside
        // the panel; report it as an EMI exclusion area so EMI's ingredient panel moves aside
        // instead of overlapping the box (same fix as the JEI getGuiExtraAreas handler).
        registry.addExclusionArea(ControllerScreen.class, (screen, consumer) -> {
            Rect2i area = screen.infoPanelArea();
            if (area != null) {
                consumer.accept(new Bounds(area.getX(), area.getY(), area.getWidth(), area.getHeight()));
            }
        });
    }

    /** Opens EMI's recipe category of the recipes a multiblock structure makes. */
    static boolean openStructureRecipes(MultiblockType type) {
        EmiRecipeCategory category = switch (type.kind) {
            case FRAME_ASSEMBLER -> FRAME_ASSEMBLER;
            case SAIL_ASSEMBLER -> SAIL_ASSEMBLER;
            case FUEL_TOWER -> FUEL_TOWER;
            case ASSEMBLY_TABLE -> ASSEMBLY_TABLE;
            case DECONSTRUCTOR -> DECONSTRUCTOR;
            default -> null;
        };
        if (category == null) {
            return false;
        }
        EmiApi.displayRecipeCategory(category);
        return true;
    }

    /** Opens EMI's recipe category of the recipes a single-block machine produces. */
    static boolean openMachineRecipes(MachineBlock.Kind kind) {
        EmiRecipeCategory category = switch (kind) {
            case FRAME_CUTTER -> FRAME_CUTTER;
            case LAVA_FURNACE -> LAVA_FURNACE;
            case FLUID_TRANSPOSER -> FLUID_TRANSPOSER;
            case ELECTROLYZER -> ELECTROLYZER;
            case CRUSHER -> CRUSHER;
        };
        EmiApi.displayRecipeCategory(category);
        return true;
    }

    private static void addProcesses(EmiRegistry registry, EmiRecipeCategory category, String id,
                                     List<MachineProcess> processes) {
        int index = 0;
        for (MachineProcess process : processes) {
            List<ItemStack> itemStacks = new ArrayList<>();
            List<EmiIngredient> itemInputs = new ArrayList<>();
            for (ItemStack stack : process.itemInputs()) {
                itemStacks.add(stack.copy());
                itemInputs.add(EmiStack.of(stack));
            }
            List<EmiIngredient> fluidInputs = new ArrayList<>();
            for (FluidStack stack : process.fluidInputs()) {
                fluidInputs.add(EmiStack.of(stack.getFluid(), stack.getAmount()));
            }
            List<EmiStack> itemOutputs = new ArrayList<>();
            for (ItemStack stack : process.itemOutputs()) {
                itemOutputs.add(EmiStack.of(stack));
            }
            List<EmiStack> fluidOutputs = new ArrayList<>();
            for (FluidStack stack : process.fluidOutputs()) {
                fluidOutputs.add(EmiStack.of(stack.getFluid(), stack.getAmount()));
            }
            registry.addRecipe(new EmiCategories.ProcessEmiRecipe(category,
                    AdAstraDyson.id("emi/" + id + "/" + index),
                    id, index, null, itemStacks, itemInputs, fluidInputs, itemOutputs, fluidOutputs,
                    process.ticks(), process.energyPerTick()));
            index++;
        }
    }


}
