package com.adastra.dyson;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Common configuration for the v0.21 systems. */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue REDSTONE_PIPE_THROUGHPUT = BUILDER
            .comment("FE/t throughput of a redstone energy pipe network.")
            .defineInRange("redstonePipeThroughput", 1_024, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue RESONANT_PIPE_THROUGHPUT = BUILDER
            .comment("FE/t throughput of a resonant energy pipe network.")
            .defineInRange("resonantPipeThroughput", 16_384, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue CRYO_PIPE_THROUGHPUT = BUILDER
            .comment("FE/t throughput of a cryo-solidified energy pipe network. Default 2,147,483,647 FE/t.")
            .defineInRange("cryoPipeThroughput", Integer.MAX_VALUE, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue CRYO_PIPE_BUFFER = BUILDER
            .comment("FE buffer stored in each cryo-solidified energy pipe segment. Default 100,000,000 FE.")
            .defineInRange("cryoPipeBuffer", 100_000_000, 0, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue LASER_RECEIVER_MAX_OUTPUT = BUILDER
            .comment("Default FE/t output cap of a single laser receiver.")
            .defineInRange("laserReceiverMaxOutput", 4_096, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue ADVANCED_LASER_RECEIVER_MAX_OUTPUT = BUILDER
            .comment("Default FE/t output cap of a single advanced laser receiver (5x5x5). Default 200,000,000 FE/t.")
            .defineInRange("advancedLaserReceiverMaxOutput", 200_000_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue ROCKET_FUEL_CAPACITY = BUILDER
            .comment("Fuel tank size (mB) of a freshly assembled launch vehicle.")
            .defineInRange("rocketFuelCapacity", 4_000, 1, 1_000_000);
    public static final ModConfigSpec.IntValue ROCKET_CARGO_FUEL_CAPACITY = BUILDER
            .comment("Cargo fuel tank size (mB) of a launch vehicle: extra rocket fuel shipped to the space station as cargo (0 disables).")
            .defineInRange("rocketCargoFuelCapacity", 8_000, 0, 1_000_000);
    public static final ModConfigSpec.IntValue STATION_FUEL_CAPACITY = BUILDER
            .comment("Cargo fuel tank size (mB) of a space station receiving module (fuel shipped by launch vehicles). Applied to existing receivers on the next tick.")
            .defineInRange("stationFuelCapacity", 16_000, 1, 1_000_000);
    public static final ModConfigSpec.IntValue ROCKET_FUEL_PER_FRAME = BUILDER
            .comment("mB of advanced rocket fuel consumed per frame module carried.")
            .defineInRange("rocketFuelPerFrame", 1_000, 0, 1_000_000);
    public static final ModConfigSpec.IntValue ROCKET_FUEL_PER_SAIL = BUILDER
            .comment("mB of advanced rocket fuel consumed per solar sail module carried.")
            .defineInRange("rocketFuelPerSail", 500, 0, 1_000_000);
    public static final ModConfigSpec.IntValue RING_FRAME_LAUNCH_FUEL = BUILDER
            .comment("mB of rocket fuel consumed by the launch matrix per payload module (frame or sail) deployed (0 disables).")
            .defineInRange("ringLaunchFuelPerFrame", 250, 0, 100_000);
    public static final ModConfigSpec.IntValue TURNTABLE_ROTATE_ENERGY = BUILDER
            .comment("FE consumed by the maglev turntable per 90 degrees of rotation (180 degrees costs twice; 0 disables).")
            .defineInRange("turntableRotateEnergy", 200, 0, 1_000_000);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }
}
