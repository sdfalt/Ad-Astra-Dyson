package com.adastra.dyson.blockentity;

import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.recipe.ProcessTable;
import net.minecraft.world.item.ItemStack;

/** Frame cutting machine: one special steel block becomes a batch of special steel frames. */
final class FrameCutterLogic implements MachineLogic {
    @Override
    public void tick(MachineBlockEntity machine) {
        MachineProcess process = ProcessTable.frameCutter();
        int energyPerTick = process.energyPerTick();
        machine.pushOutputItems();
        if (machine.progress > 0) {
            if (machine.energy.extractInternal(energyPerTick, true) < energyPerTick) {
                return;
            }
            if (machine.progress + 1 >= machine.maxProgress && !canAcceptOutput(machine, process)) {
                return;
            }
            machine.energy.extractInternal(energyPerTick, false);
            machine.progress++;
            if (machine.progress >= machine.maxProgress) {
                machine.progress = 0;
                machine.maxProgress = 1;
                addOutput(machine, process);
            }
            machine.setChanged();
        } else {
            ItemStack in = machine.items.getStackInSlot(0);
            if (in.is(process.itemInputs().get(0).getItem()) && canAcceptOutput(machine, process)
                    && machine.energy.extractInternal(energyPerTick, true) >= energyPerTick) {
                machine.items.extractItem(0, 1, false);
                machine.energy.extractInternal(energyPerTick, false);
                machine.progress = 1;
                machine.maxProgress = process.ticks();
                machine.setChanged();
            }
        }
    }

    private static boolean canAcceptOutput(MachineBlockEntity machine, MachineProcess process) {
        ItemStack result = process.itemOutputs().get(0);
        ItemStack out = machine.items.getStackInSlot(1);
        return out.isEmpty()
                || (ItemStack.isSameItemSameComponents(out, result) && out.getCount() + result.getCount() <= 64);
    }

    private static void addOutput(MachineBlockEntity machine, MachineProcess process) {
        ItemStack result = process.itemOutputs().get(0);
        ItemStack out = machine.items.getStackInSlot(1);
        if (out.isEmpty()) {
            machine.items.setStackInSlot(1, result.copy());
        } else {
            out.grow(result.getCount());
            machine.items.setStackInSlot(1, out);
        }
    }
}
