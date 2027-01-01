package com.adastra.dyson.util;

/**
 * Pure bookkeeping rules for the cargo fuel shipped to a space station receiving module: free tank
 * space, how much queued fuel unloads on touchdown and how much of a vehicle's cargo fuel fits
 * into the receiver. Kept free of world/fluid access so the self tests can cover the backpressure
 * cases (tank full, partially queued, capacity changes).
 */
public final class ReceiverFuelRules {
    private ReceiverFuelRules() {
    }

    /** Free capacity of a receiver tank after accounting for fuel still queued for unloading. */
    public static int space(int tankAmount, int tankCapacity, int queued) {
        return Math.max(0, tankCapacity - tankAmount - queued);
    }

    /** Amount of queued fuel that fits into the tank right now when the rocket unloads. */
    public static int unloadAmount(int queued, int tankAmount, int tankCapacity) {
        return Math.max(0, Math.min(queued, tankCapacity - tankAmount));
    }

    /** Cargo fuel a launch delivers to the receiver: what the vehicle carries, capped by free space. */
    public static int deliverable(int cargoFuel, int receiverSpace) {
        return Math.max(0, Math.min(cargoFuel, receiverSpace));
    }
}
