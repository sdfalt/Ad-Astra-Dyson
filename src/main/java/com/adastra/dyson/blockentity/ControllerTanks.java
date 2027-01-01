package com.adastra.dyson.blockentity;

import com.adastra.dyson.Config;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.util.ModEnergyStorage;
import com.adastra.dyson.util.PayloadModules;
import com.adastra.dyson.util.ReceiverFuelRules;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Energy buffer, fluid tanks and station-receiver cargo queue of a controller: created in the
 * block entity constructor and kept in one place so the block entity stays focused on state and
 * ticking.
 */
final class ControllerTanks {
    private ControllerTanks() {
    }

    /** Creates the internal FE buffer (external access only for the turntable's built-in FE port). */
    static ModEnergyStorage createEnergy(ControllerBlockEntity c, MultiblockType.Kind kind) {
        int capacity = kind == MultiblockType.Kind.ADVANCED_LASER_RECEIVER
                ? ControllerBlockEntity.ADVANCED_ENERGY_CAPACITY : ControllerBlockEntity.ENERGY_CAPACITY;
        ModEnergyStorage storage = new ModEnergyStorage(capacity, capacity, capacity)
                .external(false, false)
                .onChange(c::setChanged);
        if (kind == MultiblockType.Kind.TURNTABLE) {
            storage.external(true, false);
        }
        return storage;
    }

    /** Creates the kind-specific fluid tanks (fuel tower H2/O2, rocket fuel tank for tower/matrix/pad/receiver). */
    static void initFluidTanks(ControllerBlockEntity c, MultiblockType.Kind kind) {
        if (kind == MultiblockType.Kind.FUEL_TOWER) {
            c.h2Tank = new FluidTank(2_000, f -> f.getFluid() == ModFluids.LIQUID_HYDROGEN.source()) {
                @Override
                protected void onContentsChanged() {
                    c.setChanged();
                }
            };
            c.o2Tank = new FluidTank(2_000, f -> f.getFluid() == ModFluids.LIQUID_OXYGEN.source()) {
                @Override
                protected void onContentsChanged() {
                    c.setChanged();
                }
            };
        }
        // The fuel tower produces rocket fuel; the launch matrix and launch pad burn / dispense it;
        // the station receiver collects cargo fuel shipped by launch vehicles and outputs it.
        if (kind == MultiblockType.Kind.FUEL_TOWER || kind == MultiblockType.Kind.LAUNCH_MATRIX
                || kind == MultiblockType.Kind.LAUNCH_PAD || kind == MultiblockType.Kind.STATION_RECEIVER) {
            int tankCapacity = kind == MultiblockType.Kind.STATION_RECEIVER
                    ? Config.STATION_FUEL_CAPACITY.get() : 8_000;
            c.fuelTank = new FluidTank(tankCapacity, f -> f.getFluid() == ModFluids.ROCKET_FUEL.source()) {
                @Override
                protected void onContentsChanged() {
                    c.setChanged();
                }
            };
        }
    }

    /** Free cargo-fuel capacity of a station receiver (tank space minus fuel still queued for unloading). */
    static int fuelSpace(ControllerBlockEntity c) {
        if (c.fuelTank == null) {
            return 0;
        }
        return ReceiverFuelRules.space(c.fuelTank.getFluidAmount(), c.fuelTank.getCapacity(), c.inboundFuel);
    }

    static int inboundCargoCount(ControllerBlockEntity c) {
        return c.inboundCargo.size();
    }

    static int inboundFuel(ControllerBlockEntity c) {
        return c.inboundFuel;
    }

    /** Queues cargo fuel (mB) delivered by a cargo launch vehicle; it unloads into the tank on touchdown. */
    static void enqueueRocketFuel(ControllerBlockEntity c, int amount) {
        if (amount <= 0 || c.type().kind != MultiblockType.Kind.STATION_RECEIVER) {
            return;
        }
        c.inboundFuel += amount;
        if (c.arrivalTicks <= 0) {
            c.arrivalTicks = ControllerBlockEntity.ARRIVAL_ANIMATION_TICKS;
            c.syncToClient();
        }
        c.setChanged();
    }

    /** Queues payload modules delivered by a cargo launch vehicle; the station receiver emits them onto the belt. */
    static void enqueueRocketCargo(ControllerBlockEntity c, int payloadType, int count) {
        ItemStack template = PayloadModules.stackFor(payloadType);
        for (int i = 0; i < count; i++) {
            c.inboundCargo.add(template.copyWithCount(1));
        }
        // Start the arrival animation (descent, unload dwell, return flight) on the receiving module.
        if (c.arrivalTicks <= 0) {
            c.arrivalTicks = ControllerBlockEntity.ARRIVAL_ANIMATION_TICKS;
            c.syncToClient();
        }
        c.setChanged();
    }
}
