package com.adastra.dyson.world;

import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.block.HeavyRailBlock;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.multiblock.MultiblockType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Geometry and connection rules of the 7x7 maglev turntable, split out of
 * {@link PayloadRouting}.
 *
 * <p>The 7x7x1 base and the controller sit one block BELOW the conveyor belts
 * ({@link #TURNTABLE_RAIL_OFFSET}); the rotating disc and every belt routing cell (7x7 footprint,
 * entry/exit rows, rim cells) live on the rail layer {@code controller Y + 1}. The disc top
 * ({@link #DISC_OFFSET_Y} + {@link #DISC_THICKNESS} = 1.25) lands exactly on the belt surface of
 * the rail layer ({@link PayloadRouting#RAIL_TOP} + 1 = 1.25), so payloads roll from a belt onto
 * the disc without changing height.</p>
 *
 * <p>Pure geometry helpers ({@link #sideDirection(Direction, int)}, {@link #sideRailOffset},
 * {@link #outerRowOffsets}, {@link #entrySideFor}, {@link #rimSideFor},
 * {@link #outputSideStatusFor}) take plain coordinates/directions so the self tests can cover
 * them without a world.</p>
 */
public final class TurntableRouting {
    /**
     * The turntable's 7x7x1 base (and its controller) sits one block BELOW the belt layer, so the
     * rotating disc on top of the base is flush with the belt surface instead of sticking up a
     * whole block. The rail/disc travel layer is therefore {@code controller Y + 1}.
     */
    public static final int TURNTABLE_RAIL_OFFSET = 1;
    /**
     * Vertical offset of the bottom of the rotating disc above the controller/base layer: the disc
     * sits directly on top of the 7x7x1 base (base top = controller Y + 1) and is as thick as a
     * belt, so its top lands exactly on the belt surface of the rail layer
     * ({@code TURNTABLE_RAIL_OFFSET + RAIL_TOP}).
     */
    public static final double DISC_OFFSET_Y = 1.0;
    public static final double DISC_THICKNESS = 0.25;
    /** Distance from the disc centre to the outer belt row on each side. */
    public static final int OUTER_ROW_DISTANCE = 4;
    /** Distance from the disc centre to the rim cells (the 7x7 footprint edge). */
    public static final int RIM_DISTANCE = 3;

    private TurntableRouting() {
    }

    /** World Y of the belt / disc travel layer of a turntable (one block above its controller). */
    public static int turntableRailY(ControllerBlockEntity turntable) {
        return turntable.getBlockPos().getY() + TURNTABLE_RAIL_OFFSET;
    }

    /** Height of the disc surface above the controller block position (equals a belt top on the rail layer). */
    public static double turntableSurfaceOffset() {
        return TURNTABLE_RAIL_OFFSET + PayloadRouting.RAIL_TOP;
    }

    /**
     * Direction from the turntable centre toward side {@code side} relative to the controller
     * facing: 0 = front (in front of the controller, away from it), 1 = right, 2 = back (the
     * controller side), 3 = left.
     */
    public static Direction sideDirection(Direction facing, int side) {
        Direction dir = facing;
        int steps = Math.floorMod(side, 4);
        for (int i = 0; i < steps; i++) {
            dir = dir.getClockWise();
        }
        return dir;
    }

    public static Direction sideDirection(ControllerBlockEntity turntable, int side) {
        return sideDirection(turntable.getBlockState().getValue(ControllerBlock.FACING), side);
    }

    /** Turntables are directed nodes: payloads enter from the configured input side and leave toward the output side. */
    public static Direction exitDirection(ControllerBlockEntity turntable) {
        return sideDirection(turntable, turntable.turntableOutput());
    }

    public static Direction entryDirection(ControllerBlockEntity turntable) {
        return sideDirection(turntable, turntable.turntableInput());
    }

    /** Horizontal offset (y = 0) from the disc centre to the centre cell of the outer row of {@code side}. */
    public static BlockPos sideRailOffset(Direction facing, int side) {
        Direction dir = sideDirection(facing, side);
        return new BlockPos(dir.getStepX() * OUTER_ROW_DISTANCE, 0, dir.getStepZ() * OUTER_ROW_DISTANCE);
    }

    /** The 7 horizontal offsets (y = 0) of the outer belt row of {@code side}, centre cell first. */
    public static List<BlockPos> outerRowOffsets(Direction facing, int side) {
        Direction dir = sideDirection(facing, side);
        Direction tangent = dir.getClockWise();
        BlockPos front = sideRailOffset(facing, side);
        List<BlockPos> result = new ArrayList<>(7);
        result.add(front);
        for (int t = 1; t <= 3; t++) {
            result.add(front.relative(tangent, t));
            result.add(front.relative(tangent, -t));
        }
        return result;
    }

    /**
     * Conveyor node just outside the centre of one side of the turntable, on the disc/belt layer.
     * Shares the horizontal offset with {@link #outerRowOffsets(Direction, int)} (the same outer
     * row is used at the legacy base layer by {@link #legacyBeltsOnControllerLayer}).
     */
    public static BlockPos sideRailPos(ControllerBlockEntity turntable, int side) {
        BlockPos offset = sideRailOffset(turntable.getBlockState().getValue(ControllerBlock.FACING), side);
        BlockPos center = turntable.turntableCenter();
        return new BlockPos(center.getX() + offset.getX(), turntableRailY(turntable), center.getZ() + offset.getZ());
    }

    /** Conveyor node just outside the centre of the turntable's configured input side. */
    public static BlockPos entryRailPos(ControllerBlockEntity turntable) {
        return sideRailPos(turntable, turntable.turntableInput());
    }

    /** Conveyor node just outside the centre of the turntable's configured output side. */
    public static BlockPos exitRailPos(ControllerBlockEntity turntable) {
        return sideRailPos(turntable, turntable.turntableOutput());
    }

    /**
     * Conveyor nodes that may feed the turntable: the outer belt row of any of the four sides
     * (distance 4 from the disc centre, anywhere along the side). A payload arriving on a belt
     * pointing into the disc is accepted from any side and that side is adopted as the turntable
     * input side; the turntable still leaves only toward its configured output side.
     */
    public static List<BlockPos> entryRailPositions(ControllerBlockEntity turntable) {
        Direction facing = turntable.getBlockState().getValue(ControllerBlock.FACING);
        BlockPos center = turntable.turntableCenter();
        int railY = turntableRailY(turntable);
        List<BlockPos> result = new ArrayList<>(28);
        for (int side = 0; side < 4; side++) {
            for (BlockPos offset : outerRowOffsets(facing, side)) {
                result.add(new BlockPos(center.getX() + offset.getX(), railY, center.getZ() + offset.getZ()));
            }
        }
        return result;
    }

    /**
     * Conveyor nodes touching the configured output side of the turntable, centre cell first and
     * then the remaining cells of the outer row of that side (closest to the centre first).
     */
    public static List<BlockPos> exitRailPositions(ControllerBlockEntity turntable) {
        Direction facing = turntable.getBlockState().getValue(ControllerBlock.FACING);
        BlockPos center = turntable.turntableCenter();
        int railY = turntableRailY(turntable);
        List<BlockPos> result = new ArrayList<>(7);
        for (BlockPos offset : outerRowOffsets(facing, turntable.turntableOutput())) {
            result.add(new BlockPos(center.getX() + offset.getX(), railY, center.getZ() + offset.getZ()));
        }
        return result;
    }

    /**
     * Pure version of {@link #entrySide}: side (0..3) whose outer belt row contains the relative
     * horizontal offset {@code (relX, relZ)} from the disc centre, or -1. The node sits one cell
     * outside the disc on that side ({@code along == 4}) anywhere along the edge
     * ({@code |tangent| <= 3}).
     */
    public static int entrySideFor(int relX, int relZ, Direction facing) {
        for (int side = 0; side < 4; side++) {
            Direction dir = sideDirection(facing, side);
            int along = relX * dir.getStepX() + relZ * dir.getStepZ();
            int tangent = relX * dir.getStepZ() + relZ * dir.getStepX();
            if (along == OUTER_ROW_DISTANCE && Math.abs(tangent) <= RIM_DISTANCE) {
                return side;
            }
        }
        return -1;
    }

    /**
     * Side (0..3) whose outer belt row contains {@code node}: the node sits one cell outside the
     * disc on that side ({@code along == 4}) anywhere along the edge ({@code |tangent| <= 3}), or
     * -1 if it is not adjacent to that side. Any cell of the side row connects to the turntable so
     * a belt that is off-centre by one or two blocks still feeds the disc.
     */
    public static int entrySide(ControllerBlockEntity turntable, BlockPos node) {
        if (node.getY() != turntableRailY(turntable)) {
            return -1;
        }
        BlockPos rel = node.subtract(turntable.turntableCenter());
        return entrySideFor(rel.getX(), rel.getZ(), turntable.getBlockState().getValue(ControllerBlock.FACING));
    }

    /** True when the given node sits in the outer belt row of any side of the turntable. */
    public static boolean isEntryRail(ControllerBlockEntity turntable, BlockPos node) {
        return entrySide(turntable, node) >= 0;
    }

    /**
     * Pure version of {@link #rimSide}: side (0..3) whose rim cell the relative horizontal offset
     * {@code (relX, relZ)} is when {@code outward} points from the disc centre toward that side,
     * or -1 if it is not on that outer edge.
     */
    public static int rimSideFor(int relX, int relZ, Direction outward, Direction facing) {
        for (int side = 0; side < 4; side++) {
            Direction dir = sideDirection(facing, side);
            if (dir != outward) {
                continue;
            }
            int along = relX * dir.getStepX() + relZ * dir.getStepZ();
            int tangent = relX * dir.getStepZ() + relZ * dir.getStepX();
            if (along == RIM_DISTANCE && Math.abs(tangent) <= RIM_DISTANCE) {
                return side;
            }
        }
        return -1;
    }

    /**
     * Side (0..3) whose rim cell {@code cell} is when {@code outward} points from the disc centre
     * toward that side, or -1 if {@code cell} is not on that outer edge. A port or belt may touch
     * any cell of a rim edge; the touched side becomes the turntable input side.
     */
    public static int rimSide(ControllerBlockEntity turntable, BlockPos cell, Direction outward) {
        if (cell.getY() != turntableRailY(turntable)) {
            return -1;
        }
        BlockPos rel = cell.subtract(turntable.turntableCenter());
        return rimSideFor(rel.getX(), rel.getZ(), outward,
                turntable.getBlockState().getValue(ControllerBlock.FACING));
    }

    /**
     * Pure geometry: true when a belt at {@code rail} travelling in {@code beltFacing} steps onto
     * a cell of the 7x7 disc footprint on {@code railY} (centre at {@code center} on the base
     * layer). Works on both client and server without the server-side controller index, so the
     * turntable GUI can evaluate the output side status locally.
     */
    public static boolean pointsIntoDisc(BlockPos rail, Direction beltFacing, BlockPos center, int railY) {
        if (rail.getY() != railY) {
            return false;
        }
        BlockPos next = rail.relative(beltFacing);
        if (next.getY() != railY) {
            return false;
        }
        int dx = next.getX() - center.getX();
        int dz = next.getZ() - center.getZ();
        return Math.abs(dx) <= RIM_DISTANCE && Math.abs(dz) <= RIM_DISTANCE;
    }

    /**
     * True when the belt at {@code rail} points into the given turntable, i.e. its travel
     * direction steps onto a disc footprint cell. Belt-to-turntable connections require this so a
     * belt running parallel to the disc edge never feeds it.
     */
    public static boolean railPointsInto(Level level, BlockPos rail, ControllerBlockEntity turntable) {
        var state = level.getBlockState(rail);
        if (!(state.getBlock() instanceof HeavyRailBlock) || !state.hasProperty(HeavyRailBlock.FACING)) {
            return false;
        }
        return pointsIntoDisc(rail, state.getValue(HeavyRailBlock.FACING), turntable.turntableCenter(),
                turntableRailY(turntable));
    }

    /**
     * Formed turntable whose outer belt row contains {@code rail} (the belt touches the disc
     * edge) regardless of the belt's travel direction. Used to warn the player that a belt
     * touching the disc still points away from it.
     */
    @Nullable
    public static ControllerBlockEntity turntableBeside(ServerLevel level, BlockPos rail) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            ControllerBlockEntity turntable = ControllerBlockEntity.turntableContaining(level, rail.relative(dir));
            if (turntable != null && turntable.isFormed() && turntableRailY(turntable) == rail.getY()
                    && isEntryRail(turntable, rail)) {
                return turntable;
            }
        }
        return null;
    }

    /**
     * Formed turntable whose footprint touches {@code rail} on any of its four horizontal sides,
     * regardless of the belt's travel direction or entry-row alignment. Used to warn the player
     * that a belt next to the disc does not feed it.
     */
    @Nullable
    public static ControllerBlockEntity turntableBesideAny(ServerLevel level, BlockPos rail) {
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            ControllerBlockEntity turntable = ControllerBlockEntity.turntableContaining(level, rail.relative(dir));
            if (turntable != null && turntable.isFormed() && turntableRailY(turntable) == rail.getY()) {
                return turntable;
            }
        }
        return null;
    }

    /**
     * Number of empty cells between the end of the belt at {@code current} and the first footprint
     * cell of a formed turntable further along the belt travel direction: {@code 0} when the next
     * cell already belongs to the disc, {@code 1..8} when the belt stops short of the disc, or
     * {@code -1} when no turntable lies ahead (or another belt/controller is in between).
     */
    public static int gapCellsToTurntable(ServerLevel level, BlockPos current) {
        var state = level.getBlockState(current);
        if (!(state.getBlock() instanceof HeavyRailBlock) || !state.hasProperty(HeavyRailBlock.FACING)) {
            return -1;
        }
        Direction facing = state.getValue(HeavyRailBlock.FACING);
        for (int step = 1; step <= 9; step++) {
            BlockPos probe = current.relative(facing, step);
            ControllerBlockEntity turntable = ControllerBlockEntity.turntableContaining(level, probe);
            if (turntable == null && PayloadRouting.isTurntable(level, probe)
                    && level.getBlockEntity(probe) instanceof ControllerBlockEntity controller) {
                turntable = controller;
            }
            if (turntable != null && turntable.isFormed()) {
                return step - 1;
            }
            if (PayloadRouting.isRailNode(level, probe)) {
                return -1;
            }
        }
        return -1;
    }

    /**
     * Formed turntable one block above or below the belt at {@code current} (touching it from the
     * side or lying 1..3 cells ahead), or null. Used to tell the player that the belt and the disc
     * are on different layers (e.g. an older save where the base was built level with the belts).
     */
    @Nullable
    public static ControllerBlockEntity turntableAtDifferentY(ServerLevel level, BlockPos current) {
        List<BlockPos> probes = new ArrayList<>();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos side = current.relative(dir);
            probes.add(side.above());
            probes.add(side.below());
        }
        var state = level.getBlockState(current);
        if (state.getBlock() instanceof HeavyRailBlock && state.hasProperty(HeavyRailBlock.FACING)) {
            Direction facing = state.getValue(HeavyRailBlock.FACING);
            for (int step = 1; step <= 3; step++) {
                BlockPos ahead = current.relative(facing, step);
                probes.add(ahead.above());
                probes.add(ahead.below());
            }
        }
        for (BlockPos probe : probes) {
            ControllerBlockEntity turntable = ControllerBlockEntity.turntableContaining(level, probe);
            if (turntable != null && turntable.isFormed()) {
                return turntable;
            }
        }
        return null;
    }

    /**
     * Pure output-side status: {@code 0} = at least one belt pointing away from the disc (usable
     * exit), {@code 1} = belts are present on that side but all of them point into the disc (they
     * are inputs, payloads cannot leave onto them), {@code 2} = no belt touches that side at all.
     */
    public static int outputSideStatusFor(boolean anyBelt, boolean anyOutward) {
        if (anyOutward) {
            return 0;
        }
        return anyBelt ? 1 : 2;
    }

    /**
     * Status of the configured output side of a turntable: {@code 0} = at least one belt pointing
     * away from the disc (usable exit), {@code 1} = belts are present on that side but all of them
     * point into the disc (they are inputs, payloads cannot leave onto them), {@code 2} = no belt
     * touches that side at all.
     */
    public static int outputSideStatus(Level level, ControllerBlockEntity turntable) {
        boolean anyBelt = false;
        boolean anyOutward = false;
        for (BlockPos pos : exitRailPositions(turntable)) {
            if (pos.getY() != turntableRailY(turntable) || !PayloadRouting.isRailNode(level, pos)) {
                continue;
            }
            anyBelt = true;
            if (!railPointsInto(level, pos, turntable)) {
                anyOutward = true;
            }
        }
        return outputSideStatusFor(anyBelt, anyOutward);
    }

    /**
     * True when a belt lies on the outer belt row of the turntable at the OLD placement layer (the
     * controller/base layer, one block below the disc). Older saves built the 7x7x1 base level
     * with the belts, which no longer connects to the sunken turntable; the controller GUI uses
     * this to warn the player to move the turntable down one block (or raise the belts).
     */
    public static boolean legacyBeltsOnControllerLayer(Level level, ControllerBlockEntity turntable) {
        int legacyY = turntable.getBlockPos().getY();
        Direction facing = turntable.getBlockState().getValue(ControllerBlock.FACING);
        BlockPos center = turntable.turntableCenter();
        for (int side = 0; side < 4; side++) {
            for (BlockPos offset : outerRowOffsets(facing, side)) {
                BlockPos probe = new BlockPos(center.getX() + offset.getX(), legacyY, center.getZ() + offset.getZ());
                if (level.getBlockState(probe).getBlock() instanceof HeavyRailBlock) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Formed turntable whose footprint the given belt points into, or null. Used to tell the
     * player that the belt is on a side that is not configured as the turntable input side.
     */
    @Nullable
    public static ControllerBlockEntity turntableAhead(ServerLevel level, BlockPos current) {
        var state = level.getBlockState(current);
        if (!(state.getBlock() instanceof HeavyRailBlock) || !state.hasProperty(HeavyRailBlock.FACING)) {
            return null;
        }
        BlockPos next = current.relative(state.getValue(HeavyRailBlock.FACING));
        if (PayloadRouting.isTurntable(level, next)) {
            return level.getBlockEntity(next) instanceof ControllerBlockEntity turntable && turntable.isFormed()
                    && turntableRailY(turntable) == current.getY() ? turntable : null;
        }
        ControllerBlockEntity turntable = ControllerBlockEntity.turntableContaining(level, next);
        return turntable != null && turntable.isFormed() ? turntable : null;
    }

    /** Yaw a payload should have while resting on a turntable: aligned with the exit side. */
    public static float turntableYaw(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ControllerBlockEntity controller
                && controller.type().kind == MultiblockType.Kind.TURNTABLE) {
            return PayloadRouting.yawOfFacing(exitDirection(controller));
        }
        return 0.0F;
    }
}
