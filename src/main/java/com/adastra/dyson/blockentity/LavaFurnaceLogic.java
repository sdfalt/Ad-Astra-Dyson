package com.adastra.dyson.blockentity;

import com.adastra.dyson.recipe.ProcessTable;
import com.adastra.dyson.util.MachineUtil;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Lava furnace: melts items from the {@link ProcessTable#meltRecipes()} table into the tank. */
final class LavaFurnaceLogic implements MachineLogic {
    @Override
    public void tick(MachineBlockEntity machine) {
        // Push produced fluid to neighbours.
        if (machine.tankA.getFluidAmount() > 0) {
            FluidStack left = MachineUtil.pushFluidToNeighbors(machine.getLevel(), machine.getBlockPos(),
                    machine.tankA.getFluid().copy());
            int moved = machine.tankA.getFluidAmount() - left.getAmount();
            if (moved > 0) {
                machine.tankA.drain(moved, IFluidHandler.FluidAction.EXECUTE);
            }
        }
        if (machine.progress > 0 && machine.activeMelt >= 0) {
            ProcessTable.MeltRecipe recipe = ProcessTable.meltRecipes().get(machine.activeMelt);
            if (machine.energy.extractInternal(recipe.energyPerTick(), true) < recipe.energyPerTick()) {
                return;
            }
            machine.energy.extractInternal(recipe.energyPerTick(), false);
            machine.progress++;
            if (machine.progress >= machine.maxProgress) {
                FluidStack out = new FluidStack(recipe.fluid().get(), recipe.amount());
                int filled = machine.tankA.fill(out, IFluidHandler.FluidAction.EXECUTE);
                if (filled < recipe.amount()) {
                    // Should not happen because room was checked when starting; keep remainder as pending.
                    machine.pendingFluid = recipe.fluid().get();
                    machine.pendingFluidAmount = recipe.amount() - filled;
                }
                machine.progress = 0;
                machine.activeMelt = -1;
                machine.maxProgress = 1;
            }
            machine.setChanged();
            return;
        }
        if (machine.pendingFluid != null && machine.pendingFluidAmount > 0) {
            int filled = machine.tankA.fill(new FluidStack(machine.pendingFluid, machine.pendingFluidAmount),
                    IFluidHandler.FluidAction.EXECUTE);
            machine.pendingFluidAmount -= filled;
            if (machine.pendingFluidAmount <= 0) {
                machine.pendingFluid = null;
            }
            machine.setChanged();
        }
        ItemStack in = machine.items.getStackInSlot(0);
        if (in.isEmpty()) {
            return;
        }
        var recipes = ProcessTable.meltRecipes();
        for (int i = 0; i < recipes.size(); i++) {
            ProcessTable.MeltRecipe recipe = recipes.get(i);
            if (!in.is(recipe.input())) {
                continue;
            }
            FluidStack out = new FluidStack(recipe.fluid().get(), recipe.amount());
            if (machine.tankA.fill(out, IFluidHandler.FluidAction.SIMULATE) < recipe.amount()) {
                return;
            }
            if (machine.energy.extractInternal(recipe.energyPerTick(), true) < recipe.energyPerTick()) {
                return;
            }
            machine.items.extractItem(0, 1, false);
            machine.energy.extractInternal(recipe.energyPerTick(), false);
            machine.activeMelt = i;
            machine.progress = 1;
            machine.maxProgress = recipe.ticks();
            machine.setChanged();
            return;
        }
    }
}
