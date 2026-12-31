package com.adastra.dyson.blockentity;

import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.recipe.ProcessTable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Fluid transposer: fills containers/pipe shells from the tank ({@link ProcessTable#fillRecipes()})
 * and empties mod buckets back into the tank ({@link ProcessTable#emptyRecipes()}). Both tables are
 * also what JEI/EMI show, so the energy/tick and duration are the same on both sides.
 */
final class FluidTransposerLogic implements MachineLogic {
    @Override
    public void tick(MachineBlockEntity machine) {
        machine.pushOutputItems();
        machine.pullFluidFromNeighbors(machine.tankA);
        if (machine.progress > 0) {
            int energyPerTick = machine.activeEmpty
                    ? 0
                    : ProcessTable.fillRecipes().get(machine.activeFill).energyPerTick();
            if (energyPerTick > 0 && machine.energy.extractInternal(energyPerTick, true) < energyPerTick) {
                return;
            }
            if (machine.progress + 1 >= machine.maxProgress && !machine.items.getStackInSlot(1).isEmpty()) {
                return;
            }
            if (energyPerTick > 0) {
                machine.energy.extractInternal(energyPerTick, false);
            }
            machine.progress++;
            if (machine.progress >= machine.maxProgress) {
                finish(machine);
            }
            machine.setChanged();
            return;
        }
        ItemStack in = machine.items.getStackInSlot(0);
        if (in.isEmpty() || !machine.items.getStackInSlot(1).isEmpty()) {
            return;
        }
        // Filling recipes.
        var recipes = ProcessTable.fillRecipes();
        for (int i = 0; i < recipes.size(); i++) {
            ProcessTable.FillRecipe recipe = recipes.get(i);
            if (!recipe.matchesInput(in)) {
                continue;
            }
            FluidStack fluid = machine.tankA.getFluid();
            if (fluid.getAmount() < recipe.amount() || !recipe.matchesFluid(fluid)) {
                continue;
            }
            if (recipe.energyPerTick() > 0
                    && machine.energy.extractInternal(recipe.energyPerTick(), true) < recipe.energyPerTick()) {
                return;
            }
            machine.items.extractItem(0, 1, false);
            if (recipe.energyPerTick() > 0) {
                machine.energy.extractInternal(recipe.energyPerTick(), false);
            }
            machine.activeFill = i;
            machine.activeEmpty = false;
            machine.pendingOutput = recipe.output().copy();
            machine.progress = 1;
            machine.maxProgress = recipe.ticks();
            machine.setChanged();
            return;
        }
        // Emptying one of our buckets back into the tank.
        for (MachineProcess empty : ProcessTable.emptyRecipes()) {
            if (!in.is(empty.itemInputs().get(0).getItem())) {
                continue;
            }
            FluidStack outFluid = empty.fluidOutputs().get(0);
            if (machine.tankA.fill(outFluid, IFluidHandler.FluidAction.SIMULATE) < outFluid.getAmount()) {
                return;
            }
            machine.items.extractItem(0, 1, false);
            machine.activeFill = -1;
            machine.activeEmpty = true;
            machine.pendingFluid = outFluid.getFluid();
            machine.pendingOutput = empty.itemOutputs().get(0).copy();
            machine.progress = 1;
            machine.maxProgress = empty.ticks();
            machine.setChanged();
            return;
        }
    }

    private static void finish(MachineBlockEntity machine) {
        if (machine.activeFill >= 0) {
            ProcessTable.FillRecipe recipe = ProcessTable.fillRecipes().get(machine.activeFill);
            machine.tankA.drain(recipe.amount(), IFluidHandler.FluidAction.EXECUTE);
            machine.items.setStackInSlot(1, machine.pendingOutput.copy());
        } else if (machine.activeEmpty) {
            if (machine.pendingFluid != null) {
                machine.tankA.fill(new FluidStack(machine.pendingFluid, ProcessTable.BUCKET_AMOUNT),
                        IFluidHandler.FluidAction.EXECUTE);
            }
            machine.items.setStackInSlot(1, machine.pendingOutput.copy());
        }
        machine.pendingOutput = ItemStack.EMPTY;
        machine.pendingFluid = null;
        machine.activeFill = -1;
        machine.activeEmpty = false;
        machine.progress = 0;
        machine.maxProgress = 1;
        machine.setChanged();
    }
}
