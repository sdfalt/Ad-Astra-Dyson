package com.adastra.dyson.util;

import java.util.function.IntPredicate;

/**
 * Pure channel-allocation helper shared by launch pads and station receivers: pick the lowest
 * channel number (starting from 0) that is not occupied yet. Kept free of world access so the
 * self tests can cover it.
 */
public final class ChannelRules {
    private ChannelRules() {
    }

    /**
     * Returns the lowest value in {@code [0, maxInclusive]} for which {@code occupied} is false, or
     * -1 when every value in the range is occupied.
     */
    public static int firstFree(int maxInclusive, IntPredicate occupied) {
        for (int value = 0; value <= maxInclusive; value++) {
            if (!occupied.test(value)) {
                return value;
            }
        }
        return -1;
    }

    /**
     * Channel kept by a formed controller after a structure validation pass.
     *
     * <p>Every time the structure is newly built or rebuilt ({@code wasFormed == false}) the
     * controller starts from 0 and takes the lowest channel that is not occupied by another formed
     * controller of the same role. An already formed controller keeps its channel unless that
     * channel conflicts with another formed controller (e.g. a duplicate loaded from an older
     * save), in which case it is moved to the lowest free channel. When no free channel is left
     * ({@link #firstFree} returns -1) the current channel is kept.</p>
     */
    public static int assignOnFormation(int current, boolean wasFormed, boolean conflict,
                                        int maxInclusive, IntPredicate occupied) {
        if (wasFormed && !conflict) {
            return current;
        }
        int free = firstFree(maxInclusive, occupied);
        return free >= 0 ? free : current;
    }
}
