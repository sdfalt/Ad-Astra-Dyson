package com.adastra.dyson.blockentity;

import com.adastra.dyson.block.HeavyRailBlock;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.util.PayloadHolder;
import com.adastra.dyson.world.PayloadRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Space station receiving module: takes payload modules from the cargo launch queue, the item
 * input hatch or the GUI payload slot and emits them as physical entities through its orbital
 * docking ports (or a directly adjacent belt node) onto the conveyor.
 */
final class StationReceiverLogic implements ControllerLogic {
    @Override
    public void tick(ControllerBlockEntity controller, ServerLevel level) {
        if (!controller.formed) {
            return;
        }
        controller.pullEnergy();
        if (controller.payload.getStackInSlot(0).isEmpty() && !controller.inboundCargo.isEmpty()) {
            controller.payload.setStackInSlot(0, controller.inboundCargo.poll());
            controller.setChanged();
        }
        if (controller.payload.getStackInSlot(0).isEmpty()) {
            for (HatchBlockEntity hatch : controller.hatchesOf(HatchKind.ITEM_INPUT)) {
                ItemStackHandler handler = hatch.items();
                for (int i = 0; i < handler.getSlots(); i++) {
                    ItemStack slot = handler.getStackInSlot(i);
                    if (PayloadHolder.isPayload(slot)) {
                        controller.payload.setStackInSlot(0, handler.extractItem(i, 1, false));
                        break;
                    }
                }
                if (!controller.payload.getStackInSlot(0).isEmpty()) {
                    break;
                }
            }
        }
        ItemStack stack = controller.payload.getStackInSlot(0);
        if (stack.isEmpty()) {
            return;
        }
        if (!controller.portPositions().isEmpty()) {
            if (PayloadRouting.spawnAtPort(level, controller, stack.copyWithCount(1)) != null) {
                controller.payload.setStackInSlot(0, stack.copyWithCount(stack.getCount() - 1));
                controller.setChanged();
            }
            return;
        }
        BlockPos pos = controller.getBlockPos();
        for (Direction dir : Direction.values()) {
            BlockPos next = pos.relative(dir);
            if (level.getBlockState(next).getBlock() instanceof HeavyRailBlock
                    && !PayloadRouting.isNodeOccupied(level, next)) {
                if (PayloadRouting.spawnOnNode(level, next, stack.copy()) != null) {
                    controller.payload.setStackInSlot(0, ItemStack.EMPTY);
                    controller.setChanged();
                    break;
                }
            }
        }
    }
}
