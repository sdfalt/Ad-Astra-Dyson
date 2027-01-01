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
}
