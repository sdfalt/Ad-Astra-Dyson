package com.adastra.dyson.blockentity;

import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.recipe.ProcessTable;
import com.adastra.dyson.util.PayloadModules;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * Dyson module deconstructor: modules enter only as physical payload entities delivered by the
 * conveyor (stored into {@code payload[0]} by {@link ControllerBlockEntity#acceptPayload}); the
 * outputs are returned through the item output hatches and are taken from the shared
 * {@link ProcessTable}.
 */
final class DeconstructorLogic implements ControllerLogic {
    @Override
    public void tick(ControllerBlockEntity controller, ServerLevel level) {
        if (!controller.formed) {
            return;
        }
        int energyPerTick = ProcessTable.DECONSTRUCTOR_ENERGY;
        controller.pullEnergy();
        if (!controller.pendingOutputs.isEmpty()) {
            pushPendingOutputs(controller);
            if (!controller.pendingOutputs.isEmpty()) {
                return;
            }
        }
        if (controller.progress > 0) {
            if (controller.energy.extractInternal(energyPerTick, true) < energyPerTick) {
                return;
            }
            controller.energy.extractInternal(energyPerTick, false);
            controller.progress++;
            if (controller.progress >= controller.maxProgress) {
                controller.progress = 0;
                controller.maxProgress = 1;
                MachineProcess recipe = null;
                if (controller.activeModule == PayloadModules.FRAME) {
                    recipe = ProcessTable.deconstructorFrame();
                } else if (controller.activeModule == PayloadModules.SAIL) {
                    recipe = ProcessTable.deconstructorSail();
                }
                if (recipe != null) {
                    for (ItemStack out : recipe.itemOutputs()) {
                        controller.pendingOutputs.add(out.copy());
                    }
                }
                controller.activeModule = -1;
                pushPendingOutputs(controller);
                ControllerEffects.deconstructorComplete(controller, level);
            }
            controller.setChanged();
            return;
        }
        if (controller.energy.extractInternal(energyPerTick, true) < energyPerTick) {
            return;
        }
        // Modules only enter the deconstructor as physical entities delivered by the conveyor
        // (stored into payload[0] by acceptPayload); there is no item-slot / item-hatch input.
        if (!controller.payload.getStackInSlot(0).isEmpty()) {
            ItemStack fromPort = controller.payload.extractItem(0, 1, false);
            int module = PayloadModules.typeOf(fromPort);
            if (module >= 0) {
                controller.energy.extractInternal(energyPerTick, false);
                controller.activeModule = module;
                controller.progress = 1;
                controller.maxProgress = ProcessTable.DECONSTRUCTOR_TICKS;
                controller.setChanged();
                return;
            }
            controller.payload.insertItem(0, fromPort, false);
        }
    }

    private static void pushPendingOutputs(ControllerBlockEntity controller) {
        for (int i = controller.pendingOutputs.size() - 1; i >= 0; i--) {
            ItemStack remaining = controller.pushToOutputHatches(controller.pendingOutputs.get(i));
            if (remaining.isEmpty()) {
                controller.pendingOutputs.remove(i);
            } else {
                controller.pendingOutputs.set(i, remaining);
            }
        }
    }
}
