package com.adastra.dyson.multiblock;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.block.HatchBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Turns a {@link MultiblockType} into the concrete list of blocks a player has to build.
 *
 * <p>The layout follows {@link MultiblockValidator}: the controller sits at the bottom-centre of
 * the front face (local 0,0,0), the box spans {@code width} along the controller's right vector,
 * {@code depth} in front of it and {@code height} up. The blueprint contains the controller, the
 * full casing shell, the required functional components and the required hatches; the interior
 * stays air. Layouts are cached in the canonical NORTH orientation and mapped to the requested
 * facing on demand.</p>
 */
public final class MultiblockBlueprint {
    /** One block of a blueprint, relative to the controller cell (canonical NORTH orientation). */
    public record Cell(int x, int y, int z, BlockState state) {
    }

    /** One block of a placed projection: world position, state and layer (0 = bottom). */
    public record PlannedBlock(BlockPos pos, BlockState state, int layer) {
    }

    private static final Map<MultiblockType, List<Cell>> CACHE = new EnumMap<>(MultiblockType.class);

    private MultiblockBlueprint() {
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(AdAstraDyson.id(id));
    }

    /**
     * Structures that involve launching, landing or assembling rockets are built without a roof:
     * the launch pad, launch matrix, assembly table and station receiving module leave the whole
     * top layer open (so rockets can lift off / land and so every wall block stays connected down
     * to the station's coronal alloy deck instead of floating above the hollow interior).
     */
    public static boolean openTop(MultiblockType type) {
        return switch (type) {
            case LAUNCH_PAD, LAUNCH_MATRIX, ADVANCED_ENGINEER_ASSEMBLY_TABLE, SPACE_STATION_RECEIVER -> true;
            default -> false;
        };
    }

    /** Canonical blueprint (controller facing NORTH, controller at 0,0,0). */
    public static List<Cell> blueprint(MultiblockType type) {
        List<Cell> cached = CACHE.get(type);
        if (cached == null) {
            cached = build(type);
            CACHE.put(type, cached);
        }
        return cached;
    }

    private static List<Cell> build(MultiblockType type) {
        int w = type.width;
        int d = type.depth;
        int h = type.height;
        // canonical orientation: facing NORTH (stepZ = -1), right = EAST (stepX = +1)
        List<BlockPos> shellCells = new ArrayList<>();
        List<BlockPos> interiorCells = new ArrayList<>();
        Map<BlockPos, BlockState> placed = new LinkedHashMap<>();
        Block controllerBlock = block(type.controllerId);
        placed.put(BlockPos.ZERO, controllerBlock.defaultBlockState()
                .setValue(ControllerBlock.FACING, Direction.NORTH));
        // Fixed I/O layout: item/energy/fluid hatches sit on the front face beside the controller,
        // while module ports form a 3x3 (frame) or 3x1 (sail) opening on the back face for the
        // heavy-load conveyor.
        for (FixedSlot slot : fixedSlots(type)) {
            BlockPos cell = new BlockPos(slot.x, slot.y, -slot.z);
            if (slot.x < -w / 2 || slot.x > w / 2 || slot.y < 0 || slot.y >= h || slot.z < 0 || slot.z >= d) {
                AdAstraDyson.LOGGER.warn("Multiblock blueprint {} has an out-of-bounds port slot {}", type, slot);
                continue;
            }
            placed.put(cell, block(slot.blockId).defaultBlockState());
        }
        for (int ly = 0; ly < h; ly++) {
            for (int lz = 0; lz < d; lz++) {
                for (int lx = 0; lx < w; lx++) {
                    int ox = lx - w / 2;
                    boolean isShell = lx == 0 || lx == w - 1 || ly == 0 || ly == h - 1 || lz == 0 || lz == d - 1;
                    BlockPos cell = new BlockPos(ox, ly, -lz);
                    if (lx == w / 2 && ly == 0 && lz == 0) {
                        continue;
                    }
                    if (openTop(type) && ly == h - 1) {
                        // No roof layer for rocket launch / landing structures: the top layer stays air.
                        continue;
                    }
                    if (isShell) {
                        shellCells.add(cell);
                    } else {
                        interiorCells.add(cell);
                    }
                }
            }
        }
        // Reserve slots for the required functional components first, then fill the rest of the
        // shell with casing. Interior-only parts go inside, shell-capable parts go on the shell.
        List<Map.Entry<String, Integer>> required = new ArrayList<>(type.requiredCounts.entrySet());
        required.sort(Comparator.comparing(Map.Entry::getKey));
        for (Map.Entry<String, Integer> entry : required) {
            String id = entry.getKey();
            Block part = block(id);
            boolean hatch = part instanceof HatchBlock;
            boolean shellAllowed = hatch || type.casing.contains(id) || type.shellExtras.contains(id);
            boolean interiorAllowed = hatch || type.casing.contains(id) || type.interiorAllowed.contains(id);
            List<BlockPos> pool = shellAllowed ? shellCells : interiorAllowed ? interiorCells : List.of();
            int need = entry.getValue();
            int placedCount = 0;
            for (BlockState state : placed.values()) {
                if (state.is(part)) {
                    placedCount++;
                }
            }
            for (BlockPos cell : pool) {
                if (placedCount >= need) {
                    break;
                }
                if (placed.containsKey(cell)) {
                    continue;
                }
                placed.put(cell, part.defaultBlockState());
                placedCount++;
            }
            if (placedCount < need) {
                AdAstraDyson.LOGGER.warn("Multiblock blueprint {} could only place {}/{} of {}", type, placedCount, need, id);
            }
        }
        // required hatches (as many of each kind as requiredHatches lists; fixed slots may already cover them)
        for (Map.Entry<HatchKind, Integer> entry : type.requiredHatchCounts().entrySet()) {
            HatchKind kind = entry.getKey();
            int need = entry.getValue();
            int present = 0;
            for (BlockState state : placed.values()) {
                if (state.getBlock() instanceof HatchBlock hatch && hatch.kind() == kind) {
                    present++;
                }
            }
            if (present >= need) {
                continue;
            }
            Block hatchBlock = block(kind.blockId);
            for (BlockPos cell : shellCells) {
                if (present >= need) {
                    break;
                }
                if (!placed.containsKey(cell)) {
                    placed.put(cell, hatchBlock.defaultBlockState());
                    present++;
                }
            }
        }
        // remaining shell cells are casing
        Block casing = block(type.casing.get(0));
        for (BlockPos cell : shellCells) {
            placed.putIfAbsent(cell, casing.defaultBlockState());
        }
        List<Cell> cells = new ArrayList<>(placed.size());
        for (Map.Entry<BlockPos, BlockState> entry : placed.entrySet()) {
            BlockPos c = entry.getKey();
            cells.add(new Cell(c.getX(), c.getY(), c.getZ(), entry.getValue()));
        }
        cells.sort(Comparator.comparingInt(Cell::y).thenComparingInt(Cell::x).thenComparingInt(Cell::z));
        return List.copyOf(cells);
    }

    private record FixedSlot(int x, int y, int z, String blockId) {
    }

    /** Fixed port positions in canonical NORTH layout: x right, y up, z forward (front = 0). */
    private static List<FixedSlot> fixedSlots(MultiblockType type) {
        List<FixedSlot> slots = new ArrayList<>();
        switch (type) {
            case ORBITAL_FRAME_ASSEMBLER -> {
                addPorts(slots, 9, type.depth);
                slots.add(new FixedSlot(-1, 0, 0, HatchKind.ITEM_INPUT.blockId));
                slots.add(new FixedSlot(1, 0, 0, HatchKind.ENERGY_INPUT.blockId));
            }
            case SOLAR_SAIL_ASSEMBLER -> {
                addPorts(slots, 3, type.depth);
                slots.add(new FixedSlot(-1, 0, 0, HatchKind.ITEM_INPUT.blockId));
                slots.add(new FixedSlot(1, 0, 0, HatchKind.ENERGY_INPUT.blockId));
            }
            case LAUNCH_MATRIX -> {
                // Modules arrive only as conveyor entities through the orbital port: no item input hatch.
                // Left: energy+fluid input hatch for rocket fuel; right: energy input hatch.
                addPorts(slots, 9, type.depth);
                slots.add(new FixedSlot(-1, 0, 0, HatchKind.FLUID_INPUT.blockId));
                slots.add(new FixedSlot(1, 0, 0, HatchKind.ENERGY_INPUT.blockId));
            }
            case DYSON_MODULE_DECONSTRUCTOR -> {
                // Modules arrive only as conveyor entities through the orbital port: no item input hatch.
                addPorts(slots, 9, type.depth);
                slots.add(new FixedSlot(-1, 0, 0, HatchKind.ITEM_OUTPUT.blockId));
                slots.add(new FixedSlot(1, 0, 0, HatchKind.ENERGY_INPUT.blockId));
            }
            case SPACE_STATION_RECEIVER -> {
                addPorts(slots, 9, type.depth);
                slots.add(new FixedSlot(-1, 0, 0, HatchKind.ITEM_INPUT.blockId));
                slots.add(new FixedSlot(1, 0, 0, HatchKind.FLUID_OUTPUT.blockId));
                slots.add(new FixedSlot(0, 1, 0, HatchKind.ENERGY_INPUT.blockId));
            }
            case ORBITAL_FUEL_SYNTHESIS_TOWER -> {
                // Bottom row: two fluid input hatches (liquid hydrogen + liquid oxygen). Centre column
                // above the controller: item input (layer 2), energy input (layer 3), fluid output (layer 4).
                slots.add(new FixedSlot(-1, 0, 0, HatchKind.FLUID_INPUT.blockId));
                slots.add(new FixedSlot(1, 0, 0, HatchKind.FLUID_INPUT.blockId));
                slots.add(new FixedSlot(0, 1, 0, HatchKind.ITEM_INPUT.blockId));
                slots.add(new FixedSlot(0, 2, 0, HatchKind.ENERGY_INPUT.blockId));
                slots.add(new FixedSlot(0, 3, 0, HatchKind.FLUID_OUTPUT.blockId));
            }
            case ADVANCED_ENGINEER_ASSEMBLY_TABLE -> {
                slots.add(new FixedSlot(-1, 0, 0, HatchKind.ITEM_INPUT.blockId));
                slots.add(new FixedSlot(1, 0, 0, HatchKind.ITEM_OUTPUT.blockId));
                slots.add(new FixedSlot(0, 1, 0, HatchKind.ENERGY_INPUT.blockId));
            }
            case LASER_RECEIVER -> slots.add(new FixedSlot(0, 1, 0, HatchKind.ENERGY_OUTPUT.blockId));
            case ADVANCED_LASER_RECEIVER -> {
                // Front face: energy output hatch on the 2nd layer. Everything else is a fixed,
                // symmetric layout so the 5x5x5 receiver looks deliberate instead of scan-ordered:
                // 2x2 advanced lens array on the roof, advanced photon core at the centre, a cross
                // of cryo-infused pipes around the core, radiator arrays at the interior corners
                // and a hardened-glass window band on the upper shell ring.
                slots.add(new FixedSlot(0, 1, 0, HatchKind.ENERGY_OUTPUT.blockId));
                for (int x = -1; x <= 1; x += 2) {
                    for (int z = 1; z <= 3; z += 2) {
                        slots.add(new FixedSlot(x, 4, z, "advanced_laser_lens"));
                    }
                }
                slots.add(new FixedSlot(0, 2, 2, "advanced_photon_core"));
                slots.add(new FixedSlot(-1, 2, 2, "cryo_infused_energy_pipe"));
                slots.add(new FixedSlot(1, 2, 2, "cryo_infused_energy_pipe"));
                slots.add(new FixedSlot(0, 2, 1, "cryo_infused_energy_pipe"));
                slots.add(new FixedSlot(0, 2, 3, "cryo_infused_energy_pipe"));
                for (int x = -1; x <= 1; x += 2) {
                    for (int z = 1; z <= 3; z += 2) {
                        slots.add(new FixedSlot(x, 1, z, "photon_radiator"));
                        slots.add(new FixedSlot(x, 3, z, "photon_radiator"));
                    }
                }
                for (int x = -2; x <= 2; x++) {
                    for (int z = 0; z <= 4; z++) {
                        if (x == -2 || x == 2 || z == 0 || z == 4) {
                            slots.add(new FixedSlot(x, 3, z, "hardened_glass"));
                        }
                    }
                }
            }
            case LAUNCH_PAD -> {
                // Front face: bottom-left item input (launch vehicle or payload module items),
                // middle (y=1) energy input, above it (y=2) fluid input for rocket fuel. Back face:
                // 3x3 orbital docking port that receives payload module entities from the conveyor
                // and loads them into the docked vehicle.
                addPorts(slots, 9, type.depth);
                slots.add(new FixedSlot(-1, 0, 0, HatchKind.ITEM_INPUT.blockId));
                slots.add(new FixedSlot(0, 1, 0, HatchKind.ENERGY_INPUT.blockId));
                slots.add(new FixedSlot(0, 2, 0, HatchKind.FLUID_INPUT.blockId));
            }
            case MAGLEV_TURNTABLE -> {
            }
        }
        return slots;
    }

    /** 3x3 port for frame modules, 3x1 port for sail modules; both centred at the bottom of the back face. */
    private static void addPorts(List<FixedSlot> slots, int count, int depth) {
        int z = depth - 1;
        if (count >= 9) {
            for (int y = 0; y < 3; y++) {
                for (int x = -1; x <= 1; x++) {
                    slots.add(new FixedSlot(x, y, z, HatchKind.ORBITAL_DOCKING_PORT.blockId));
                }
            }
        } else {
            for (int x = -1; x <= 1; x++) {
                slots.add(new FixedSlot(x, 0, z, HatchKind.ORBITAL_DOCKING_PORT.blockId));
            }
        }
    }

    /** Blueprint blocks mapped to world positions for the controller at {@code origin} facing {@code facing}. */
    public static List<PlannedBlock> plan(MultiblockType type, BlockPos origin, Direction facing) {
        if (facing == null || facing.getAxis() == Direction.Axis.Y) {
            return List.of();
        }
        Direction right = facing.getClockWise();
        List<PlannedBlock> plan = new ArrayList<>();
        for (Cell cell : blueprint(type)) {
            // canonical cell (x, y, z) was computed with right = +X and front = -Z
            int forward = -cell.z();
            BlockPos pos = origin.offset(
                    right.getStepX() * cell.x() + facing.getStepX() * forward,
                    cell.y(),
                    right.getStepZ() * cell.x() + facing.getStepZ() * forward);
            BlockState state = cell.state();
            if (state.hasProperty(ControllerBlock.FACING)) {
                state = state.setValue(ControllerBlock.FACING, facing);
            }
            plan.add(new PlannedBlock(pos, state, cell.y()));
        }
        return plan;
    }

    /** Translation key of the structure display name. */
    public static String nameKey(MultiblockType type) {
        return "projection.ad_astra_dyson.structure." + type.name().toLowerCase(Locale.ROOT);
    }
}
