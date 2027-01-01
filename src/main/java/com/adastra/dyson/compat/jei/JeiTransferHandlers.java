package com.adastra.dyson.compat.jei;

import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.menu.HatchMenu;
import com.adastra.dyson.menu.MachineMenu;
import com.adastra.dyson.network.ModNetwork;
import com.adastra.dyson.network.RecipeFillPayload;
import com.adastra.dyson.recipe.CrushingRecipe;
import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.registry.ModMenus;
import com.adastra.dyson.util.RecipeFill;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferContext;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/**
 * JEI "+" recipe transfer handlers: move the ingredients of the displayed recipe from the
 * player's inventory into a machine / hatch input slot (the server side applies the same checks
 * through {@link RecipeFillPayload}). Split out of {@link AdAstraJeiPlugin}.
 */
final class JeiTransferHandlers {
    private JeiTransferHandlers() {
    }

    /** JEI "+" transfer into the crusher machine's input slot (crusher recipes are data-driven). */
    static final class CrusherTransferHandler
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
            return AdAstraJeiPlugin.CRUSHER;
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
    static final class MachineTransferHandler
            implements IRecipeTransferHandler<MachineMenu, MachineProcess> {
        private final IRecipeTransferHandlerHelper helper;
        private final RecipeType<MachineProcess> recipeType;
        private final MachineBlock.Kind kind;
        private final String recipeId;

        MachineTransferHandler(IRecipeTransferHandlerHelper helper,
                               RecipeType<MachineProcess> recipeType,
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
        public RecipeType<MachineProcess> getRecipeType() {
            return recipeType;
        }

        @Override
        @SuppressWarnings("removal")
        public IRecipeTransferError transferRecipe(MachineMenu menu, MachineProcess recipe,
                                                   IRecipeSlotsView recipeSlots, Player player,
                                                   boolean maxTransfer, boolean doTransfer) {
            return handle(menu, recipe, player, maxTransfer, doTransfer);
        }

        @Override
        public IRecipeTransferError transferRecipe(
                IRecipeTransferContext<MachineProcess, MachineMenu> context, boolean doTransfer) {
            return handle(context.getContainer(), context.getRecipe(), context.getPlayer(),
                    context.isMaxTransfer(), doTransfer);
        }

        private IRecipeTransferError handle(MachineMenu menu, MachineProcess recipe,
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
    static final class HatchTransferHandler
            implements IRecipeTransferHandler<HatchMenu, MachineProcess> {
        private final IRecipeTransferHandlerHelper helper;
        private final RecipeType<MachineProcess> recipeType;
        private final String recipeId;

        HatchTransferHandler(IRecipeTransferHandlerHelper helper,
                             RecipeType<MachineProcess> recipeType, String recipeId) {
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
        public RecipeType<MachineProcess> getRecipeType() {
            return recipeType;
        }

        @Override
        @SuppressWarnings("removal")
        public IRecipeTransferError transferRecipe(HatchMenu menu, MachineProcess recipe,
                                                   IRecipeSlotsView recipeSlots, Player player,
                                                   boolean maxTransfer, boolean doTransfer) {
            return handle(menu, recipe, player, maxTransfer, doTransfer);
        }

        @Override
        public IRecipeTransferError transferRecipe(
                IRecipeTransferContext<MachineProcess, HatchMenu> context, boolean doTransfer) {
            return handle(context.getContainer(), context.getRecipe(), context.getPlayer(),
                    context.isMaxTransfer(), doTransfer);
        }

        private IRecipeTransferError handle(HatchMenu menu, MachineProcess recipe,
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
}
