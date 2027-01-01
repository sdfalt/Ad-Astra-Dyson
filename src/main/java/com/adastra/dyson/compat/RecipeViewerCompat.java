package com.adastra.dyson.compat;

import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.compat.emi.EmiCompat;
import com.adastra.dyson.compat.jei.JeiCompat;
import com.adastra.dyson.multiblock.MultiblockType;
import net.neoforged.fml.ModList;

/**
 * Recipe-viewer abstraction used by the machine / controller screens: prefers JEI when loaded and
 * falls back to EMI, so clicking the progress bar and the "click to view recipes" hint work with
 * either viewer (or both installed). Each viewer class is only touched inside its own
 * {@code ModList.isLoaded} guard so absent optional mods are never linked.
 */
public final class RecipeViewerCompat {
    private RecipeViewerCompat() {
    }

    /** True when JEI or EMI is installed. */
    public static boolean isAvailable() {
        return ModList.get().isLoaded("jei") || ModList.get().isLoaded("emi");
    }

    /** Opens the recipe view of the recipes a multiblock structure makes. */
    public static boolean openStructureRecipes(MultiblockType type) {
        if (ModList.get().isLoaded("jei") && JeiCompat.openStructureRecipes(type)) {
            return true;
        }
        return ModList.get().isLoaded("emi") && EmiCompat.openStructureRecipes(type);
    }

    /** Opens the recipe view of the recipes a single-block machine produces. */
    public static boolean openMachineRecipes(MachineBlock.Kind kind) {
        if (ModList.get().isLoaded("jei") && JeiCompat.openMachineRecipes(kind)) {
            return true;
        }
        return ModList.get().isLoaded("emi") && EmiCompat.openMachineRecipes(kind);
    }
}
