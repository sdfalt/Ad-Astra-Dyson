package com.adastra.dyson.util;

/**
 * Pure launch-condition rules for the launch pad: when the docked launch vehicle counts as full of
 * payload modules and/or full of cargo fuel. Kept free of world/registry access so the self tests
 * can cover every mode.
 */
public final class LaunchRules {
    /** Launch when the payload modules are full (1 frame module or 6 solar sail modules). */
    public static final int MODE_PAYLOAD_FULL = 0;
    /** Launch when the cargo fuel tank is full. */
    public static final int MODE_FUEL_FULL = 1;
    /** Launch when both the payload modules and the cargo fuel are full. */
    public static final int MODE_BOTH_FULL = 2;
    public static final int MODE_COUNT = 3;
    public static final int DEFAULT_MODE = MODE_PAYLOAD_FULL;

    private LaunchRules() {
    }

    /** Clamps a stored mode to a valid index, falling back to {@link #DEFAULT_MODE}. */
    public static int clampMode(int mode) {
        return mode < 0 || mode >= MODE_COUNT ? DEFAULT_MODE : mode;
    }

    /** Next mode in the cycle (payload full -> fuel full -> both full -> payload full). */
    public static int nextMode(int mode) {
        return (clampMode(mode) + 1) % MODE_COUNT;
    }

    /** Translatable short name of a launch condition mode (button label). */
    public static String modeLabelKey(int mode) {
        return switch (clampMode(mode)) {
            case MODE_FUEL_FULL -> "gui.ad_astra_dyson.launch_pad.mode.fuel";
            case MODE_BOTH_FULL -> "gui.ad_astra_dyson.launch_pad.mode.both";
            default -> "gui.ad_astra_dyson.launch_pad.mode.payload";
        };
    }

    /** Translatable full sentence of a launch condition mode (side info panel / tooltips). */
    public static String modeFullKey(int mode) {
        return switch (clampMode(mode)) {
            case MODE_FUEL_FULL -> "gui.ad_astra_dyson.launch_pad.mode.full.fuel";
            case MODE_BOTH_FULL -> "gui.ad_astra_dyson.launch_pad.mode.full.both";
            default -> "gui.ad_astra_dyson.launch_pad.mode.full.payload";
        };
    }

    /** True when the cargo code means a full payload load (1 frame module or 6 solar sails). */
    public static boolean isPayloadFull(int cargoCode) {
        if (cargoCode > 0) {
            return cargoCode >= PayloadModules.ROCKET_MAX_FRAMES;
        }
        if (cargoCode < 0) {
            return -cargoCode >= PayloadModules.ROCKET_MAX_SAILS;
        }
        return false;
    }

    /** True when the cargo fuel tank is full; a disabled tank (capacity &lt;= 0) counts as full. */
    public static boolean isFuelFull(int cargoFuel, int capacity) {
        return capacity <= 0 || cargoFuel >= capacity;
    }

    /**
     * True when a vehicle carrying {@code cargoCode} payload modules and {@code cargoFuel} mB of
     * cargo fuel satisfies the selected launch mode. With the cargo fuel tank disabled
     * ({@code capacity <= 0}) the fuel modes fall back to requiring a full payload load.
     */
    public static boolean isLaunchReady(int mode, int cargoCode, int cargoFuel, int capacity) {
        boolean payloadFull = isPayloadFull(cargoCode);
        return switch (clampMode(mode)) {
            case MODE_FUEL_FULL -> capacity > 0 ? cargoFuel >= capacity : payloadFull;
            case MODE_BOTH_FULL -> payloadFull && isFuelFull(cargoFuel, capacity);
            default -> payloadFull;
        };
    }
}
