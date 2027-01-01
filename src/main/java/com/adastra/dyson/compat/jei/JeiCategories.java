package com.adastra.dyson.compat.jei;

import com.adastra.dyson.compat.IntegrationContent;
import com.adastra.dyson.compat.ProcessLayout;
import com.adastra.dyson.recipe.CrushingRecipe;
import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.recipe.ProcessTable;
import com.adastra.dyson.registry.ModRegistry;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.AbstractRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;

/**
 * JEI recipe categories of the mod (crushing, machine processes, multiblock structures). Split out
 * of {@link AdAstraJeiPlugin} so the plugin entry point only wires registrations together.
 */
final class JeiCategories {
    private JeiCategories() {
    }

    /** Draws the "time · FE/t" line of a recipe page. */
    private static void drawProcessStats(GuiGraphics guiGraphics, int ticks, int fePerTick, int x, int y) {
        if (ticks <= 0) {
            return;
        }
        guiGraphics.drawString(Minecraft.getInstance().font, ProcessLayout.statsText(ticks, fePerTick), x, y,
                0x404040, false);
    }

    /** Crusher hammer + ingredient -> powder. */
    static final class CrushingCategory extends AbstractRecipeCategory<CrushingRecipe> {
        private final IDrawable arrow;

        CrushingCategory(IGuiHelper gui) {
            super(AdAstraJeiPlugin.CRUSHING, Component.translatable("jei.ad_astra_dyson.category.crushing"),
                    gui.createDrawableItemLike(ModRegistry.CRUSHER_HAMMER.get()), 110, 40);
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, CrushingRecipe recipe, IFocusGroup focuses) {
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

    /** Crusher machine page: ingredient -> powder (no hammer, no durability). */
    static final class CrusherCategory extends AbstractRecipeCategory<CrushingRecipe> {
        private final IDrawable arrow;

        CrusherCategory(IGuiHelper gui) {
            super(AdAstraJeiPlugin.CRUSHER, Component.translatable("jei.ad_astra_dyson.category.crusher"),
                    gui.createDrawableItemLike(ModRegistry.CRUSHER.get()), 110, 46);
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, CrushingRecipe recipe, IFocusGroup focuses) {
            builder.addInputSlot(10, 12).addIngredients(recipe.ingredient());
            builder.addOutputSlot(84, 12).addItemStack(recipe.result());
        }

        @Override
        public void draw(CrushingRecipe recipe, IRecipeSlotsView slots, GuiGraphics guiGraphics,
                         double mouseX, double mouseY) {
            arrow.draw(guiGraphics, 56, 13);
            drawProcessStats(guiGraphics, ProcessTable.CRUSHER_TICKS, ProcessTable.CRUSHER_ENERGY, 4, 34);
        }
    }

    /** Generic machine process category: item/fluid inputs on the left, outputs on the right. */
    static final class ProcessCategory extends AbstractRecipeCategory<MachineProcess> {
        private final IDrawable arrow;
        private final int arrowX;
        private final int outX;

        ProcessCategory(RecipeType<MachineProcess> type, String id, ItemLike icon,
                        List<MachineProcess> recipes, IGuiHelper gui) {
            super(type, Component.translatable("jei.ad_astra_dyson.category." + id),
                    gui.createDrawableItemLike(icon), ProcessLayout.forProcesses(recipes).width(),
                    ProcessLayout.HEIGHT_WITH_STATS);
            ProcessLayout.Box box = ProcessLayout.forProcesses(recipes);
            this.arrowX = box.arrowX();
            this.outX = box.outX();
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, MachineProcess recipe, IFocusGroup focuses) {
            int x = ProcessLayout.PAD;
            for (ItemStack stack : recipe.itemInputs()) {
                builder.addInputSlot(x, ProcessLayout.ITEM_ROW_Y).addItemStack(stack);
                x += ProcessLayout.SLOT;
            }
            x = ProcessLayout.PAD;
            for (FluidStack stack : recipe.fluidInputs()) {
                builder.addInputSlot(x, ProcessLayout.FLUID_ROW_Y)
                        .addFluidStack(stack.getFluid(), stack.getAmount())
                        .setFluidRenderer(Math.max(1, stack.getAmount()), true, 16, 16);
                x += ProcessLayout.SLOT;
            }
            x = outX;
            for (ItemStack stack : recipe.itemOutputs()) {
                builder.addOutputSlot(x, ProcessLayout.ITEM_ROW_Y).addItemStack(stack);
                x += ProcessLayout.SLOT;
            }
            x = outX;
            for (FluidStack stack : recipe.fluidOutputs()) {
                builder.addOutputSlot(x, ProcessLayout.FLUID_ROW_Y)
                        .addFluidStack(stack.getFluid(), stack.getAmount())
                        .setFluidRenderer(Math.max(1, stack.getAmount()), true, 16, 16);
                x += ProcessLayout.SLOT;
            }
        }

        @Override
        public void draw(MachineProcess recipe, IRecipeSlotsView slots,
                         GuiGraphics guiGraphics, double mouseX, double mouseY) {
            arrow.draw(guiGraphics, arrowX, ProcessLayout.ARROW_Y);
            drawProcessStats(guiGraphics, recipe.ticks(), recipe.energyPerTick(), ProcessLayout.PAD,
                    ProcessLayout.STATS_Y);
        }
    }

    /** Multiblock structure page: all required blocks (with counts) on the left, controller on the right. */
    static final class StructureCategory extends AbstractRecipeCategory<IntegrationContent.StructureRecipe> {
        private static final int WIDTH = 176;
        private static final int HEIGHT = 96;
        private static final int COLUMNS = 6;
        private final IDrawable arrow;

        StructureCategory(IGuiHelper gui) {
            super(AdAstraJeiPlugin.MULTIBLOCK_STRUCTURE,
                    Component.translatable("jei.ad_astra_dyson.category.multiblock_structure"),
                    gui.createDrawableItemLike(ModRegistry.ORBITAL_FRAME_ASSEMBLER_CONTROLLER.get()), WIDTH, HEIGHT);
            this.arrow = gui.getRecipeArrow();
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, IntegrationContent.StructureRecipe recipe,
                              IFocusGroup focuses) {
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
