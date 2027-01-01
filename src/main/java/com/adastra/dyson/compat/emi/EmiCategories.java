package com.adastra.dyson.compat.emi;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.compat.IntegrationContent;
import com.adastra.dyson.compat.ProcessLayout;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/**
 * EMI recipe pages of the mod: multiblock structure pages and item/fluid process pages
 * (split out of {@link AdAstraEmiPlugin}).
 */
final class EmiCategories {
    private EmiCategories() {
    }

/** Multiblock structure page: all required blocks (with counts) on the left, controller on the right. */
static final class StructureEmiRecipe extends BasicEmiRecipe {
    private final IntegrationContent.StructureRecipe recipe;

    StructureEmiRecipe(IntegrationContent.StructureRecipe recipe) {
        super(AdAstraEmiPlugin.MULTIBLOCK_STRUCTURE,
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
}


