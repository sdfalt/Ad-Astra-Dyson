package com.adastra.dyson.world;

import com.adastra.dyson.Config;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.util.PayloadModules;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Cargo launches between the overworld and the space station dimension.
 *
 * <p>The launch vehicle is cargo-only: players cannot ride it. One launch carries either a single
 * orbital frame module or up to six solar sail modules, burns fuel per module and delivers the
 * cargo to a formed space station receiving module, which emits the modules onto its conveyor.
 * Launches are performed by the launch pad multiblock ({@code MultiblockType.LAUNCH_PAD}); this
 * class holds the shared checks and the delivery itself.</p>
 */
public final class SpaceStationHelper {
    /** Cargo rockets deliver to the solar station dimension (see {@link SolarStation}). */
    public static final ResourceKey<Level> STATION = SolarStation.DIMENSION;

    /** Outcome of a cargo launch check / attempt. */
    public enum LaunchResult {
        OK,
        NO_CARGO,
        WRONG_DIMENSION,
        NO_STATION,
        NO_FUEL,
        NO_RECEIVER,
        /** Receiving modules exist, but none is set to the launch pad's channel. */
        NO_RECEIVER_CHANNEL,
        /** The matching receiving module's cargo-fuel tank (plus queued fuel) is full. */
        RECEIVER_FUEL_FULL
    }

    private SpaceStationHelper() {
    }

    /** Fuel needed to launch the cargo currently loaded into the rocket (0 when empty). */
    public static int cargoFuelCost(int cargoCode) {
        if (cargoCode > 0) {
            return Math.abs(cargoCode) * Config.ROCKET_FUEL_PER_FRAME.get();
        }
        if (cargoCode < 0) {
            return Math.min(PayloadModules.ROCKET_MAX_SAILS, -cargoCode) * Config.ROCKET_FUEL_PER_SAIL.get();
        }
        return 0;
    }

    /**
     * Checks whether the loaded launch vehicle can lift off right now without changing anything.
     * {@code channel} is the cargo channel of the launch pad; only a station receiver on the same
     * channel can accept the cargo.
     */
    public static LaunchResult check(ServerLevel level, ItemStack rocket, int channel) {
        int code = rocket.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
        int cargoFuel = rocket.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
        if (code == 0 && cargoFuel <= 0) {
            return LaunchResult.NO_CARGO;
        }
        if (level.dimension() != Level.OVERWORLD) {
            return LaunchResult.WRONG_DIMENSION;
        }
        ServerLevel station = level.getServer().getLevel(STATION);
        if (station == null) {
            return LaunchResult.NO_STATION;
        }
        int cost = cargoFuelCost(code);
        int fuel = rocket.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0);
        if (fuel < cost) {
            return LaunchResult.NO_FUEL;
        }
        ControllerBlockEntity receiver = ControllerBlockEntity.findStationReceiver(station, channel);
        if (receiver == null) {
            return ControllerBlockEntity.hasStationReceiver(station)
                    ? LaunchResult.NO_RECEIVER_CHANNEL : LaunchResult.NO_RECEIVER;
        }
        if (cargoFuel > 0 && receiver.fuelSpace() <= 0) {
            return LaunchResult.RECEIVER_FUEL_FULL;
        }
        return LaunchResult.OK;
    }

    /**
     * Launches the loaded cargo from the overworld to the formed space station receiving module on
     * the launch pad's channel. Consumes fuel per carried module and clears the rocket cargo on
     * success.
     */
    public static LaunchResult launch(ServerLevel level, ItemStack rocket, int channel) {
        int code = rocket.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
        int cargoFuel = rocket.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
        LaunchResult result = check(level, rocket, channel);
        if (result != LaunchResult.OK) {
            return result;
        }
        ServerLevel station = level.getServer().getLevel(STATION);
        ControllerBlockEntity receiver = station == null ? null : ControllerBlockEntity.findStationReceiver(station, channel);
        if (receiver == null) {
            return LaunchResult.NO_RECEIVER;
        }
        int cost = cargoFuelCost(code);
        if (code != 0) {
            int payloadType = code > 0 ? PayloadModules.FRAME : PayloadModules.SAIL;
            receiver.enqueueRocketCargo(payloadType, Math.abs(code));
            rocket.set(ModComponents.ROCKET_CARGO.get(), 0);
        }
        if (cargoFuel > 0) {
            // Deliver what fits into the receiver's cargo-fuel tank; any excess stays in the vehicle
            // and is flown again on a later launch.
            int delivered = Math.min(cargoFuel, receiver.fuelSpace());
            if (delivered > 0) {
                receiver.enqueueRocketFuel(delivered);
                rocket.set(ModComponents.ROCKET_CARGO_FUEL.get(), cargoFuel - delivered);
            }
        }
        int fuel = rocket.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0);
        rocket.set(ModComponents.ROCKET_FUEL.get(), Math.max(0, fuel - cost));
        return LaunchResult.OK;
    }

    /** Translatable failure reason for a launch result; {@code rocket} supplies the fuel numbers. */
    public static Component failureMessage(LaunchResult result, ItemStack rocket, int channel) {
        return switch (result) {
            case NO_CARGO -> Component.translatable("message.ad_astra_dyson.rocket.no_cargo");
            case WRONG_DIMENSION -> Component.translatable("message.ad_astra_dyson.rocket.wrong_dimension");
            case NO_STATION -> Component.translatable("message.ad_astra_dyson.rocket.no_station");
            case NO_FUEL -> {
                int code = rocket.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
                int fuel = rocket.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0);
                yield Component.translatable("message.ad_astra_dyson.rocket.no_fuel", fuel, cargoFuelCost(code));
            }
            case NO_RECEIVER -> Component.translatable("message.ad_astra_dyson.rocket.no_receiver");
            case NO_RECEIVER_CHANNEL -> Component.translatable(
                    "message.ad_astra_dyson.rocket.no_receiver_channel", channel);
            case RECEIVER_FUEL_FULL -> Component.translatable(
                    "message.ad_astra_dyson.rocket.receiver_fuel_full");
            case OK -> Component.empty();
        };
    }

    /**
     * Success message for a completed launch; pass the cargo code and cargo fuel captured before
     * the launch.
     */
    public static Component launchedMessage(int cargoCode, int cargoFuel, int channel) {
        if (cargoCode == 0) {
            return Component.translatable("message.ad_astra_dyson.rocket.launched_fuel", cargoFuel, channel);
        }
        int payloadType = cargoCode > 0 ? PayloadModules.FRAME : PayloadModules.SAIL;
        int count = Math.abs(cargoCode);
        Component payload = Component.translatable(payloadType == PayloadModules.FRAME
                ? "item.ad_astra_dyson.orbital_frame_module" : "item.ad_astra_dyson.solar_sail_module");
        if (cargoFuel > 0) {
            return Component.translatable("message.ad_astra_dyson.rocket.launched_both", payload, count,
                    cargoFuel, channel);
        }
        return Component.translatable("message.ad_astra_dyson.rocket.launched", payload, count, channel);
    }
}
