package com.adastra.dyson.compat.jei;

import com.adastra.dyson.blockentity.HatchBlockEntity;
import com.adastra.dyson.client.HatchScreen;
import com.adastra.dyson.client.MachineScreen;
import com.adastra.dyson.menu.HatchMenu;
import com.adastra.dyson.menu.MachineMenu;
import com.adastra.dyson.util.RecipeFill;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * JEI drag-and-drop fill: dragging an item from a JEI recipe page onto a valid input slot of an
 * open machine / item hatch screen moves matching items from the player inventory into that
 * container (same server-side path as the "+" transfer, via {@link RecipeFill#requestDragged}).
 */
public final class JeiGhostFillHandlers {
    private JeiGhostFillHandlers() {
    }

    private static ItemStack itemOf(ITypedIngredient<?> ingredient) {
        return ingredient.getItemStack().orElse(ItemStack.EMPTY);
    }

    /** Drag targets for a single-block machine: its input slot (slot 0) when the item is accepted. */
    public static final class MachineGhostHandler implements IGhostIngredientHandler<MachineScreen> {
        @Override
        public <I> List<Target<I>> getTargetsTyped(MachineScreen screen, ITypedIngredient<I> ingredient,
                                                   boolean doStart) {
            ItemStack stack = itemOf(ingredient);
            if (stack.isEmpty()) {
                return List.of();
            }
            MachineMenu menu = screen.getMenu();
            Slot slot = menu.getSlot(0);
            if (!slot.mayPlace(stack)) {
                return List.of();
            }
            Rect2i area = new Rect2i(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16);
            return List.of(new Target<I>() {
                @Override
                public Rect2i getArea() {
                    return area;
                }

                @Override
                public void accept(I value) {
                    RecipeFill.requestDragged(menu.pos(), stack);
                }
            });
        }

        @Override
        public void onComplete() {
        }
    }

    /** Drag targets for a fillable item hatch: every item slot that accepts the dragged item. */
    public static final class HatchGhostHandler implements IGhostIngredientHandler<HatchScreen> {
        @Override
        public <I> List<Target<I>> getTargetsTyped(HatchScreen screen, ITypedIngredient<I> ingredient,
                                                   boolean doStart) {
            ItemStack stack = itemOf(ingredient);
            if (stack.isEmpty()) {
                return List.of();
            }
            HatchMenu menu = screen.getMenu();
            if (!RecipeFill.isFillableHatch(menu.kind())) {
                return List.of();
            }
            List<Target<I>> targets = new ArrayList<>();
            for (int i = 0; i < HatchBlockEntity.ITEM_SLOTS && i < menu.slots.size(); i++) {
                Slot slot = menu.getSlot(i);
                if (!slot.mayPlace(stack)) {
                    continue;
                }
                Rect2i area = new Rect2i(screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, 16, 16);
                targets.add(new Target<I>() {
                    @Override
                    public Rect2i getArea() {
                        return area;
                    }

                    @Override
                    public void accept(I value) {
                        RecipeFill.requestDragged(menu.pos(), stack);
                    }
                });
            }
            return targets;
        }

        @Override
        public void onComplete() {
        }
    }
}
