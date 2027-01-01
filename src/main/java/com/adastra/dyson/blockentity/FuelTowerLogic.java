package com.adastra.dyson.blockentity;

import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.recipe.ProcessTable;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.util.MachineUtil;
import com.adastra.dyson.world.SolarStation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Orbital fuel synthesis tower: pushes produced fuel to the fluid output hatches / neighbours,
 * pulls liquid hydrogen and liquid oxygen from the fluid input hatches and runs the
 * {@link ProcessTable#fuelTower()} recipe (hydrogen + oxygen + desh powder -> rocket fuel).
 * It only works outside the solar station: in the solar station dimension it is too hot and the
 * tower does not run (ship fuel there as cargo fuel with a launch vehicle instead).
 */
final class FuelTowerLogic implements ControllerLogic {
    @Override
    public void tick(ControllerBlockEntity controller, ServerLevel level) {
        if (!controller.formed) {
            return;
        }
        // The solar station is far too hot for the fuel synthesis tower: it refuses to run there
        // (the GUI shows "too hot to produce"). Produce fuel in the overworld and ship it to the
        // station as cargo fuel with a launch vehicle instead.
        if (SolarStation.isSolarStation(level)) {
            if (controller.progress != 0 || controller.maxProgress != 1) {
                controller.progress = 0;
                controller.maxProgress = 1;
                controller.setChanged();
            }
            return;
        }
        controller.pullEnergy();
        // 1. push fuel to output hatches / neighbours
        FluidTank fuelTank = controller.fuelTank;
        if (fuelTank.getFluidAmount() > 0) {
            int before = fuelTank.getFluidAmount();
            FluidStack push = fuelTank.getFluid().copy();
            for (HatchBlockEntity hatch : controller.hatchesOf(HatchKind.FLUID_OUTPUT)) {
                if (push.isEmpty()) {
                    break;
                }
                int accepted = hatch.tank().fill(push, IFluidHandler.FluidAction.EXECUTE);
                push.shrink(accepted);
            }
            if (!push.isEmpty()) {
                FluidStack left = MachineUtil.pushFluidToNeighbors(level, controller.getBlockPos(), push);
                push.shrink(push.getAmount() - left.getAmount());
            }
            int moved = before - push.getAmount();
            if (moved > 0) {
                fuelTank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
            }
        }
        // 2. pull hydrogen / oxygen from fluid input hatches
        for (HatchBlockEntity hatch : controller.hatchesOf(HatchKind.FLUID_INPUT)) {
            FluidTank source = hatch.tank();
            if (source.isEmpty()) {
                continue;
            }
            Fluid fluid = source.getFluid().getFluid();
            if (fluid == ModFluids.LIQUID_HYDROGEN.source()) {
                int space = controller.h2Tank.getSpace();
                if (space > 0) {
                    FluidStack drained = source.drain(new FluidStack(fluid, space), IFluidHandler.FluidAction.EXECUTE);
                    if (!drained.isEmpty()) {
                        controller.h2Tank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    }
                }
            } else if (fluid == ModFluids.LIQUID_OXYGEN.source()) {
                int space = controller.o2Tank.getSpace();
                if (space > 0) {
                    FluidStack drained = source.drain(new FluidStack(fluid, space), IFluidHandler.FluidAction.EXECUTE);
                    if (!drained.isEmpty()) {
                        controller.o2Tank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    }
                }
            }
        }
        // 3. recipe from the shared process table
        int energyPerTick = ProcessTable.FUEL_TOWER_ENERGY;
        if (controller.progress > 0) {
            if (controller.energy.extractInternal(energyPerTick, true) < energyPerTick) {
                return;
            }
            controller.energy.extractInternal(energyPerTick, false);
            controller.progress++;
            if (controller.progress >= controller.maxProgress) {
                controller.progress = 0;
                controller.maxProgress = 1;
                fuelTank.fill(new FluidStack(ModFluids.ROCKET_FUEL.source(), ProcessTable.FUEL_TOWER_FUEL),
                        IFluidHandler.FluidAction.EXECUTE);
                ControllerEffects.fuelTowerComplete(controller, level);
            }
            controller.setChanged();
            return;
        }
        if (controller.h2Tank.getFluidAmount() < ProcessTable.FUEL_TOWER_HYDROGEN
                || controller.o2Tank.getFluidAmount() < ProcessTable.FUEL_TOWER_OXYGEN
                || fuelTank.getSpace() < ProcessTable.FUEL_TOWER_FUEL) {
            return;
        }
        var catalyst = ProcessTable.fuelTower().itemInputs();
        if (!controller.hasInputs(catalyst)) {
            return;
        }
        if (controller.energy.extractInternal(energyPerTick, true) < energyPerTick) {
            return;
        }
        controller.h2Tank.drain(ProcessTable.FUEL_TOWER_HYDROGEN, IFluidHandler.FluidAction.EXECUTE);
        controller.o2Tank.drain(ProcessTable.FUEL_TOWER_OXYGEN, IFluidHandler.FluidAction.EXECUTE);
        controller.takeInputs(catalyst);
        controller.energy.extractInternal(energyPerTick, false);
        controller.progress = 1;
        controller.maxProgress = ProcessTable.FUEL_TOWER_TICKS;
        controller.setChanged();
    }
}
