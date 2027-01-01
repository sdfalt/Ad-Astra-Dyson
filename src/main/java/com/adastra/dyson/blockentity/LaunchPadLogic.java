package com.adastra.dyson.blockentity;

import com.adastra.dyson.Config;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.entity.RocketCollisionEntity;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.LaunchRules;
import com.adastra.dyson.world.SpaceStationHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Launch pad: loads and launches the docked launch vehicle. It pulls rocket fuel from the fluid
 * input hatch into its own tank, tops up the docked vehicle's propellant tank and fills its cargo
 * fuel tank (extra fuel shipped to the space station), accepts a vehicle from the item input hatch
 * (or a right-click / the GUI slot), loads payload modules delivered by the conveyor through the
 * back 3x3 orbital docking port (or module items from the item input hatch / a right-click)
 * straight into the vehicle. Once the vehicle satisfies the selected launch condition (full payload,
 * full cargo fuel, or both; see {@link LaunchRules}) with enough propellant it counts down and
 * delivers the cargo to the station receiving module on the pad's channel.
 */
final class LaunchPadLogic implements ControllerLogic {
    /** FE consumed by the launch pad per launch. */
    static final int LAUNCH_COST = 2_000;
    /** Countdown length of the launch pad in ticks (5 seconds). */
    static final int COUNTDOWN_TICKS = 100;
    /** Ticks between checks whether the parked rocket's collision entity exists. */
    private static final int COLLISION_CHECK_INTERVAL = 5;
    private int collisionCheck;

    @Override
    public void tick(ControllerBlockEntity controller, ServerLevel level) {
        if (!controller.formed) {
            if (controller.progress != 0 || controller.maxProgress != 1) {
                controller.progress = 0;
                controller.maxProgress = 1;
                controller.setChanged();
            }
            if (controller.liftTicks > 0) {
                controller.liftTicks = 0;
                controller.syncToClient();
            }
            return;
        }
        // Keep the invisible collision box of the parked rocket in sync (spawns it when a vehicle is
        // docked and the pad is idle; the entity removes itself as soon as the rocket lifts off).
        if (++collisionCheck >= COLLISION_CHECK_INTERVAL) {
            collisionCheck = 0;
            if (controller.hasParkedRocket()) {
                ensureCollisionEntity(controller, level);
            }
        }
        // Lift-off animation timer (ascent, in-flight gap, landing). The client renderer interpolates
        // the motion from its own clock, so only the start (launch) and the end are synced.
        if (controller.liftTicks > 0) {
            controller.liftTicks--;
            if (controller.liftTicks == 0) {
                controller.syncToClient();
                landingEffects(controller, level);
            } else {
                liftTrail(controller, level);
            }
        }
        controller.pullEnergy();
        BlockPos pos = controller.getBlockPos();
        // 1. rocket fuel from the fluid input hatch into the pad tank.
        FluidTank fuelTank = controller.fuelTank;
        controller.pullFluidFromInputs(ModFluids.ROCKET_FUEL.source(), fuelTank);
        // 2. take a launch vehicle from the item input hatch when the pad is empty.
        if (controller.rocket.getStackInSlot(0).isEmpty()) {
            for (HatchBlockEntity hatch : controller.hatchesOf(HatchKind.ITEM_INPUT)) {
                ItemStackHandler handler = hatch.items();
                for (int i = 0; i < handler.getSlots(); i++) {
                    ItemStack slot = handler.getStackInSlot(i);
                    if (slot.is(ModRegistry.LAUNCH_VEHICLE.get())) {
                        controller.rocket.setStackInSlot(0, handler.extractItem(i, 1, false));
                        break;
                    }
                }
                if (!controller.rocket.getStackInSlot(0).isEmpty()) {
                    break;
                }
            }
        }
        // 2b. load payload module items from the item input hatch into the docked vehicle.
        if (!controller.rocket.getStackInSlot(0).isEmpty()) {
            for (HatchBlockEntity hatch : controller.hatchesOf(HatchKind.ITEM_INPUT)) {
                ItemStackHandler handler = hatch.items();
                for (int i = 0; i < handler.getSlots(); i++) {
                    ItemStack slot = handler.getStackInSlot(i);
                    if (!controller.canLoadIntoRocket(slot)) {
                        continue;
                    }
                    ItemStack taken = handler.extractItem(i, 1, false);
                    if (!taken.isEmpty()) {
                        ItemStack leftover = controller.acceptPayload(taken);
                        if (!leftover.isEmpty()) {
                            // The vehicle stopped accepting (should not happen after the check above);
                            // return the module to the hatch instead of voiding it.
                            ItemStack back = handler.insertItem(i, leftover, false);
                            if (!back.isEmpty()) {
                                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0,
                                        pos.getZ() + 0.5, back);
                            }
                        }
                    }
                }
            }
        }
        // 3. refuel the docked launch vehicle from the pad tank: first its own propellant tank up to
        // capacity, then its cargo fuel tank (fuel shipped to the space station, separate from the
        // propellant spent on launching).
        ItemStack stack = controller.rocket.getStackInSlot(0);
        // While the vehicle is away on its lift-off / return flight it is not at the pad, so it is
        // only refuelled once it has landed back (liftTicks == 0).
        if (!stack.isEmpty() && fuelTank != null && fuelTank.getFluidAmount() > 0 && controller.liftTicks == 0) {
            int capacity = Config.ROCKET_FUEL_CAPACITY.get();
            int fuel = stack.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0);
            if (fuel < capacity) {
                int transfer = Math.min(capacity - fuel, fuelTank.getFluidAmount());
                if (transfer > 0) {
                    fuelTank.drain(transfer, IFluidHandler.FluidAction.EXECUTE);
                    stack.set(ModComponents.ROCKET_FUEL.get(), fuel + transfer);
                    controller.rocket.setStackInSlot(0, stack);
                }
            }
            int cargoCapacity = Config.ROCKET_CARGO_FUEL_CAPACITY.get();
            int cargoFuel = stack.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
            if (cargoFuel < cargoCapacity && fuelTank.getFluidAmount() > 0) {
                int transfer = Math.min(cargoCapacity - cargoFuel, fuelTank.getFluidAmount());
                if (transfer > 0) {
                    fuelTank.drain(transfer, IFluidHandler.FluidAction.EXECUTE);
                    stack.set(ModComponents.ROCKET_CARGO_FUEL.get(), cargoFuel + transfer);
                    controller.rocket.setStackInSlot(0, stack);
                }
            }
        }
        // 4. countdown: abort if the vehicle, its cargo or the launch condition goes away,
        // otherwise launch at the end.
        if (controller.progress > 0) {
            int countdownCargo = stack.isEmpty() ? 0 : stack.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
            int countdownFuel = stack.isEmpty() ? 0 : stack.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
            if (stack.isEmpty()
                    || (countdownCargo == 0 && countdownFuel <= 0)
                    || !LaunchRules.isLaunchReady(controller.launchMode(), countdownCargo, countdownFuel,
                    Config.ROCKET_CARGO_FUEL_CAPACITY.get())) {
                controller.progress = 0;
                controller.maxProgress = 1;
                controller.setChanged();
                return;
            }
            controller.progress++;
            countdownEffects(controller, level, controller.progress, controller.maxProgress);
            if (controller.progress < controller.maxProgress) {
                controller.setChanged();
                return;
            }
            controller.progress = 0;
            controller.maxProgress = 1;
            if (controller.energy.getEnergyStored() >= LAUNCH_COST
                    && SpaceStationHelper.check(level, stack, controller.channel()) == SpaceStationHelper.LaunchResult.OK) {
                int cargoCode = stack.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
                int cargoFuel = stack.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
                if (SpaceStationHelper.launch(level, stack, controller.channel()) == SpaceStationHelper.LaunchResult.OK) {
                    int deliveredFuel = cargoFuel - stack.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
                    controller.energy.extractInternal(LAUNCH_COST, false);
                    controller.rocket.setStackInSlot(0, stack);
                    controller.liftTicks = ControllerBlockEntity.LIFT_ANIMATION_TICKS;
                    controller.syncToClient();
                    playLaunchEffects(controller, level);
                    Component message = SpaceStationHelper.launchedMessage(cargoCode, deliveredFuel,
                            controller.channel());
                    for (ServerPlayer player : level.players()) {
                        if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 48.0 * 48.0) {
                            player.displayClientMessage(message, true);
                        }
                    }
                }
            }
            controller.setChanged();
            return;
        }
        // 5. start the countdown once the docked vehicle satisfies the launch condition (payload
        // full / fuel full / both full) and everything else is ready.
        int cargo = stack.isEmpty() ? 0 : stack.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
        int cargoFuel = stack.isEmpty() ? 0 : stack.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
        if (stack.isEmpty() || controller.energy.getEnergyStored() < LAUNCH_COST
                || !LaunchRules.isLaunchReady(controller.launchMode(), cargo, cargoFuel,
                Config.ROCKET_CARGO_FUEL_CAPACITY.get())
                || SpaceStationHelper.check(level, stack, controller.channel()) != SpaceStationHelper.LaunchResult.OK) {
            return;
        }
        controller.progress = 1;
        controller.maxProgress = COUNTDOWN_TICKS;
        controller.setChanged();
        // Countdown start cue: a short power-up hum at the pad centre.
        BlockPos center = controller.launchPadCenter();
        level.playSound(null, center, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 1.0F, 1.3F);
    }

    /**
     * Makes sure exactly one collision entity stands at the pad centre for this controller
     * (duplicates or stale boxes from an older save are discarded).
     */
    private static void ensureCollisionEntity(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos center = controller.launchPadCenter();
        double x = center.getX() + 0.5;
        double y = center.getY() + 1.0;
        double z = center.getZ() + 0.5;
        double reach = RocketCollisionEntity.HALF_WIDTH + 0.2;
        AABB area = new AABB(x - reach, y - 0.2, z - reach, x + reach, y + 1.0, z + reach);
        BlockPos controllerPos = controller.getBlockPos();
        boolean found = false;
        for (RocketCollisionEntity entity : level.getEntitiesOfClass(RocketCollisionEntity.class, area)) {
            if (!controllerPos.equals(entity.controllerPos())) {
                continue;
            }
            if (found) {
                entity.discard();
            } else {
                found = true;
            }
        }
        if (!found) {
            level.addFreshEntity(new RocketCollisionEntity(level, controllerPos, center));
        }
    }

    /**
     * Flame and smoke trail that follows the rocket during the ascent and the landing descent;
     * nothing is emitted while the rocket is away in flight.
     */
    private static void liftTrail(ControllerBlockEntity controller, ServerLevel level) {
        double elapsed = ControllerBlockEntity.LIFT_ANIMATION_TICKS - controller.liftTicks;
        double rise;
        if (elapsed < ControllerBlockEntity.LIFT_ASCENT_TICKS) {
            rise = ControllerBlockEntity.liftRise(elapsed);
        } else if (elapsed < ControllerBlockEntity.LIFT_ASCENT_TICKS + ControllerBlockEntity.LIFT_AWAY_TICKS) {
            return;
        } else {
            rise = ControllerBlockEntity.liftLandingRise(
                    elapsed - ControllerBlockEntity.LIFT_ASCENT_TICKS - ControllerBlockEntity.LIFT_AWAY_TICKS);
        }
        BlockPos center = controller.launchPadCenter();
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

    /** Touchdown cue when the reusable rocket lands back on the pad: heavy thud and a dust ring. */
    private static void landingEffects(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos center = controller.launchPadCenter();
        double x = center.getX() + 0.5;
        double y = center.getY() + 1.05;
        double z = center.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.7F, 0.6F);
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

    /** Smoke while the countdown runs, with a stronger flame/smoke plume during the last second. */
    private static void countdownEffects(ControllerBlockEntity controller, ServerLevel level, int progress, int maxProgress) {
        boolean ignition = progress > maxProgress - 20;
        if (!ignition && progress % 4 != 0) {
            return;
        }
        BlockPos center = controller.launchPadCenter();
        double x = center.getX() + 0.5;
        double y = center.getY() + 1.0;
        double z = center.getZ() + 0.5;
        ControllerEffects.sendParticlesAround(level, center, ParticleTypes.CLOUD,
                x + (level.random.nextDouble() - 0.5) * 1.6, y, z + (level.random.nextDouble() - 0.5) * 1.6,
                ignition ? 3 : 1, 0.05, 0.05, 0.05, 0.01);
        if (ignition) {
            ControllerEffects.sendParticlesAround(level, center, ParticleTypes.FLAME,
                    x + (level.random.nextDouble() - 0.5) * 1.2, y + 0.1, z + (level.random.nextDouble() - 0.5) * 1.2,
                    1, 0.05, 0.05, 0.05, 0.01);
        }
    }

    /** A newly loaded payload module restarts the pad countdown so all arriving modules make the flight. */
    static void restartCountdown(ControllerBlockEntity controller) {
        if (controller.progress > 0) {
            controller.progress = 1;
            controller.maxProgress = COUNTDOWN_TICKS;
        }
        controller.setChanged();
    }

    /**
     * Launch pad status shown in the GUI: 0 no vehicle, 1 ready, 2 no cargo, 3 wrong dimension,
     * 4 space station not loaded, 5 not enough fuel, 6 no station receiving module,
     * 7 no receiving module on this pad's channel, 8 the receiver's cargo-fuel tank is full,
     * 9 waiting for a full payload load, 10 waiting for full cargo fuel, 11 waiting for both.
     */
    static int status(ServerLevel level, ItemStack stack, int channel, int mode) {
        if (stack.isEmpty()) {
            return 0;
        }
        int cargo = stack.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
        int cargoFuel = stack.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
        int fuelCapacity = Config.ROCKET_CARGO_FUEL_CAPACITY.get();
        boolean payloadFull = LaunchRules.isPayloadFull(cargo);
        boolean fuelFull = fuelCapacity <= 0 || cargoFuel >= fuelCapacity;
        switch (LaunchRules.clampMode(mode)) {
            case LaunchRules.MODE_PAYLOAD_FULL -> {
                if (!payloadFull) {
                    return cargo == 0 ? 2 : 9;
                }
            }
            case LaunchRules.MODE_FUEL_FULL -> {
                if (fuelCapacity > 0 && !fuelFull) {
                    return 10;
                }
                if (fuelCapacity <= 0 && !payloadFull) {
                    return cargo == 0 ? 2 : 9;
                }
            }
            case LaunchRules.MODE_BOTH_FULL -> {
                if (!payloadFull) {
                    return cargo == 0 ? 2 : 9;
                }
                if (!fuelFull) {
                    return 10;
                }
            }
            default -> {
            }
        }
        return switch (SpaceStationHelper.check(level, stack, channel)) {
            case OK -> 1;
            case NO_CARGO -> 2;
            case WRONG_DIMENSION -> 3;
            case NO_STATION -> 4;
            case NO_FUEL -> 5;
            case NO_RECEIVER -> 6;
            case NO_RECEIVER_CHANNEL -> 7;
            case RECEIVER_FUEL_FULL -> 8;
        };
    }

    /** Smoke, flame and firework particles plus a rocket launch sound when the pad lifts off. */
    private static void playLaunchEffects(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos pos = controller.launchPadCenter();
        double x = pos.getX() + 0.5;
        double y = pos.getY() + 1.0;
        double z = pos.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 2.0F, 0.7F);
        for (int i = 0; i < 20; i++) {
            double ox = (level.random.nextDouble() - 0.5) * 2.4;
            double oz = (level.random.nextDouble() - 0.5) * 2.4;
            double oy = level.random.nextDouble() * 3.0;
            ControllerEffects.sendParticlesAround(level, pos, ParticleTypes.LARGE_SMOKE,
                    x + ox, y + oy, z + oz, 1, 0.0, 0.04, 0.0, 0.01);
            ControllerEffects.sendParticlesAround(level, pos, ParticleTypes.FLAME,
                    x + ox * 0.5, y + oy * 0.5, z + oz * 0.5, 1, 0.0, 0.02, 0.0, 0.005);
        }
        ControllerEffects.sendParticlesAround(level, pos, ParticleTypes.FIREWORK,
                x, y + 2.5, z, 24, 0.5, 0.5, 0.5, 0.08);
    }
}
