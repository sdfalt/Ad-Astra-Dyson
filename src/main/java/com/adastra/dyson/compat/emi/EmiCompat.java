package com.adastra.dyson.compat.emi;

import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.multiblock.MultiblockType;

/**
 * Thin wrapper so screens can open EMI's recipe view without linking EMI classes when EMI is not
 * installed. Only called after {@code ModList.isLoaded("emi")}.
 */
public final class EmiCompat {
    private EmiCompat() {
    }

    public static boolean openStructureRecipes(MultiblockType type) {
        return AdAstraEmiPlugin.openStructureRecipes(type);
    }

    /** Opens EMI's recipe category showing the recipes a single-block machine produces. */
    public static boolean openMachineRecipes(MachineBlock.Kind kind) {
        return AdAstraEmiPlugin.openMachineRecipes(kind);
    }
}
