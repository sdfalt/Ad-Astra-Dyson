package com.adastra.dyson.blockentity;

import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.registry.ModFluids;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Launch matrix: fed only by physical payload entities on the conveyor. The routing calls
 * {@link ControllerBlockEntity#acceptPayload(net.minecraft.world.item.ItemStack)}, which pays the
 * FE and rocket fuel and deploys the module straight into the Dyson ring. This tick keeps the
 * internal energy buffer topped up from energy hatches and pulls rocket fuel from fluid input
 * hatches.
 */
final class LaunchMatrixLogic implements ControllerLogic {
    @Override
    public void tick(ControllerBlockEntity controller, ServerLevel level) {
        if (!controller.formed) {
            return;
        }
        controller.pullEnergy();
        FluidTank fuelTank = controller.fuelTank;
        if (fuelTank != null && fuelTank.getSpace() > 0) {
            for (HatchBlockEntity hatch : controller.hatchesOf(HatchKind.FLUID_INPUT)) {
                FluidTank source = hatch.tank();
                if (source.isEmpty() || source.getFluid().getFluid() != ModFluids.ROCKET_FUEL.source()) {
                    continue;
                }
                int space = fuelTank.getSpace();
                if (space <= 0) {
                    break;
                }
                FluidStack drained = source.drain(new FluidStack(source.getFluid().getFluid(), space),
                        IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty()) {
                    fuelTank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
    }
}
