package com.adastra.dyson.blockentity;

import net.minecraft.server.level.ServerLevel;

/** Maglev turntable: keeps its built-in FE port buffer topped up from the energy input hatch. */
final class TurntableLogic implements ControllerLogic {
    @Override
    public void tick(ControllerBlockEntity controller, ServerLevel level) {
        if (!controller.formed) {
            return;
        }
        controller.pullEnergy();
    }
}
