package com.adastra.dyson.compat.jei;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.client.HatchScreen;
import com.adastra.dyson.client.MachineScreen;
import com.adastra.dyson.compat.IntegrationContent;
import com.adastra.dyson.menu.HatchMenu;
import com.adastra.dyson.menu.MachineMenu;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.network.ModNetwork;
import com.adastra.dyson.network.RecipeFillPayload;
import com.adastra.dyson.recipe.CrushingRecipe;
import com.adastra.dyson.registry.ModMenus;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.RecipeFill;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferContext;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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
    public static final RecipeType<IntegrationContent.MachineProcess> FRAME_CUTTER =
            RecipeType.create(AdAstraDyson.MOD_ID, "frame_cutter", IntegrationContent.MachineProcess.class);
    public static final RecipeType<IntegrationContent.MachineProcess> LAVA_FURNACE =
            RecipeType.create(AdAstraDyson.MOD_ID, "lava_furnace", IntegrationContent.MachineProcess.class);
    public static final RecipeType<IntegrationContent.MachineProcess> FLUID_TRANSPOSER =
            RecipeType.create(AdAstraDyson.MOD_ID, "fluid_transposer", IntegrationContent.MachineProcess.class);
    public static final RecipeType<IntegrationContent.MachineProcess> ELECTROLYZER =
            RecipeType.create(AdAstraDyson.MOD_ID, "electrolyzer", IntegrationContent.MachineProcess.class);
    public static final RecipeType<IntegrationContent.MachineProcess> FRAME_ASSEMBLER =
            RecipeType.create(AdAstraDyson.MOD_ID, "frame_assembler", IntegrationContent.MachineProcess.class);
    public static final RecipeType<IntegrationContent.MachineProcess> SAIL_ASSEMBLER =
            RecipeType.create(AdAstraDyson.MOD_ID, "sail_assembler", IntegrationContent.MachineProcess.class);
    public static final RecipeType<IntegrationContent.MachineProcess> FUEL_TOWER =
            RecipeType.create(AdAstraDyson.MOD_ID, "fuel_tower", IntegrationContent.MachineProcess.class);
    public static final RecipeType<IntegrationContent.MachineProcess> ASSEMBLY_TABLE =
            RecipeType.create(AdAstraDyson.MOD_ID, "assembly_table", IntegrationContent.MachineProcess.class);
    public static final RecipeType<IntegrationContent.MachineProcess> DECONSTRUCTOR =
            RecipeType.create(AdAstraDyson.MOD_ID, "deconstructor", IntegrationContent.MachineProcess.class);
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
                new CrushingCategory(gui),
                new CrusherCategory(gui),
                new ProcessCategory(FRAME_CUTTER, "frame_cutter", ModRegistry.FRAME_CUTTING_MACHINE.get(),
                        IntegrationContent.frameCutterRecipes(), gui),
                new ProcessCategory(LAVA_FURNACE, "lava_furnace", ModRegistry.LAVA_FURNACE.get(),
                        IntegrationContent.lavaFurnaceRecipes(), gui),
                new ProcessCategory(FLUID_TRANSPOSER, "fluid_transposer", ModRegistry.FLUID_TRANSPOSER.get(),
                        IntegrationContent.fluidTransposerRecipes(), gui),
                new ProcessCategory(ELECTROLYZER, "electrolyzer", ModRegistry.ELECTROLYZER.get(),
                        IntegrationContent.electrolyzerRecipes(), gui),
                new ProcessCategory(FRAME_ASSEMBLER, "frame_assembler",
                        ModRegistry.ORBITAL_FRAME_ASSEMBLER_CONTROLLER.get(),
                        IntegrationContent.frameAssemblerRecipes(), gui),
                new ProcessCategory(SAIL_ASSEMBLER, "sail_assembler",
                        ModRegistry.SOLAR_SAIL_ASSEMBLER_CONTROLLER.get(),
                        IntegrationContent.sailAssemblerRecipes(), gui),
                new ProcessCategory(FUEL_TOWER, "fuel_tower",
                        ModRegistry.ORBITAL_FUEL_SYNTHESIS_TOWER_CONTROLLER.get(),
                        IntegrationContent.fuelTowerRecipes(), gui),
                new ProcessCategory(ASSEMBLY_TABLE, "assembly_table",
                        ModRegistry.ADVANCED_ENGINEER_ASSEMBLY_STATION_CONTROLLER.get(),
                        IntegrationContent.assemblyTableRecipes(), gui),
                new ProcessCategory(DECONSTRUCTOR, "deconstructor",
                        ModRegistry.DYSON_MODULE_DECONSTRUCTOR_CONTROLLER.get(),
                        IntegrationContent.deconstructorRecipes(), gui),
                new StructureCategory(gui));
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
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        IRecipeTransferHandlerHelper helper = registration.getTransferHelper();
        registration.addRecipeTransferHandler(new MachineTransferHandler(helper, FRAME_CUTTER,
                MachineBlock.Kind.FRAME_CUTTER, RecipeFill.FRAME_CUTTER), FRAME_CUTTER);
        registration.addRecipeTransferHandler(new MachineTransferHandler(helper, LAVA_FURNACE,
                MachineBlock.Kind.LAVA_FURNACE, RecipeFill.LAVA_FURNACE), LAVA_FURNACE);
        registration.addRecipeTransferHandler(new MachineTransferHandler(helper, FLUID_TRANSPOSER,
                MachineBlock.Kind.FLUID_TRANSPOSER, RecipeFill.FLUID_TRANSPOSER), FLUID_TRANSPOSER);
        registration.addRecipeTransferHandler(new MachineTransferHandler(helper, ELECTROLYZER,
                MachineBlock.Kind.ELECTROLYZER, RecipeFill.ELECTROLYZER), ELECTROLYZER);
        registration.addRecipeTransferHandler(new HatchTransferHandler(helper, FRAME_ASSEMBLER,
                RecipeFill.FRAME_ASSEMBLER), FRAME_ASSEMBLER);
        registration.addRecipeTransferHandler(new HatchTransferHandler(helper, SAIL_ASSEMBLER,
                RecipeFill.SAIL_ASSEMBLER), SAIL_ASSEMBLER);
        registration.addRecipeTransferHandler(new CrusherTransferHandler(helper), CRUSHER);
    }

    /** JEI "+" transfer into the crusher machine's input slot (crusher recipes are data-driven). */
    private static final class CrusherTransferHandler
            implements IRecipeTransferHandler<MachineMenu, CrushingRecipe> {
        private final IRecipeTransferHandlerHelper helper;

        CrusherTransferHandler(IRecipeTransferHandlerHelper helper) {
            this.helper = helper;
        }

        @Override
        public Class<? extends MachineMenu> getContainerClass() {
            return MachineMenu.class;
        }

        @Override
        public Optional<MenuType<MachineMenu>> getMenuType() {
            return Optional.of(ModMenus.MACHINE.get());
        }

        @Override
        public RecipeType<CrushingRecipe> getRecipeType() {
            return CRUSHER;
        }

        @Override
        @SuppressWarnings("removal")
        public IRecipeTransferError transferRecipe(MachineMenu menu, CrushingRecipe recipe,
                                                   IRecipeSlotsView recipeSlots, Player player,
                                                   boolean maxTransfer, boolean doTransfer) {
            return handle(menu, recipe, player, maxTransfer, doTransfer);
        }

        @Override
        public IRecipeTransferError transferRecipe(
                IRecipeTransferContext<CrushingRecipe, MachineMenu> context, boolean doTransfer) {
            return handle(context.getContainer(), context.getRecipe(), context.getPlayer(),
                    context.isMaxTransfer(), doTransfer);
        }

        private IRecipeTransferError handle(MachineMenu menu, CrushingRecipe recipe, Player player,
                                            boolean maxTransfer, boolean doTransfer) {
            if (menu.kind() != MachineBlock.Kind.CRUSHER) {
                return helper.createUserErrorWithTooltip(
                        Component.translatable("gui.ad_astra_dyson.fill.wrong_machine"));
            }
            ItemStack existing = menu.getSlot(0).getItem();
            if (!existing.isEmpty() && !recipe.ingredient().test(existing)) {
                return helper.createUserErrorWithTooltip(
                        Component.translatable("gui.ad_astra_dyson.fill.slot_occupied"));
            }
            if (!RecipeFill.canSupply(player, recipe.ingredient())) {
                return helper.createUserErrorWithTooltip(Component.translatable(
                        "gui.ad_astra_dyson.fill.missing", RecipeFill.ingredientName(recipe.ingredient())));
            }
            if (doTransfer) {
                int index = RecipeFill.crushingIndex(player.level(), recipe);
                if (index < 0) {
                    return helper.createInternalError();
                }
                ModNetwork.sendToServer(new RecipeFillPayload(RecipeFill.CRUSHER, menu.pos(), index, maxTransfer));
            }
            return null;
        }
    }

    /** JEI "+" transfer into a single-block machine's input slot. */
    private static final class MachineTransferHandler
            implements IRecipeTransferHandler<MachineMenu, IntegrationContent.MachineProcess> {
        private final IRecipeTransferHandlerHelper helper;
        private final RecipeType<IntegrationContent.MachineProcess> recipeType;
        private final MachineBlock.Kind kind;
        private final String recipeId;

        MachineTransferHandler(IRecipeTransferHandlerHelper helper,
                               RecipeType<IntegrationContent.MachineProcess> recipeType,
                               MachineBlock.Kind kind, String recipeId) {
            this.helper = helper;
            this.recipeType = recipeType;
            this.kind = kind;
            this.recipeId = recipeId;
        }

        @Override
        public Class<? extends MachineMenu> getContainerClass() {
            return MachineMenu.class;
        }

        @Override
        public Optional<MenuType<MachineMenu>> getMenuType() {
            return Optional.of(ModMenus.MACHINE.get());
        }

        @Override
        public RecipeType<IntegrationContent.MachineProcess> getRecipeType() {
            return recipeType;
        }

        @Override
        @SuppressWarnings("removal")
        public IRecipeTransferError transferRecipe(MachineMenu menu, IntegrationContent.MachineProcess recipe,
                                                   IRecipeSlotsView recipeSlots, Player player,
                                                   boolean maxTransfer, boolean doTransfer) {
            return handle(menu, recipe, player, maxTransfer, doTransfer);
        }

        @Override
        public IRecipeTransferError transferRecipe(
                IRecipeTransferContext<IntegrationContent.MachineProcess, MachineMenu> context, boolean doTransfer) {
            return handle(context.getContainer(), context.getRecipe(), context.getPlayer(),
                    context.isMaxTransfer(), doTransfer);
        }

        private IRecipeTransferError handle(MachineMenu menu, IntegrationContent.MachineProcess recipe,
                                            Player player, boolean maxTransfer, boolean doTransfer) {
            if (menu.kind() != kind) {
                return helper.createUserErrorWithTooltip(
                        Component.translatable("gui.ad_astra_dyson.fill.wrong_machine"));
            }
            List<ItemStack> inputs = recipe.itemInputs();
            if (inputs.isEmpty()) {
                return helper.createUserErrorWithTooltip(
                        Component.translatable("gui.ad_astra_dyson.fill.no_item_input"));
            }
            ItemStack existing = menu.getSlot(0).getItem();
            if (!existing.isEmpty() && inputs.stream().noneMatch(stack -> existing.is(stack.getItem()))) {
                return helper.createUserErrorWithTooltip(
                        Component.translatable("gui.ad_astra_dyson.fill.slot_occupied"));
            }
            if (RecipeFill.availableSets(player, inputs) <= 0) {
                return helper.createUserErrorWithTooltip(Component.translatable(
                        "gui.ad_astra_dyson.fill.missing", RecipeFill.missingName(player, inputs)));
            }
            if (doTransfer) {
                int index = RecipeFill.indexOf(recipeId, recipe);
                if (index < 0) {
                    return helper.createInternalError();
                }
                ModNetwork.sendToServer(new RecipeFillPayload(recipeId, menu.pos(), index, maxTransfer));
            }
            return null;
        }
    }

    /** JEI "+" transfer into the item input hatch / orbital docking port of an assembler structure. */
    private static final class HatchTransferHandler
            implements IRecipeTransferHandler<HatchMenu, IntegrationContent.MachineProcess> {
        private final IRecipeTransferHandlerHelper helper;
        private final RecipeType<IntegrationContent.MachineProcess> recipeType;
        private final String recipeId;

        HatchTransferHandler(IRecipeTransferHandlerHelper helper,
                             RecipeType<IntegrationContent.MachineProcess> recipeType, String recipeId) {
            this.helper = helper;
            this.recipeType = recipeType;
            this.recipeId = recipeId;
        }

        @Override
        public Class<? extends HatchMenu> getContainerClass() {
            return HatchMenu.class;
        }

        @Override
        public Optional<MenuType<HatchMenu>> getMenuType() {
            return Optional.of(ModMenus.HATCH.get());
        }

        @Override
        public RecipeType<IntegrationContent.MachineProcess> getRecipeType() {
            return recipeType;
        }

        @Override
        @SuppressWarnings("removal")
        public IRecipeTransferError transferRecipe(HatchMenu menu, IntegrationContent.MachineProcess recipe,
                                                   IRecipeSlotsView recipeSlots, Player player,
                                                   boolean maxTransfer, boolean doTransfer) {
            return handle(menu, recipe, player, maxTransfer, doTransfer);
        }

        @Override
        public IRecipeTransferError transferRecipe(
                IRecipeTransferContext<IntegrationContent.MachineProcess, HatchMenu> context, boolean doTransfer) {
            return handle(context.getContainer(), context.getRecipe(), context.getPlayer(),
                    context.isMaxTransfer(), doTransfer);
        }

        private IRecipeTransferError handle(HatchMenu menu, IntegrationContent.MachineProcess recipe,
                                            Player player, boolean maxTransfer, boolean doTransfer) {
            if (!RecipeFill.isFillableHatch(menu.kind())) {
                return helper.createUserErrorWithTooltip(
                        Component.translatable("gui.ad_astra_dyson.fill.wrong_hatch"));
            }
            List<ItemStack> inputs = recipe.itemInputs();
            if (inputs.isEmpty()) {
                return helper.createUserErrorWithTooltip(
                        Component.translatable("gui.ad_astra_dyson.fill.no_item_input"));
            }
            if (RecipeFill.availableSets(player, inputs) <= 0) {
                return helper.createUserErrorWithTooltip(Component.translatable(
                        "gui.ad_astra_dyson.fill.missing", RecipeFill.missingName(player, inputs)));
            }
            if (doTransfer) {
                int index = RecipeFill.indexOf(recipeId, recipe);
                if (index < 0) {
                    return helper.createInternalError();
                }
                ModNetwork.sendToServer(new RecipeFillPayload(recipeId, menu.pos(), index, maxTransfer));
            }
            return null;
        }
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

    /** Crusher hammer + ingredient -> powder. */
    private static final class CrushingCategory extends AbstractRecipeCategory<CrushingRecipe> {
        private final IDrawable arrow;

        CrushingCategory(IGuiHelper gui) {
            super(CRUSHING, Component.translatable("jei.ad_astra_dyson.category.crushing"),
                    gui.createDrawableItemLike(ModRegistry.CRUSHER_HAMMER.get()), 110, 40);
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public void setRecipe(mezz.jei.api.gui.builder.IRecipeLayoutBuilder builder, CrushingRecipe recipe,
                              mezz.jei.api.recipe.IFocusGroup focuses) {
            builder.addInputSlot(10, 12).addIngredients(recipe.ingredient());
            builder.addInputSlot(34, 12).addItemStack(new ItemStack(ModRegistry.CRUSHER_HAMMER.get()));
            builder.addOutputSlot(84, 12).addItemStack(recipe.result());
        }

        @Override
        public void draw(CrushingRecipe recipe, IRecipeSlotsView slots, GuiGraphics guiGraphics,
                         double mouseX, double mouseY) {
            arrow.draw(guiGraphics, 56, 13);
        }
    }

    /** Draws the "time · FE/t" line of a recipe page. */
    private static void drawProcessStats(GuiGraphics guiGraphics, int ticks, int fePerTick, int x, int y) {
        if (ticks <= 0) {
            return;
        }
        Component text = fePerTick > 0
                ? Component.translatable("jei.ad_astra_dyson.process.stats",
                        IntegrationContent.secondsText(ticks), fePerTick)
                : Component.translatable("jei.ad_astra_dyson.process.stats_no_energy",
                        IntegrationContent.secondsText(ticks));
        guiGraphics.drawString(Minecraft.getInstance().font, text, x, y, 0x404040, false);
    }

    /** Crusher machine page: ingredient -> powder (no hammer, no durability). */
    private static final class CrusherCategory extends AbstractRecipeCategory<CrushingRecipe> {
        private final IDrawable arrow;

        CrusherCategory(IGuiHelper gui) {
            super(CRUSHER, Component.translatable("jei.ad_astra_dyson.category.crusher"),
                    gui.createDrawableItemLike(ModRegistry.CRUSHER.get()), 110, 46);
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public void setRecipe(mezz.jei.api.gui.builder.IRecipeLayoutBuilder builder, CrushingRecipe recipe,
                              mezz.jei.api.recipe.IFocusGroup focuses) {
            builder.addInputSlot(10, 12).addIngredients(recipe.ingredient());
            builder.addOutputSlot(84, 12).addItemStack(recipe.result());
        }

        @Override
        public void draw(CrushingRecipe recipe, IRecipeSlotsView slots, GuiGraphics guiGraphics,
                         double mouseX, double mouseY) {
            arrow.draw(guiGraphics, 56, 13);
            // 40 ticks, 20 FE/t (MachineBlockEntity.CRUSHER_TICKS / CRUSHER_ENERGY).
            drawProcessStats(guiGraphics, 40, 20, 4, 34);
        }
    }

    /** Generic machine process category: item/fluid inputs on the left, outputs on the right. */
    private static final class ProcessCategory extends AbstractRecipeCategory<IntegrationContent.MachineProcess> {
        /** Two slot rows (y 4..44) plus the time / FE-per-tick line at y 52. */
        private static final int HEIGHT = 64;
        private static final int SLOT = 20;
        private final IDrawable arrow;
        private final int arrowX;
        private final int outX;

        ProcessCategory(RecipeType<IntegrationContent.MachineProcess> type, String id, ItemLike icon,
                        List<IntegrationContent.MachineProcess> recipes, IGuiHelper gui) {
            super(type, Component.translatable("jei.ad_astra_dyson.category." + id),
                    gui.createDrawableItemLike(icon), layout(recipes)[0], HEIGHT);
            int[] bounds = layout(recipes);
            this.arrowX = bounds[1];
            this.outX = bounds[2];
            this.arrow = gui.getRecipeArrow();
        }

        /**
         * {width, arrowX, outX} sized to the widest recipe of the category (at least 3 input
         * columns and 2 output columns, so single-input categories keep the original 154 px).
         */
        private static int[] layout(List<IntegrationContent.MachineProcess> recipes) {
            int maxIn = 0;
            int maxOut = 0;
            for (IntegrationContent.MachineProcess recipe : recipes) {
                maxIn = Math.max(maxIn, Math.max(recipe.itemInputs().size(), recipe.fluidInputs().size()));
                maxOut = Math.max(maxOut, Math.max(recipe.itemOutputs().size(), recipe.fluidOutputs().size()));
            }
            int inCols = Math.max(3, maxIn);
            int outCols = Math.max(2, maxOut);
            int arrow = 4 + inCols * SLOT + 2;
            int out = arrow + 28;
            return new int[]{Math.max(154, out + outCols * SLOT + 20), arrow, out};
        }

        @Override
        public void setRecipe(mezz.jei.api.gui.builder.IRecipeLayoutBuilder builder,
                              IntegrationContent.MachineProcess recipe, mezz.jei.api.recipe.IFocusGroup focuses) {
            int x = 4;
            for (ItemStack stack : recipe.itemInputs()) {
                builder.addInputSlot(x, 4).addItemStack(stack);
                x += SLOT;
            }
            x = 4;
            for (FluidStack stack : recipe.fluidInputs()) {
                builder.addInputSlot(x, 28)
                        .addFluidStack(stack.getFluid(), stack.getAmount())
                        .setFluidRenderer(Math.max(1, stack.getAmount()), true, 16, 16);
                x += SLOT;
            }
            x = outX;
            for (ItemStack stack : recipe.itemOutputs()) {
                builder.addOutputSlot(x, 4).addItemStack(stack);
                x += SLOT;
            }
            x = outX;
            for (FluidStack stack : recipe.fluidOutputs()) {
                builder.addOutputSlot(x, 28)
                        .addFluidStack(stack.getFluid(), stack.getAmount())
                        .setFluidRenderer(Math.max(1, stack.getAmount()), true, 16, 16);
                x += SLOT;
            }
        }

        @Override
        public void draw(IntegrationContent.MachineProcess recipe, IRecipeSlotsView slots,
                         GuiGraphics guiGraphics, double mouseX, double mouseY) {
            arrow.draw(guiGraphics, arrowX, 20);
            drawProcessStats(guiGraphics, recipe.ticks(), recipe.energyPerTick(), 4, 52);
        }
    }

    /** Multiblock structure page: all required blocks (with counts) on the left, controller on the right. */
    private static final class StructureCategory extends AbstractRecipeCategory<IntegrationContent.StructureRecipe> {
        private static final int WIDTH = 176;
        private static final int HEIGHT = 96;
        private static final int COLUMNS = 6;
        private final IDrawable arrow;

        StructureCategory(IGuiHelper gui) {
            super(MULTIBLOCK_STRUCTURE, Component.translatable("jei.ad_astra_dyson.category.multiblock_structure"),
                    gui.createDrawableItemLike(ModRegistry.ORBITAL_FRAME_ASSEMBLER_CONTROLLER.get()), WIDTH, HEIGHT);
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public void setRecipe(mezz.jei.api.gui.builder.IRecipeLayoutBuilder builder,
                              IntegrationContent.StructureRecipe recipe, mezz.jei.api.recipe.IFocusGroup focuses) {
            int index = 0;
            for (ItemStack stack : recipe.materials()) {
                int col = index % COLUMNS;
                int row = index / COLUMNS;
                builder.addInputSlot(4 + col * 20, 4 + row * 20).addItemStack(stack);
                index++;
            }
            builder.addOutputSlot(152, 4).addItemStack(recipe.controller());
        }

        @Override
        public void draw(IntegrationContent.StructureRecipe recipe, IRecipeSlotsView slots,
                         GuiGraphics guiGraphics, double mouseX, double mouseY) {
            arrow.draw(guiGraphics, 128, 5);
            var font = Minecraft.getInstance().font;
            guiGraphics.drawString(font, Component.literal(recipe.type().sizeText()), 4, 50, 0x404040, false);
            guiGraphics.drawString(font, Component.translatable("jei.ad_astra_dyson.structure.total_short",
                    IntegrationContent.structureBlockCount(recipe.type())), 4, 62, 0x404040, false);
        }
    }
}
