package com.adastra.dyson.blockentity;

import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.recipe.ProcessTable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Electrolyzer: 1000 mB water (or one ice / packed ice) becomes hydrogen + oxygen. */
final class ElectrolyzerLogic implements MachineLogic {
    @Override
    public void tick(MachineBlockEntity machine) {
        MachineProcess process = ProcessTable.electrolyzer();
        int energyPerTick = process.energyPerTick();
        int amount = ProcessTable.ELECTROLYZER_AMOUNT;
        machine.pullFluidFromNeighbors(machine.tankA);
        machine.pushTank(machine.tankB, amount);
        machine.pushTank(machine.tankC, amount);
        if (machine.progress > 0) {
            if (machine.energy.extractInternal(energyPerTick, true) < energyPerTick) {
                return;
            }
            machine.energy.extractInternal(energyPerTick, false);
            machine.progress++;
            if (machine.progress >= machine.maxProgress) {
                machine.tankB.fill(process.fluidOutputs().get(0).copy(), IFluidHandler.FluidAction.EXECUTE);
                machine.tankC.fill(process.fluidOutputs().get(1).copy(), IFluidHandler.FluidAction.EXECUTE);
                machine.progress = 0;
                machine.maxProgress = 1;
            }
            machine.setChanged();
            return;
        }
        boolean water = machine.tankA.getFluidAmount() >= amount
                && machine.tankA.getFluid().getFluid() == Fluids.WATER;
        ItemStack ice = machine.items.getStackInSlot(0);
        boolean hasIce = ice.is(Items.ICE) || ice.is(Items.PACKED_ICE);
        if (!water && !hasIce) {
            return;
        }
        if (machine.tankB.getSpace() < amount || machine.tankC.getSpace() < amount) {
            return;
        }
        if (machine.energy.extractInternal(energyPerTick, true) < energyPerTick) {
            return;
        }
        if (water) {
            machine.tankA.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        } else {
            machine.items.extractItem(0, 1, false);
        }
        machine.energy.extractInternal(energyPerTick, false);
        machine.progress = 1;
        machine.maxProgress = process.ticks();
        machine.setChanged();
    }
}
