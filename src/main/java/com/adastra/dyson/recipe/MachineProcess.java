package com.adastra.dyson.recipe;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Locale;

/**
 * One machine or multiblock process: item/fluid inputs, item/fluid outputs, and the processing
 * time and energy draw (ticks and FE per tick).
 *
 * <p>This is the single data type shared by the runtime recipe table ({@link ProcessTable}), the
 * recipe-fill logic and the optional JEI/EMI integrations, so the numbers shown in a recipe viewer
 * are literally the numbers the machines execute.</p>
 */
public record MachineProcess(List<ItemStack> itemInputs, List<FluidStack> fluidInputs,
                             List<ItemStack> itemOutputs, List<FluidStack> fluidOutputs,
                             int ticks, int energyPerTick) {
    public static MachineProcess of(List<ItemStack> itemIn, List<FluidStack> fluidIn,
                                    List<ItemStack> itemOut, List<FluidStack> fluidOut,
                                    int ticks, int energyPerTick) {
        return new MachineProcess(List.copyOf(itemIn), List.copyOf(fluidIn),
                List.copyOf(itemOut), List.copyOf(fluidOut), ticks, energyPerTick);
    }

    /** True when this process has a positive duration and can show a stats line. */
    public boolean hasStats() {
        return ticks > 0;
    }

    /** Human-readable duration of this process: whole seconds when possible, else one decimal. */
    public String secondsText() {
        return secondsText(ticks);
    }

    /** Human-readable duration for a tick count: whole seconds when possible, else one decimal. */
    public static String secondsText(int ticks) {
        if (ticks % 20 == 0) {
            return (ticks / 20) + "s";
        }
        return String.format(Locale.ROOT, "%.1fs", ticks / 20.0);
    }
}
