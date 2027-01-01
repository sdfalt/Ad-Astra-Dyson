package com.adastra.dyson.compat.emi;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.blockentity.HatchBlockEntity;
import com.adastra.dyson.client.ControllerScreen;
import com.adastra.dyson.client.HatchScreen;
import com.adastra.dyson.client.MachineScreen;
import com.adastra.dyson.compat.IntegrationContent;
import com.adastra.dyson.compat.ProcessLayout;
import com.adastra.dyson.menu.HatchMenu;
import com.adastra.dyson.menu.MachineMenu;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.network.ModNetwork;
import com.adastra.dyson.network.RecipeFillPayload;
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
import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiInfoRecipe;
import dev.emi.emi.api.recipe.EmiPlayerInventory;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import dev.emi.emi.api.widget.Bounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import org.jetbrains.annotations.Nullable;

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
                registry.addRecipe(new ProcessEmiRecipe(CRUSHING,
                        AdAstraDyson.id("emi/crushing/" + index),
                        "crushing", index, null, List.of(),
                        List.of(EmiIngredient.of(crushing.ingredient()),
                                EmiStack.of(ModRegistry.CRUSHER_HAMMER.get())),
                        List.of(),
                        List.of(EmiStack.of(crushing.result())),
                        List.of(), 0, 0));
                // Crusher machine page (FE powered, same recipes, no hammer).
                registry.addRecipe(new ProcessEmiRecipe(CRUSHER,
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
            registry.addRecipe(new StructureEmiRecipe(recipe));
        }

        for (IntegrationContent.InfoEntry entry : IntegrationContent.infoEntries()) {
            String path = BuiltInRegistries.ITEM.getKey(entry.item().asItem()).getPath();
            registry.addRecipe(new EmiInfoRecipe(
                    List.of(EmiStack.of(entry.item())),
                    IntegrationContent.infoComponents(entry),
                    AdAstraDyson.id("emi/info/" + path)));
        }

        registry.addRecipeHandler(ModMenus.MACHINE.get(), new MachineFillHandler());
        registry.addRecipeHandler(ModMenus.HATCH.get(), new HatchFillHandler());
        registry.addDragDropHandler(MachineScreen.class, new MachineDragDropHandler());
        registry.addDragDropHandler(HatchScreen.class, new HatchDragDropHandler());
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

    @Nullable
    private static ItemStack itemStackOf(EmiIngredient ingredient) {
        for (EmiStack stack : ingredient.getEmiStacks()) {
            ItemStack item = stack.getItemStack();
            if (item != null && !item.isEmpty()) {
                return item;
            }
        }
        return null;
    }

    private static void dropInto(BlockPos pos, Slot slot, EmiIngredient ingredient) {
        ItemStack stack = itemStackOf(ingredient);
        if (stack == null || !slot.mayPlace(stack)) {
            return;
        }
        RecipeFill.requestDragged(pos, stack);
    }

    /** EMI drag-and-drop fill onto a single-block machine's input slot. */
    private static final class MachineDragDropHandler extends EmiDragDropHandler.BoundsBased<MachineScreen> {
        MachineDragDropHandler() {
            super(screen -> {
                Map<Bounds, Consumer<EmiIngredient>> map = new LinkedHashMap<>();
                MachineMenu menu = screen.getMenu();
                Slot slot = menu.getSlot(0);
                map.put(new Bounds(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16),
                        ingredient -> dropInto(menu.pos(), slot, ingredient));
                return map;
            });
        }
    }

    /** EMI drag-and-drop fill onto the item slots of a fillable item hatch. */
    private static final class HatchDragDropHandler extends EmiDragDropHandler.BoundsBased<HatchScreen> {
        HatchDragDropHandler() {
            super(screen -> {
                Map<Bounds, Consumer<EmiIngredient>> map = new LinkedHashMap<>();
                HatchMenu menu = screen.getMenu();
                if (!RecipeFill.isFillableHatch(menu.kind())) {
                    return map;
                }
                for (int i = 0; i < HatchBlockEntity.ITEM_SLOTS && i < menu.slots.size(); i++) {
                    Slot slot = menu.getSlot(i);
                    map.put(new Bounds(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16),
                            ingredient -> dropInto(menu.pos(), slot, ingredient));
                }
                return map;
            });
        }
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
            registry.addRecipe(new ProcessEmiRecipe(category,
                    AdAstraDyson.id("emi/" + id + "/" + index),
                    id, index, null, itemStacks, itemInputs, fluidInputs, itemOutputs, fluidOutputs,
                    process.ticks(), process.energyPerTick()));
            index++;
        }
    }

    /** Multiblock structure page: all required blocks (with counts) on the left, controller on the right. */
    private static final class StructureEmiRecipe extends BasicEmiRecipe {
        private final IntegrationContent.StructureRecipe recipe;

        StructureEmiRecipe(IntegrationContent.StructureRecipe recipe) {
            super(MULTIBLOCK_STRUCTURE,
                    AdAstraDyson.id("emi/structure/" + recipe.type().name().toLowerCase(Locale.ROOT)),
                    176, 96);
            this.recipe = recipe;
            List<EmiIngredient> inputs = new ArrayList<>();
            for (ItemStack stack : recipe.materials()) {
                inputs.add(EmiStack.of(stack));
            }
            this.inputs = inputs;
            this.outputs = List.of(EmiStack.of(recipe.controller()));
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int index = 0;
            for (ItemStack stack : recipe.materials()) {
                int col = index % 6;
                int row = index / 6;
                widgets.addSlot(EmiStack.of(stack), 4 + col * 20, 4 + row * 20);
                index++;
            }
            widgets.addTexture(EmiTexture.EMPTY_ARROW, 128, 5);
            widgets.addSlot(EmiStack.of(recipe.controller()), 152, 4);
            widgets.addText(Component.literal(recipe.type().sizeText()), 4, 50, 0x404040, false);
            widgets.addText(Component.translatable("jei.ad_astra_dyson.structure.total_short",
                    IntegrationContent.structureBlockCount(recipe.type())), 4, 62, 0x404040, false);
        }
    }

    /** Item/fluid process layout: inputs left, arrow, outputs right (same grid as JEI). */
    static final class ProcessEmiRecipe extends BasicEmiRecipe {
        private final String recipeId;
        private final int recipeIndex;
        @Nullable
        private final Ingredient crushingIngredient;
        private final List<ItemStack> itemInputStacks;
        private final List<EmiIngredient> itemInputs;
        private final List<EmiIngredient> fluidInputs;
        private final List<EmiStack> itemOutputs;
        private final List<EmiStack> fluidOutputs;
        private final int arrowX;
        private final int outX;
        private final int ticks;
        private final int energyPerTick;

        ProcessEmiRecipe(EmiRecipeCategory category, ResourceLocation id, String recipeId, int recipeIndex,
                         @Nullable Ingredient crushingIngredient, List<ItemStack> itemInputStacks,
                         List<EmiIngredient> itemInputs, List<EmiIngredient> fluidInputs,
                         List<EmiStack> itemOutputs, List<EmiStack> fluidOutputs,
                         int ticks, int energyPerTick) {
            super(category, id, ProcessLayout.of(itemInputs.size(), fluidInputs.size(), itemOutputs.size(),
                    fluidOutputs.size()).width(), ProcessLayout.height(ticks));
            this.recipeId = recipeId;
            this.recipeIndex = recipeIndex;
            this.crushingIngredient = crushingIngredient;
            this.itemInputStacks = List.copyOf(itemInputStacks);
            this.itemInputs = itemInputs;
            this.fluidInputs = fluidInputs;
            this.itemOutputs = itemOutputs;
            this.fluidOutputs = fluidOutputs;
            this.ticks = ticks;
            this.energyPerTick = energyPerTick;
            ProcessLayout.Box box = ProcessLayout.of(itemInputs.size(), fluidInputs.size(),
                    itemOutputs.size(), fluidOutputs.size());
            this.arrowX = box.arrowX();
            this.outX = box.outX();
            List<EmiIngredient> ins = new ArrayList<>(itemInputs);
            ins.addAll(fluidInputs);
            this.inputs = ins;
            List<EmiStack> outs = new ArrayList<>(itemOutputs);
            outs.addAll(fluidOutputs);
            this.outputs = outs;
        }

        String recipeId() {
            return recipeId;
        }

        int recipeIndex() {
            return recipeIndex;
        }

        List<ItemStack> itemInputStacks() {
            return itemInputStacks;
        }

        @Nullable
        Ingredient crushingIngredient() {
            return crushingIngredient;
        }

        @Override
        public void addWidgets(WidgetHolder widgets) {
            int x = ProcessLayout.PAD;
            for (EmiIngredient input : itemInputs) {
                widgets.addSlot(input, x, ProcessLayout.ITEM_ROW_Y);
                x += ProcessLayout.SLOT;
            }
            x = ProcessLayout.PAD;
            for (EmiIngredient input : fluidInputs) {
                widgets.addTank(input, x, ProcessLayout.FLUID_ROW_Y, 16, 16, (int) Math.max(1L, input.getAmount()));
                x += ProcessLayout.SLOT;
            }
            widgets.addTexture(EmiTexture.EMPTY_ARROW, arrowX, ProcessLayout.ARROW_Y);
            x = outX;
            for (EmiStack output : itemOutputs) {
                widgets.addSlot(output, x, ProcessLayout.ITEM_ROW_Y);
                x += ProcessLayout.SLOT;
            }
            x = outX;
            for (EmiStack output : fluidOutputs) {
                widgets.addTank(output, x, ProcessLayout.FLUID_ROW_Y, 16, 16, (int) Math.max(1L, output.getAmount()));
                x += ProcessLayout.SLOT;
            }
            if (ticks > 0) {
                widgets.addText(ProcessLayout.statsText(ticks, energyPerTick), ProcessLayout.PAD,
                        ProcessLayout.STATS_Y, 0x404040, false);
            }
        }
    }

    private static List<ClientTooltipComponent> tooltip(String key, Object... args) {
        return List.of(ClientTooltipComponent.create(Component.translatable(key, args).getVisualOrderText()));
    }

    private static boolean hasMachineInputs(ProcessEmiRecipe recipe) {
        return !recipe.itemInputStacks().isEmpty() || recipe.crushingIngredient() != null;
    }

    private static boolean canSupply(Player player, ProcessEmiRecipe process) {
        if (process.crushingIngredient() != null) {
            return RecipeFill.canSupply(player, process.crushingIngredient());
        }
        return RecipeFill.availableSets(player, process.itemInputStacks()) > 0;
    }

    private static String missingName(Player player, ProcessEmiRecipe process) {
        if (process.crushingIngredient() != null) {
            return RecipeFill.ingredientName(process.crushingIngredient());
        }
        return RecipeFill.missingName(player, process.itemInputStacks());
    }

    /** EMI fill button into a single-block machine's input slot. */
    static final class MachineFillHandler implements EmiRecipeHandler<MachineMenu> {
        @Override
        public EmiPlayerInventory getInventory(AbstractContainerScreen<MachineMenu> screen) {
            Player player = Minecraft.getInstance().player;
            return player == null ? new EmiPlayerInventory(List.of()) : new EmiPlayerInventory(player);
        }

        @Override
        public boolean supportsRecipe(EmiRecipe recipe) {
            if (!(recipe instanceof ProcessEmiRecipe process)) {
                return false;
            }
            return RecipeFill.machineKind(process.recipeId()) != null && hasMachineInputs(process);
        }

        @Override
        public boolean canCraft(EmiRecipe recipe, EmiCraftContext<MachineMenu> context) {
            if (!(recipe instanceof ProcessEmiRecipe process)) {
                return false;
            }
            MachineBlock.Kind kind = RecipeFill.machineKind(process.recipeId());
            if (kind == null || !hasMachineInputs(process)
                    || context.getScreenHandler().kind() != kind) {
                return false;
            }
            Player player = Minecraft.getInstance().player;
            return canSupply(player, process);
        }

        @Override
        public boolean craft(EmiRecipe recipe, EmiCraftContext<MachineMenu> context) {
            if (!canCraft(recipe, context)) {
                return false;
            }
            ProcessEmiRecipe process = (ProcessEmiRecipe) recipe;
            ModNetwork.sendToServer(new RecipeFillPayload(process.recipeId(),
                    context.getScreenHandler().pos(), process.recipeIndex(), Screen.hasShiftDown()));
            return true;
        }

        @Override
        public List<ClientTooltipComponent> getTooltip(EmiRecipe recipe, EmiCraftContext<MachineMenu> context) {
            if (!(recipe instanceof ProcessEmiRecipe process)) {
                return List.of();
            }
            MachineBlock.Kind kind = RecipeFill.machineKind(process.recipeId());
            if (kind == null || !hasMachineInputs(process)) {
                return List.of();
            }
            if (context.getScreenHandler().kind() != kind) {
                return tooltip("gui.ad_astra_dyson.fill.wrong_machine");
            }
            Player player = Minecraft.getInstance().player;
            if (!canSupply(player, process)) {
                return tooltip("gui.ad_astra_dyson.fill.missing", missingName(player, process));
            }
            return List.of();
        }
    }

    /** EMI fill button into the item input hatch / orbital docking port of an assembler structure. */
    static final class HatchFillHandler implements EmiRecipeHandler<HatchMenu> {
        @Override
        public EmiPlayerInventory getInventory(AbstractContainerScreen<HatchMenu> screen) {
            Player player = Minecraft.getInstance().player;
            return player == null ? new EmiPlayerInventory(List.of()) : new EmiPlayerInventory(player);
        }

        @Override
        public boolean supportsRecipe(EmiRecipe recipe) {
            if (!(recipe instanceof ProcessEmiRecipe process)) {
                return false;
            }
            return RecipeFill.isHatchRecipe(process.recipeId()) && hasMachineInputs(process);
        }

        @Override
        public boolean canCraft(EmiRecipe recipe, EmiCraftContext<HatchMenu> context) {
            if (!(recipe instanceof ProcessEmiRecipe process)) {
                return false;
            }
            if (!RecipeFill.isHatchRecipe(process.recipeId()) || !hasMachineInputs(process)
                    || !RecipeFill.isFillableHatch(context.getScreenHandler().kind())) {
                return false;
            }
            Player player = Minecraft.getInstance().player;
            return RecipeFill.availableSets(player, process.itemInputStacks()) > 0;
        }

        @Override
        public boolean craft(EmiRecipe recipe, EmiCraftContext<HatchMenu> context) {
            if (!canCraft(recipe, context)) {
                return false;
            }
            ProcessEmiRecipe process = (ProcessEmiRecipe) recipe;
            ModNetwork.sendToServer(new RecipeFillPayload(process.recipeId(),
                    context.getScreenHandler().pos(), process.recipeIndex(), Screen.hasShiftDown()));
            return true;
        }

        @Override
        public List<ClientTooltipComponent> getTooltip(EmiRecipe recipe, EmiCraftContext<HatchMenu> context) {
            if (!(recipe instanceof ProcessEmiRecipe process)) {
                return List.of();
            }
            if (!RecipeFill.isHatchRecipe(process.recipeId()) || !hasMachineInputs(process)) {
                return List.of();
            }
            if (!RecipeFill.isFillableHatch(context.getScreenHandler().kind())) {
                return tooltip("gui.ad_astra_dyson.fill.wrong_hatch");
            }
            Player player = Minecraft.getInstance().player;
            if (RecipeFill.availableSets(player, process.itemInputStacks()) <= 0) {
                return tooltip("gui.ad_astra_dyson.fill.missing",
                        RecipeFill.missingName(player, process.itemInputStacks()));
            }
            return List.of();
        }
    }
}
