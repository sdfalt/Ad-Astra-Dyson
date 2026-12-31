package com.adastra.dyson.compat;

import com.adastra.dyson.recipe.MachineProcess;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Shared geometry and text of the machine-process recipe pages, used by both the JEI and the EMI
 * integration so the two viewers lay out the same inputs / arrow / outputs and print the same
 * "time · FE/t" line.
 *
 * <p>Inputs sit in two rows on the left (items at y 4, fluids at y 28), the arrow in the middle
 * and outputs on the right. The width is sized to the widest recipe of the category: at least
 * 3 input columns and 2 output columns, which keeps single-input categories at the original
 * 154 px.</p>
 */
public final class ProcessLayout {
    /** Distance between two neighbouring slots, horizontally and vertically. */
    public static final int SLOT = 20;
    /** Left / top padding of the first slot. */
    public static final int PAD = 4;
    /** Space taken by the progress arrow between the last input column and the first output column. */
    public static final int ARROW_WIDTH = 28;
    public static final int MIN_WIDTH = 154;
    /** Page height with the stats line (y 52) and without it. */
    public static final int HEIGHT_WITH_STATS = 64;
    public static final int HEIGHT_NO_STATS = 56;
    /** Y of the item row, the fluid row and the stats line. */
    public static final int ITEM_ROW_Y = 4;
    public static final int FLUID_ROW_Y = 28;
    public static final int ARROW_Y = 20;
    public static final int STATS_Y = 52;

    /** Width, arrow X and output X of a process page. */
    public record Box(int width, int arrowX, int outX) {
    }

    private ProcessLayout() {
    }

    public static Box of(int itemInputs, int fluidInputs, int itemOutputs, int fluidOutputs) {
        int inCols = Math.max(3, Math.max(itemInputs, fluidInputs));
        int outCols = Math.max(2, Math.max(itemOutputs, fluidOutputs));
        int arrowX = PAD + inCols * SLOT + 2;
        int outX = arrowX + ARROW_WIDTH;
        return new Box(Math.max(MIN_WIDTH, outX + outCols * SLOT + 20), arrowX, outX);
    }

    /** Box sized to the widest recipe of the given category. */
    public static Box forProcesses(List<MachineProcess> recipes) {
        int maxIn = 0;
        int maxOut = 0;
        for (MachineProcess recipe : recipes) {
            maxIn = Math.max(maxIn, Math.max(recipe.itemInputs().size(), recipe.fluidInputs().size()));
            maxOut = Math.max(maxOut, Math.max(recipe.itemOutputs().size(), recipe.fluidOutputs().size()));
        }
        return of(maxIn, 0, maxOut, 0);
    }

    /** Page height: the stats line needs the taller page. */
    public static int height(int ticks) {
        return ticks > 0 ? HEIGHT_WITH_STATS : HEIGHT_NO_STATS;
    }

    /** The shared "time · FE/t" line; callers skip drawing when {@code ticks <= 0}. */
    public static Component statsText(int ticks, int energyPerTick) {
        if (energyPerTick > 0) {
            return Component.translatable("jei.ad_astra_dyson.process.stats",
                    MachineProcess.secondsText(ticks), energyPerTick);
        }
        return Component.translatable("jei.ad_astra_dyson.process.stats_no_energy",
                MachineProcess.secondsText(ticks));
    }
}
