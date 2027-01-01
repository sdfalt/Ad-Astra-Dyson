package com.adastra.dyson.blockentity;

import com.adastra.dyson.block.HeavyRailBlock;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.util.MachineUtil;
import com.adastra.dyson.util.PayloadHolder;
import com.adastra.dyson.world.PayloadRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Space station receiving module: a cargo rocket descends from the sky onto the module, unloads
 * the payload modules and the cargo fuel (queued by the cargo launch), then returns to the sky.
 * Modules leave as physical entities through the orbital docking ports (or a directly adjacent
 * belt node); cargo fuel is collected in the module's fuel tank and pushed out through its fluid
 * output hatch / neighbouring fluid handlers, so it can feed the launch matrix on the station.
 */
final class StationReceiverLogic implements ControllerLogic {
    @Override
    public void tick(ControllerBlockEntity controller, ServerLevel level) {
        if (!controller.formed) {
            if (controller.arrivalTicks > 0) {
                controller.arrivalTicks = 0;
                controller.syncToClient();
            }
            return;
        }
        if (controller.arrivalTicks > 0) {
            tickArrival(controller, level);
        }
        controller.pullEnergy();
        // Cargo only starts unloading once the arriving rocket has touched down on the module.
        boolean cargoReady = controller.arrivalTicks <= 0
                || ControllerBlockEntity.ARRIVAL_ANIMATION_TICKS - controller.arrivalTicks
                >= ControllerBlockEntity.ARRIVAL_DESCENT_TICKS;
        if (cargoReady && controller.inboundFuel > 0 && controller.fuelTank != null) {
            int space = controller.fuelTank.getSpace();
            if (space > 0) {
                int transfer = Math.min(controller.inboundFuel, space);
                controller.fuelTank.fill(new FluidStack(ModFluids.ROCKET_FUEL.source(), transfer),
                        IFluidHandler.FluidAction.EXECUTE);
                controller.inboundFuel -= transfer;
                controller.setChanged();
            }
        }
        // Push collected cargo fuel out through the fluid output hatch (and any adjacent fluid handlers).
        pushFuel(controller, level);
        if (cargoReady && controller.payload.getStackInSlot(0).isEmpty() && !controller.inboundCargo.isEmpty()) {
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

    /** Pushes cargo fuel from the module's tank to its fluid output hatches and neighbours. */
    private static void pushFuel(ControllerBlockEntity controller, ServerLevel level) {
        FluidTank fuelTank = controller.fuelTank;
        if (fuelTank == null || fuelTank.getFluidAmount() <= 0) {
            return;
        }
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
            controller.setChanged();
        }
    }

    /**
     * Advances the arrival animation timer (descent, unload dwell, return flight). The client
     * renderer interpolates the motion from its own clock, so only the end of the animation is
     * synced; the cues below follow the same phase boundaries as the renderer.
     */
    private static void tickArrival(ControllerBlockEntity controller, ServerLevel level) {
        controller.arrivalTicks--;
        int elapsed = ControllerBlockEntity.ARRIVAL_ANIMATION_TICKS - controller.arrivalTicks;
        if (controller.arrivalTicks == 0) {
            controller.syncToClient();
        }
        int landedAt = ControllerBlockEntity.ARRIVAL_DESCENT_TICKS;
        int takeoffAt = landedAt + ControllerBlockEntity.ARRIVAL_LANDED_TICKS;
        if (elapsed == landedAt) {
            landingEffects(controller, level);
        } else if (elapsed == takeoffAt) {
            takeoffEffects(controller, level);
        } else if (elapsed < landedAt || elapsed > takeoffAt) {
            trail(controller, level, elapsed);
        }
    }

    /** Flame and smoke trail under the descending / climbing rocket. */
    private static void trail(ControllerBlockEntity controller, ServerLevel level, int elapsed) {
        BlockPos center = controller.stationCenter();
        double rise = ControllerBlockEntity.arrivalRise(elapsed);
        double x = center.getX() + 0.5;
        double z = center.getZ() + 0.5;
        double nozzleY = center.getY() + 1.0 + rise + 0.4;
        ControllerEffects.sendParticlesAround(level, center, ParticleTypes.FLAME,
                x + (level.random.nextDouble() - 0.5) * 0.8, nozzleY, z + (level.random.nextDouble() - 0.5) * 0.8,
                2, 0.05, 0.15, 0.05, 0.02);
        ControllerEffects.sendParticlesAround(level, center, ParticleTypes.LARGE_SMOKE,
                x + (level.random.nextDouble() - 0.5) * 1.0, nozzleY - 0.5, z + (level.random.nextDouble() - 0.5) * 1.0,
                1, 0.08, 0.1, 0.08, 0.01);
    }

    /** Touchdown cue on the station module: heavy thud and a dust ring around the landing pad. */
    private static void landingEffects(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos center = controller.stationCenter();
        double x = center.getX() + 0.5;
        double y = center.getY() + 1.05;
        double z = center.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.7F, 0.7F);
        for (int i = 0; i < 24; i++) {
            double angle = (Math.PI * 2.0) * i / 24.0;
            double dx = Math.cos(angle) * 1.8;
            double dz = Math.sin(angle) * 1.8;
            ControllerEffects.sendParticlesAround(level, center, ParticleTypes.CLOUD,
                    x + dx, y, z + dz, 1, dx * 0.35, 0.05, dz * 0.35, 0.02);
        }
        ControllerEffects.sendParticlesAround(level, center, ParticleTypes.LARGE_SMOKE,
                x, y + 0.2, z, 10, 1.2, 0.15, 1.2, 0.02);
    }

    /** Lift-off cue when the rocket leaves the station again. */
    private static void takeoffEffects(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos center = controller.stationCenter();
        double x = center.getX() + 0.5;
        double y = center.getY() + 1.2;
        double z = center.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 1.4F);
        ControllerEffects.sendParticlesAround(level, center, ParticleTypes.CLOUD, x, y, z, 12, 1.4, 0.1, 1.4, 0.02);
        ControllerEffects.sendParticlesAround(level, center, ParticleTypes.FIREWORK,
                x, y + 1.0, z, 10, 0.4, 0.6, 0.4, 0.06);
    }
}
