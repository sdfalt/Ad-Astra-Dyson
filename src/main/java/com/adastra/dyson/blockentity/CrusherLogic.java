package com.adastra.dyson.blockentity;

import com.adastra.dyson.recipe.CrushingRecipe;
import com.adastra.dyson.recipe.ProcessTable;
import net.minecraft.world.item.ItemStack;

/** Crusher: data-driven {@code ad_astra_dyson:crushing} recipes, powered and without the hammer. */
final class CrusherLogic implements MachineLogic {
    @Override
    public void tick(MachineBlockEntity machine) {
        int energyPerTick = ProcessTable.CRUSHER_ENERGY;
        machine.pushOutputItems();
        if (machine.progress > 0) {
            if (machine.energy.extractInternal(energyPerTick, true) < energyPerTick) {
                return;
            }
            if (machine.progress + 1 >= machine.maxProgress && !canAcceptOutput(machine, machine.crushResult)) {
                return;
            }
            machine.energy.extractInternal(energyPerTick, false);
            machine.progress++;
            if (machine.progress >= machine.maxProgress) {
                machine.progress = 0;
                machine.maxProgress = 1;
                addOutput(machine);
            }
            machine.setChanged();
            return;
        }
        if (!machine.crushResult.isEmpty()) {
            // A finished powder left over from an interrupted tick (e.g. output blocked at completion).
            if (canAcceptOutput(machine, machine.crushResult)) {
                addOutput(machine);
                machine.setChanged();
            }
            return;
        }
        ItemStack in = machine.items.getStackInSlot(0);
        if (in.isEmpty()) {
            return;
        }
        CrushingRecipe recipe = MachineBlockEntity.findCrushingRecipe(machine.getLevel(), in);
        if (recipe == null) {
            return;
        }
        ItemStack result = recipe.result().copy();
        if (!canAcceptOutput(machine, result)) {
            return;
        }
        if (machine.energy.extractInternal(energyPerTick, true) < energyPerTick) {
            return;
        }
        machine.items.extractItem(0, 1, false);
        machine.energy.extractInternal(energyPerTick, false);
        machine.crushResult = result;
        machine.progress = 1;
        machine.maxProgress = ProcessTable.CRUSHER_TICKS;
        machine.setChanged();
    }

    private static boolean canAcceptOutput(MachineBlockEntity machine, ItemStack result) {
        if (result.isEmpty()) {
            return false;
        }
        ItemStack out = machine.items.getStackInSlot(1);
        return out.isEmpty() || (ItemStack.isSameItemSameComponents(out, result)
                && out.getCount() + result.getCount() <= 64);
    }

    private static void addOutput(MachineBlockEntity machine) {
        if (machine.crushResult.isEmpty()) {
            return;
        }
        ItemStack out = machine.items.getStackInSlot(1);
        if (out.isEmpty()) {
            machine.items.setStackInSlot(1, machine.crushResult.copy());
        } else {
            out.grow(machine.crushResult.getCount());
            machine.items.setStackInSlot(1, out);
        }
        machine.crushResult = ItemStack.EMPTY;
    }
}
