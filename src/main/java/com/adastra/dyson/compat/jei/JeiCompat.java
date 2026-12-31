package com.adastra.dyson.compat.jei;

import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.multiblock.MultiblockType;

/**
 * Thin wrapper so {@code ControllerScreen} / {@code MachineScreen} can trigger the JEI recipe
 * view without linking JEI classes when JEI is not installed. Only called after
 * {@code ModList.isLoaded("jei")}.
 */
public final class JeiCompat {
    private JeiCompat() {
    }

    public static boolean openStructureRecipes(MultiblockType type) {
        return AdAstraJeiPlugin.openStructureRecipes(type);
    }

    /** Opens JEI's recipe screen showing the recipes a single-block machine produces. */
    public static boolean openMachineRecipes(MachineBlock.Kind kind) {
        return AdAstraJeiPlugin.openMachineRecipes(kind);
    }
}
