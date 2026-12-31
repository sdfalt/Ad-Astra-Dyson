package com.adastra.dyson.util;

import com.adastra.dyson.registry.ModRegistry;
import net.minecraft.world.item.ItemStack;

/** A block entity that can hold one payload module (frame or sail) while it travels along rails. */
public interface PayloadHolder {
    ItemStack getPayload();

    void setPayload(ItemStack stack);

    default boolean canAcceptPayload(ItemStack stack) {
        return getPayload().isEmpty() && isPayload(stack);
    }

    static boolean isPayload(ItemStack stack) {
        return !stack.isEmpty() && (stack.is(ModRegistry.ORBITAL_FRAME_MODULE.get())
                || stack.is(ModRegistry.SOLAR_SAIL_MODULE.get()));
    }
}
