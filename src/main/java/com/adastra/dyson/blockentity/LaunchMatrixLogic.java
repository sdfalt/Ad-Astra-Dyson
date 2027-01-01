package com.adastra.dyson.blockentity;

import com.adastra.dyson.registry.ModFluids;
import net.minecraft.server.level.ServerLevel;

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
        controller.pullFluidFromInputs(ModFluids.ROCKET_FUEL.source(), controller.fuelTank);
    }
}
