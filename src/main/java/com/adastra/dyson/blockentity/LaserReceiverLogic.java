package com.adastra.dyson.blockentity;

import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.world.DysonRingData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Laser receiver (normal and advanced): draws its share of the Dyson rings' shared FE/t budget
 * into the internal buffer (so the GUI energy bar reflects stored power) and pushes it to the
 * energy output hatch and any accepting neighbour. When the buffer is full no budget is requested,
 * so idle receivers never waste ring output.
 */
final class LaserReceiverLogic implements ControllerLogic {
    @Override
    public void tick(ControllerBlockEntity controller, ServerLevel level) {
        if (!controller.formed) {
            return;
        }
        MultiblockType type = controller.type();
        BlockPos pos = controller.getBlockPos();
        float efficiency = DysonRingData.receiverEfficiency(level, pos, type.height);
        if (efficiency <= 0.0F) {
            return;
        }
        int cap = (int) Math.floor(ControllerBlockEntity.receiverMaxOutput(type.kind) * efficiency);
        int room = controller.energy.getMaxEnergyStored() - controller.energy.getEnergyStored();
        if (room > 0) {
            int granted = DysonRingData.get(level).requestPower(level, Math.min(cap, room));
            if (granted > 0) {
                controller.energy.receiveInternal(granted, false);
            }
        }
        int stored = controller.energy.getEnergyStored();
        if (stored <= 0) {
            return;
        }
        int remaining = stored;
        for (HatchBlockEntity hatch : controller.hatchesOf(HatchKind.ENERGY_OUTPUT)) {
            if (remaining <= 0) {
                break;
            }
            int moved = hatch.energy().receiveInternal(remaining, false);
            if (moved > 0) {
                controller.energy.extractInternal(moved, false);
                remaining -= moved;
            }
        }
        for (Direction dir : Direction.values()) {
            if (remaining <= 0) {
                break;
            }
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK,
                    pos.relative(dir), dir.getOpposite());
            if (target != null && target.canReceive()) {
                int moved = target.receiveEnergy(remaining, false);
                if (moved > 0) {
                    controller.energy.extractInternal(moved, false);
                    remaining -= moved;
                }
            }
        }
    }
}
