package com.adastra.dyson.compat.emi;

import com.adastra.dyson.blockentity.HatchBlockEntity;
import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.client.HatchScreen;
import com.adastra.dyson.client.MachineScreen;
import com.adastra.dyson.menu.HatchMenu;
import com.adastra.dyson.menu.MachineMenu;
import com.adastra.dyson.network.ModNetwork;
import com.adastra.dyson.network.RecipeFillPayload;
import com.adastra.dyson.util.RecipeFill;
import dev.emi.emi.api.EmiDragDropHandler;
import dev.emi.emi.api.recipe.EmiPlayerInventory;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.Bounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.jetbrains.annotations.Nullable;

/**
 * EMI drag-and-drop and fill-button handlers of the mod (split out of
 * {@link AdAstraEmiPlugin}). They reuse the same {@link RecipeFill} rules and
 * {@link RecipeFillPayload} as the JEI transfer handlers.
 */
final class EmiHandlers {
    private EmiHandlers() {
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
static final class MachineDragDropHandler extends EmiDragDropHandler.BoundsBased<MachineScreen> {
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
static final class HatchDragDropHandler extends EmiDragDropHandler.BoundsBased<HatchScreen> {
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


private static List<ClientTooltipComponent> tooltip(String key, Object... args) {
    return List.of(ClientTooltipComponent.create(Component.translatable(key, args).getVisualOrderText()));
}

private static boolean hasMachineInputs(EmiCategories.ProcessEmiRecipe recipe) {
    return !recipe.itemInputStacks().isEmpty() || recipe.crushingIngredient() != null;
}

private static boolean canSupply(Player player, EmiCategories.ProcessEmiRecipe process) {
    if (process.crushingIngredient() != null) {
        return RecipeFill.canSupply(player, process.crushingIngredient());
    }
    return RecipeFill.availableSets(player, process.itemInputStacks()) > 0;
}

private static String missingName(Player player, EmiCategories.ProcessEmiRecipe process) {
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
        if (!(recipe instanceof EmiCategories.ProcessEmiRecipe process)) {
            return false;
        }
        return RecipeFill.machineKind(process.recipeId()) != null && hasMachineInputs(process);
    }

    @Override
    public boolean canCraft(EmiRecipe recipe, EmiCraftContext<MachineMenu> context) {
        if (!(recipe instanceof EmiCategories.ProcessEmiRecipe process)) {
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
        EmiCategories.ProcessEmiRecipe process = (EmiCategories.ProcessEmiRecipe) recipe;
        ModNetwork.sendToServer(new RecipeFillPayload(process.recipeId(),
                context.getScreenHandler().pos(), process.recipeIndex(), Screen.hasShiftDown()));
        return true;
    }

    @Override
    public List<ClientTooltipComponent> getTooltip(EmiRecipe recipe, EmiCraftContext<MachineMenu> context) {
        if (!(recipe instanceof EmiCategories.ProcessEmiRecipe process)) {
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
        if (!(recipe instanceof EmiCategories.ProcessEmiRecipe process)) {
            return false;
        }
        return RecipeFill.isHatchRecipe(process.recipeId()) && hasMachineInputs(process);
    }

    @Override
    public boolean canCraft(EmiRecipe recipe, EmiCraftContext<HatchMenu> context) {
        if (!(recipe instanceof EmiCategories.ProcessEmiRecipe process)) {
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
        EmiCategories.ProcessEmiRecipe process = (EmiCategories.ProcessEmiRecipe) recipe;
        ModNetwork.sendToServer(new RecipeFillPayload(process.recipeId(),
                context.getScreenHandler().pos(), process.recipeIndex(), Screen.hasShiftDown()));
        return true;
    }

    @Override
    public List<ClientTooltipComponent> getTooltip(EmiRecipe recipe, EmiCraftContext<HatchMenu> context) {
        if (!(recipe instanceof EmiCategories.ProcessEmiRecipe process)) {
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
