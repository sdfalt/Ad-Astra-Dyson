package com.adastra.dyson.util;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Small helpers for pushing outputs into adjacent blocks. */
public final class MachineUtil {
    private MachineUtil() {
    }

    public static ItemStack insertIntoNeighbors(Level level, BlockPos pos, ItemStack stack) {
        ItemStack remaining = stack.copy();
        if (remaining.isEmpty()) {
            return remaining;
        }
        for (Direction dir : Direction.values()) {
            if (remaining.isEmpty()) {
                break;
            }
            IItemHandler target = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(dir), dir.getOpposite());
            if (target != null) {
                remaining = ItemHandlerHelper.insertItem(target, remaining, false);
            }
        }
        return remaining;
    }

    public static FluidStack pushFluidToNeighbors(Level level, BlockPos pos, FluidStack stack) {
        if (stack.isEmpty()) {
            return FluidStack.EMPTY;
        }
        FluidStack remaining = stack.copy();
        for (Direction dir : Direction.values()) {
            if (remaining.isEmpty()) {
                break;
            }
            IFluidHandler target = level.getCapability(Capabilities.FluidHandler.BLOCK, pos.relative(dir), dir.getOpposite());
            if (target != null) {
                int accepted = target.fill(remaining, IFluidHandler.FluidAction.EXECUTE);
                if (accepted > 0) {
                    remaining.shrink(accepted);
                }
            }
        }
        return remaining;
    }

    public static int pushEnergyToNeighbors(Level level, BlockPos pos, ModEnergyStorage storage, int maxPerTick) {
        int remaining = maxPerTick;
        for (Direction dir : Direction.values()) {
            if (remaining <= 0) {
                break;
            }
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos.relative(dir), dir.getOpposite());
            if (target == null || !target.canReceive()) {
                continue;
            }
            int available = storage.extractInternal(remaining, true);
            if (available <= 0) {
                break;
            }
            int accepted = target.receiveEnergy(available, false);
            if (accepted > 0) {
                storage.extractInternal(accepted, false);
                remaining -= accepted;
            }
        }
        return maxPerTick - remaining;
    }
}
