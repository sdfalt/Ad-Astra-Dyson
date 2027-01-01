package com.adastra.dyson.blockentity;

import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.PayloadHolder;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * One-slot item handlers of a controller (payload feed slot and launch vehicle slot), created in
 * the block entity fields but kept here so the block entity only holds state and ticking.
 */
final class ControllerInventory {
    private ControllerInventory() {
    }

    /** One-slot payload handler (station receiver feed / deconstructor / launch matrix payload). */
    static ItemStackHandler payloadHandler(ControllerBlockEntity c) {
        return new ItemStackHandler(1) {
            @Override
            protected void onContentsChanged(int slot) {
                c.setChanged();
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return PayloadHolder.isPayload(stack);
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }
        };
    }

    /** One-slot launch vehicle handler (launch pad). Pushes a block update so the parked rocket renderer stays in sync. */
    static ItemStackHandler rocketHandler(ControllerBlockEntity c) {
        return new ItemStackHandler(1) {
            @Override
            protected void onContentsChanged(int slot) {
                c.setChanged();
                if (!c.suppressSync && c.getLevel() != null && !c.getLevel().isClientSide) {
                    c.syncToClient();
                }
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return stack.is(ModRegistry.LAUNCH_VEHICLE.get());
            }

            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }
        };
    }
}
