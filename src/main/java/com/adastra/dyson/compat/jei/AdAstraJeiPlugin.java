package com.adastra.dyson.compat.jei;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.client.ControllerScreen;
import com.adastra.dyson.client.HatchScreen;
import com.adastra.dyson.client.MachineScreen;
import com.adastra.dyson.compat.IntegrationContent;
import com.adastra.dyson.compat.ProcessLayout;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.recipe.CrushingRecipe;
import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.recipe.ProcessTable;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.RecipeFill;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI plugin: custom crushing category, machine process categories and info pages.
 * Only loaded by JEI when JEI is installed; JEI is an optional dependency.
 */
@JeiPlugin
public final class AdAstraJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = AdAstraDyson.id("jei");
    private static IJeiRuntime runtime;

    public static final RecipeType<CrushingRecipe> CRUSHING =
            RecipeType.create(AdAstraDyson.MOD_ID, "crushing", CrushingRecipe.class);
    public static final RecipeType<CrushingRecipe> CRUSHER =
            RecipeType.create(AdAstraDyson.MOD_ID, "crusher", CrushingRecipe.class);
    public static final RecipeType<MachineProcess> FRAME_CUTTER =
            RecipeType.create(AdAstraDyson.MOD_ID, "frame_cutter", MachineProcess.class);
    public static final RecipeType<MachineProcess> LAVA_FURNACE =
            RecipeType.create(AdAstraDyson.MOD_ID, "lava_furnace", MachineProcess.class);
    public static final RecipeType<MachineProcess> FLUID_TRANSPOSER =
            RecipeType.create(AdAstraDyson.MOD_ID, "fluid_transposer", MachineProcess.class);
    public static final RecipeType<MachineProcess> ELECTROLYZER =
            RecipeType.create(AdAstraDyson.MOD_ID, "electrolyzer", MachineProcess.class);
    public static final RecipeType<MachineProcess> FRAME_ASSEMBLER =
            RecipeType.create(AdAstraDyson.MOD_ID, "frame_assembler", MachineProcess.class);
    public static final RecipeType<MachineProcess> SAIL_ASSEMBLER =
            RecipeType.create(AdAstraDyson.MOD_ID, "sail_assembler", MachineProcess.class);
    public static final RecipeType<MachineProcess> FUEL_TOWER =
            RecipeType.create(AdAstraDyson.MOD_ID, "fuel_tower", MachineProcess.class);
    public static final RecipeType<MachineProcess> ASSEMBLY_TABLE =
            RecipeType.create(AdAstraDyson.MOD_ID, "assembly_table", MachineProcess.class);
    public static final RecipeType<MachineProcess> DECONSTRUCTOR =
            RecipeType.create(AdAstraDyson.MOD_ID, "deconstructor", MachineProcess.class);
    public static final RecipeType<IntegrationContent.StructureRecipe> MULTIBLOCK_STRUCTURE =
            RecipeType.create(AdAstraDyson.MOD_ID, "multiblock_structure", IntegrationContent.StructureRecipe.class);

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime jeiRuntime) {
        runtime = jeiRuntime;
    }

    @Override
    public void onRuntimeUnavailable() {
        runtime = null;
    }

    /**
     * Opens JEI's recipe screen showing the recipes a multiblock structure makes (called when the
     * player clicks the progress bar in the controller GUI). Returns false when JEI is not ready
     * or the structure has no item/fluid recipes.
     */
    public static boolean openStructureRecipes(MultiblockType type) {
        if (runtime == null || type == null) {
            return false;
        }
        RecipeType<?> recipeType = switch (type.kind) {
            case FRAME_ASSEMBLER -> FRAME_ASSEMBLER;
            case SAIL_ASSEMBLER -> SAIL_ASSEMBLER;
            case FUEL_TOWER -> FUEL_TOWER;
            case ASSEMBLY_TABLE -> ASSEMBLY_TABLE;
            case DECONSTRUCTOR -> DECONSTRUCTOR;
            default -> null;
        };
        if (recipeType == null) {
            return false;
        }
        runtime.getRecipesGui().showTypes(List.of(recipeType));
        return true;
    }

    /**
     * Opens JEI's recipe screen showing the recipes a single-block machine produces (called when
     * the player clicks the progress bar in the machine GUI). Returns false when JEI is not ready.
     */
    public static boolean openMachineRecipes(MachineBlock.Kind kind) {
        if (runtime == null || kind == null) {
            return false;
        }
        RecipeType<?> recipeType = switch (kind) {
            case FRAME_CUTTER -> FRAME_CUTTER;
            case LAVA_FURNACE -> LAVA_FURNACE;
            case FLUID_TRANSPOSER -> FLUID_TRANSPOSER;
            case ELECTROLYZER -> ELECTROLYZER;
            case CRUSHER -> CRUSHER;
        };
        runtime.getRecipesGui().showTypes(List.of(recipeType));
        return true;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new JeiCategories.CrushingCategory(gui),
                new JeiCategories.CrusherCategory(gui),
                new JeiCategories.ProcessCategory(FRAME_CUTTER, "frame_cutter", ModRegistry.FRAME_CUTTING_MACHINE.get(),
                        IntegrationContent.frameCutterRecipes(), gui),
                new JeiCategories.ProcessCategory(LAVA_FURNACE, "lava_furnace", ModRegistry.LAVA_FURNACE.get(),
                        IntegrationContent.lavaFurnaceRecipes(), gui),
                new JeiCategories.ProcessCategory(FLUID_TRANSPOSER, "fluid_transposer", ModRegistry.FLUID_TRANSPOSER.get(),
                        IntegrationContent.fluidTransposerRecipes(), gui),
                new JeiCategories.ProcessCategory(ELECTROLYZER, "electrolyzer", ModRegistry.ELECTROLYZER.get(),
                        IntegrationContent.electrolyzerRecipes(), gui),
                new JeiCategories.ProcessCategory(FRAME_ASSEMBLER, "frame_assembler",
                        ModRegistry.ORBITAL_FRAME_ASSEMBLER_CONTROLLER.get(),
                        IntegrationContent.frameAssemblerRecipes(), gui),
                new JeiCategories.ProcessCategory(SAIL_ASSEMBLER, "sail_assembler",
                        ModRegistry.SOLAR_SAIL_ASSEMBLER_CONTROLLER.get(),
                        IntegrationContent.sailAssemblerRecipes(), gui),
                new JeiCategories.ProcessCategory(FUEL_TOWER, "fuel_tower",
                        ModRegistry.ORBITAL_FUEL_SYNTHESIS_TOWER_CONTROLLER.get(),
                        IntegrationContent.fuelTowerRecipes(), gui),
                new JeiCategories.ProcessCategory(ASSEMBLY_TABLE, "assembly_table",
                        ModRegistry.ADVANCED_ENGINEER_ASSEMBLY_STATION_CONTROLLER.get(),
                        IntegrationContent.assemblyTableRecipes(), gui),
                new JeiCategories.ProcessCategory(DECONSTRUCTOR, "deconstructor",
                        ModRegistry.DYSON_MODULE_DECONSTRUCTOR_CONTROLLER.get(),
                        IntegrationContent.deconstructorRecipes(), gui),
                new JeiCategories.StructureCategory(gui));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        registration.addRecipes(CRUSHING, crushingRecipes());
        registration.addRecipes(CRUSHER, crushingRecipes());
        registration.addRecipes(FRAME_CUTTER, IntegrationContent.frameCutterRecipes());
        registration.addRecipes(LAVA_FURNACE, IntegrationContent.lavaFurnaceRecipes());
        registration.addRecipes(FLUID_TRANSPOSER, IntegrationContent.fluidTransposerRecipes());
        registration.addRecipes(ELECTROLYZER, IntegrationContent.electrolyzerRecipes());
        registration.addRecipes(FRAME_ASSEMBLER, IntegrationContent.frameAssemblerRecipes());
        registration.addRecipes(SAIL_ASSEMBLER, IntegrationContent.sailAssemblerRecipes());
        registration.addRecipes(FUEL_TOWER, IntegrationContent.fuelTowerRecipes());
        registration.addRecipes(ASSEMBLY_TABLE, IntegrationContent.assemblyTableRecipes());
        registration.addRecipes(DECONSTRUCTOR, IntegrationContent.deconstructorRecipes());
        registration.addRecipes(MULTIBLOCK_STRUCTURE, IntegrationContent.structureRecipes());
        for (IntegrationContent.InfoEntry entry : IntegrationContent.infoEntries()) {
            List<Component> info = IntegrationContent.infoComponents(entry);
            registration.addIngredientInfo(entry.item(), info.toArray(Component[]::new));
        }
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(CRUSHING, ModRegistry.CRUSHER_HAMMER.get());
        registration.addRecipeCatalysts(CRUSHER, ModRegistry.CRUSHER.get());
        registration.addRecipeCatalysts(FRAME_CUTTER, ModRegistry.FRAME_CUTTING_MACHINE.get());
        registration.addRecipeCatalysts(LAVA_FURNACE, ModRegistry.LAVA_FURNACE.get());
        registration.addRecipeCatalysts(FLUID_TRANSPOSER, ModRegistry.FLUID_TRANSPOSER.get());
        registration.addRecipeCatalysts(ELECTROLYZER, ModRegistry.ELECTROLYZER.get());
        registration.addRecipeCatalysts(FRAME_ASSEMBLER, ModRegistry.ORBITAL_FRAME_ASSEMBLER_CONTROLLER.get());
        registration.addRecipeCatalysts(SAIL_ASSEMBLER, ModRegistry.SOLAR_SAIL_ASSEMBLER_CONTROLLER.get());
        registration.addRecipeCatalysts(FUEL_TOWER, ModRegistry.ORBITAL_FUEL_SYNTHESIS_TOWER_CONTROLLER.get());
        registration.addRecipeCatalysts(ASSEMBLY_TABLE, ModRegistry.ADVANCED_ENGINEER_ASSEMBLY_STATION_CONTROLLER.get());
        registration.addRecipeCatalysts(DECONSTRUCTOR, ModRegistry.DYSON_MODULE_DECONSTRUCTOR_CONTROLLER.get());
        for (IntegrationContent.StructureRecipe recipe : IntegrationContent.structureRecipes()) {
            registration.addRecipeCatalyst(recipe.controller(), MULTIBLOCK_STRUCTURE);
        }
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        // Drag-and-drop fill: drag an item from a JEI recipe onto the machine input slot / hatch slots.
        registration.addGhostIngredientHandler(MachineScreen.class, new JeiGhostFillHandlers.MachineGhostHandler());
        registration.addGhostIngredientHandler(HatchScreen.class, new JeiGhostFillHandlers.HatchGhostHandler());
        // The launch pad / station receiver screens draw a side information box beside the panel;
        // report it as a JEI exclusion area so JEI's ingredient list moves aside instead of overlapping.
        registration.addGuiContainerHandler(ControllerScreen.class, new IGuiContainerHandler<ControllerScreen>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(ControllerScreen screen) {
                Rect2i area = screen.infoPanelArea();
                return area == null ? List.of() : List.of(area);
            }
        });
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        IRecipeTransferHandlerHelper helper = registration.getTransferHelper();
        registration.addRecipeTransferHandler(new JeiTransferHandlers.MachineTransferHandler(helper, FRAME_CUTTER,
                MachineBlock.Kind.FRAME_CUTTER, RecipeFill.FRAME_CUTTER), FRAME_CUTTER);
        registration.addRecipeTransferHandler(new JeiTransferHandlers.MachineTransferHandler(helper, LAVA_FURNACE,
                MachineBlock.Kind.LAVA_FURNACE, RecipeFill.LAVA_FURNACE), LAVA_FURNACE);
        registration.addRecipeTransferHandler(new JeiTransferHandlers.MachineTransferHandler(helper, FLUID_TRANSPOSER,
                MachineBlock.Kind.FLUID_TRANSPOSER, RecipeFill.FLUID_TRANSPOSER), FLUID_TRANSPOSER);
        registration.addRecipeTransferHandler(new JeiTransferHandlers.MachineTransferHandler(helper, ELECTROLYZER,
                MachineBlock.Kind.ELECTROLYZER, RecipeFill.ELECTROLYZER), ELECTROLYZER);
        registration.addRecipeTransferHandler(new JeiTransferHandlers.HatchTransferHandler(helper, FRAME_ASSEMBLER,
                RecipeFill.FRAME_ASSEMBLER), FRAME_ASSEMBLER);
        registration.addRecipeTransferHandler(new JeiTransferHandlers.HatchTransferHandler(helper, SAIL_ASSEMBLER,
                RecipeFill.SAIL_ASSEMBLER), SAIL_ASSEMBLER);
        registration.addRecipeTransferHandler(new JeiTransferHandlers.CrusherTransferHandler(helper), CRUSHER);
    }

    private static List<CrushingRecipe> crushingRecipes() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return List.of();
        }
        List<CrushingRecipe> list = new ArrayList<>();
        for (RecipeHolder<CraftingRecipe> holder : RecipeFill.sortedCrushingHolders(mc.level.getRecipeManager())) {
            if (holder.value() instanceof CrushingRecipe crushing) {
                list.add(crushing);
            }
        }
        return list;
    }

}
