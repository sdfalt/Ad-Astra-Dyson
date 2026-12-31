package com.adastra.dyson.util;

import com.adastra.dyson.registry.ModRegistry;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

/**
 * Physical layouts of the two payload modules carried by the heavy-load track.
 *
 * <p>Local coordinates: x = width (0..2), y = height, z = length (0..len-1) with +Z being the
 * travel direction. Frame module 3x3x6: 32 Special Steel Frames (8 per end ring + 4 corner rails
 * x 4 inner slices) and 6 Cryo-Infused Energy Pipes down the centre. Sail module 3x1x3: 4 Lightweight
 * Sail Frames on the corners, 4 Solar Sail Membranes on the edges and 1 Sail Energy Core in the middle.</p>
 */
public final class PayloadModules {
    public static final int FRAME = 0;
    public static final int SAIL = 1;
    /** Cargo capacity of one launch vehicle launch: 1 frame module or 6 solar sail modules. */
    public static final int ROCKET_MAX_FRAMES = 1;
    public static final int ROCKET_MAX_SAILS = 6;

    public record Cell(int x, int y, int z, Block block) {
    }

    private static List<Cell> frameCells;
    private static List<Cell> sailCells;

    private PayloadModules() {
    }

    /** 0 = orbital frame module, 1 = solar sail module, -1 = not a payload item. */
    public static int typeOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return -1;
        }
        if (stack.is(ModRegistry.ORBITAL_FRAME_MODULE.get())) {
            return FRAME;
        }
        if (stack.is(ModRegistry.SOLAR_SAIL_MODULE.get())) {
            return SAIL;
        }
        return -1;
    }

    public static ItemStack stackFor(int type) {
        return new ItemStack(type == SAIL ? ModRegistry.SOLAR_SAIL_MODULE.get()
                : ModRegistry.ORBITAL_FRAME_MODULE.get());
    }

    /**
     * All raw materials returned when a payload module is dismantled with the payload dismantler.
     * Matches the assembler recipes exactly: frame = 32 Special Steel Frames + 6 Cryo-Infused
     * Energy Pipes; sail = 4 Lightweight Sail Frames + 4 Solar Sail Membranes + 1 Sail Energy Core.
     */
    public static List<ItemStack> materialsFor(int type) {
        List<ItemStack> result = new ArrayList<>();
        if (type == SAIL) {
            result.add(new ItemStack(ModRegistry.LIGHTWEIGHT_SAIL_FRAME.get(), 4));
            result.add(new ItemStack(ModRegistry.SOLAR_SAIL_MEMBRANE.get(), 4));
            result.add(new ItemStack(ModRegistry.SAIL_ENERGY_CORE.get(), 1));
        } else {
            result.add(new ItemStack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 32));
            result.add(new ItemStack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 6));
        }
        return result;
    }

    public static float offsetX(int type) {
        return -1.5F;
    }

    /** Local z of cell 0 relative to the module centre, so the module is centred on the entity. */
    public static float offsetZ(int type) {
        return type == SAIL ? -1.5F : -3.0F;
    }

    public static List<Cell> layout(int type) {
        if (type == SAIL) {
            if (sailCells == null) {
                sailCells = buildSail();
            }
            return sailCells;
        }
        if (frameCells == null) {
            frameCells = buildFrame();
        }
        return frameCells;
    }

    private static List<Cell> buildFrame() {
        List<Cell> cells = new ArrayList<>();
        Block frame = ModRegistry.SPECIAL_STEEL_FRAME.get();
        Block pipe = ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get();
        for (int z = 0; z < 6; z++) {
            for (int y = 0; y < 3; y++) {
                for (int x = 0; x < 3; x++) {
                    boolean centre = x == 1 && y == 1;
                    if (centre) {
                        cells.add(new Cell(x, y, z, pipe));
                        continue;
                    }
                    boolean endRing = z == 0 || z == 5;
                    boolean corner = (x == 0 || x == 2) && (y == 0 || y == 2);
                    if (endRing || corner) {
                        cells.add(new Cell(x, y, z, frame));
                    }
                }
            }
        }
        return List.copyOf(cells);
    }

    private static List<Cell> buildSail() {
        List<Cell> cells = new ArrayList<>();
        Block frame = ModRegistry.LIGHTWEIGHT_SAIL_FRAME.get();
        Block membrane = ModRegistry.SOLAR_SAIL_MEMBRANE.get();
        Block core = ModRegistry.SAIL_ENERGY_CORE.get();
        for (int z = 0; z < 3; z++) {
            for (int x = 0; x < 3; x++) {
                if (x == 1 && z == 1) {
                    cells.add(new Cell(x, 0, z, core));
                } else if (x == 1 || z == 1) {
                    cells.add(new Cell(x, 0, z, membrane));
                } else {
                    cells.add(new Cell(x, 0, z, frame));
                }
            }
        }
        return List.copyOf(cells);
    }
}
