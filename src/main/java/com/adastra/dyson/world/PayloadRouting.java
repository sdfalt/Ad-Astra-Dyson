package com.adastra.dyson.world;

import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.block.HeavyRailBlock;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.entity.PayloadModuleEntity;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModEntities;
import com.adastra.dyson.util.PayloadModules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Routing for physical payload modules on the heavy-load track.
 *
 * <p>Rail nodes are {@link HeavyRailBlock} segments and the controller of a formed maglev turntable.
 * A rail segment connects to a turntable when it touches any footprint cell of the 7x7 disc; a
 * turntable only lets payloads leave toward its aimed side ({@link #exitDirection}). The BFS finds
 * the nearest rail node adjacent to an accepting launch matrix.</p>
 */
public final class PayloadRouting {
    /** Height of the conveyor belt surface above a track block position (matches the 4/16 belt model). */
    public static final double RAIL_TOP = 0.25;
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

    /** World Y of the belt / disc travel layer of a turntable (one block above its controller). */
    public static int turntableRailY(ControllerBlockEntity turntable) {
        return turntable.getBlockPos().getY() + TURNTABLE_RAIL_OFFSET;
    }

    /** Result of a route search: either an adjacent consumer to deliver to, or a list of nodes to walk. */
    public record Route(ControllerBlockEntity consumer, List<BlockPos> nodes) {
    }

    private PayloadRouting() {
    }

    /**
     * True when {@code pos} is a routing node: a conveyor belt block or the controller block of a
     * turntable. Note the turntable's node is the controller block itself (on the base layer, one
     * block BELOW the belt layer), while its 7x7 footprint / entry / exit cells are indexed on the
     * rail layer ({@link #turntableRailY}); {@link #nodeSurface} maps the node to the disc surface.
     */
    public static boolean isRailNode(Level level, BlockPos pos) {
        Block block = level.getBlockState(pos).getBlock();
        if (block instanceof HeavyRailBlock) {
            return true;
        }
        return block instanceof ControllerBlock controller && controller.type().kind == MultiblockType.Kind.TURNTABLE;
    }

    /** True when the block at {@code pos} is a turntable controller (the turntable's routing node). */
    public static boolean isTurntable(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof ControllerBlock controller
                && controller.type().kind == MultiblockType.Kind.TURNTABLE;
    }

    public static boolean isConsumer(BlockEntity be) {
        return be instanceof ControllerBlockEntity controller
                && (controller.type().kind == MultiblockType.Kind.LAUNCH_MATRIX
                || controller.type().kind == MultiblockType.Kind.DECONSTRUCTOR
                || controller.type().kind == MultiblockType.Kind.LAUNCH_PAD);
    }

    /**
     * Direction from the turntable centre toward one of its four sides relative to the controller
     * facing: 0 = front (in front of the controller, away from it), 1 = right, 2 = back (the
     * controller side), 3 = left.
     */
    public static Direction sideDirection(ControllerBlockEntity turntable, int side) {
        Direction dir = turntable.getBlockState().getValue(ControllerBlock.FACING);
        int steps = Math.floorMod(side, 4);
        for (int i = 0; i < steps; i++) {
            dir = dir.getClockWise();
        }
        return dir;
    }

    /** Turntables are directed nodes: payloads enter from the configured input side and leave toward the output side. */
    public static Direction exitDirection(ControllerBlockEntity turntable) {
        return sideDirection(turntable, turntable.turntableOutput());
    }

    public static Direction entryDirection(ControllerBlockEntity turntable) {
        return sideDirection(turntable, turntable.turntableInput());
    }

    /** Conveyor node just outside the centre of one side of the turntable, on the disc/belt layer. */
    public static BlockPos sideRailPos(ControllerBlockEntity turntable, int side) {
        BlockPos flat = turntable.turntableCenter().relative(sideDirection(turntable, side), 4);
        return new BlockPos(flat.getX(), turntableRailY(turntable), flat.getZ());
    }

    /** Conveyor node just outside the centre of the turntable's configured input side. */
    public static BlockPos entryRailPos(ControllerBlockEntity turntable) {
        return sideRailPos(turntable, turntable.turntableInput());
    }

    /** Conveyor node just outside the centre of the turntable's output side. */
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
        List<BlockPos> result = new ArrayList<>();
        for (int side = 0; side < 4; side++) {
            Direction dir = sideDirection(turntable, side);
            Direction tangent = dir.getClockWise();
            BlockPos front = sideRailPos(turntable, side);
            for (int t = -3; t <= 3; t++) {
                result.add(front.relative(tangent, t));
            }
        }
        return result;
    }

    /**
     * Conveyor nodes touching the configured output side of the turntable, centre cell first and
     * then the remaining cells of the outer row of that side (closest to the centre first).
     */
    public static List<BlockPos> exitRailPositions(ControllerBlockEntity turntable) {
        Direction dir = exitDirection(turntable);
        Direction tangent = dir.getClockWise();
        BlockPos front = sideRailPos(turntable, turntable.turntableOutput());
        List<BlockPos> result = new ArrayList<>();
        result.add(front);
        for (int t = 1; t <= 3; t++) {
            result.add(front.relative(tangent, t));
            result.add(front.relative(tangent, -t));
        }
        return result;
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
        for (int side = 0; side < 4; side++) {
            Direction dir = sideDirection(turntable, side);
            int along = rel.getX() * dir.getStepX() + rel.getZ() * dir.getStepZ();
            int tangent = rel.getX() * dir.getStepZ() + rel.getZ() * dir.getStepX();
            if (along == 4 && Math.abs(tangent) <= 3) {
                return side;
            }
        }
        return -1;
    }

    /** True when the given node sits in the outer belt row of any side of the turntable. */
    public static boolean isEntryRail(ControllerBlockEntity turntable, BlockPos node) {
        return entrySide(turntable, node) >= 0;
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
        for (int side = 0; side < 4; side++) {
            Direction dir = sideDirection(turntable, side);
            if (dir != outward) {
                continue;
            }
            int along = rel.getX() * dir.getStepX() + rel.getZ() * dir.getStepZ();
            int tangent = rel.getX() * dir.getStepZ() + rel.getZ() * dir.getStepX();
            if (along == 3 && Math.abs(tangent) <= 3) {
                return side;
            }
        }
        return -1;
    }

    /**
     * True when the belt at {@code rail} points into the given turntable, i.e. its travel
     * direction steps onto a disc footprint cell (or the controller itself). Belt-to-turntable
     * connections require this so a belt running parallel to the disc edge never feeds it.
     */
    public static boolean railPointsInto(Level level, BlockPos rail, ControllerBlockEntity turntable) {
        var state = level.getBlockState(rail);
        if (!(state.getBlock() instanceof HeavyRailBlock) || !state.hasProperty(HeavyRailBlock.FACING)) {
            return false;
        }
        BlockPos next = rail.relative(state.getValue(HeavyRailBlock.FACING));
        if (next.getY() != turntableRailY(turntable)) {
            return false;
        }
        return ControllerBlockEntity.turntableContaining(level, next) == turntable;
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
            if (turntable == null && isTurntable(level, probe)
                    && level.getBlockEntity(probe) instanceof ControllerBlockEntity controller) {
                turntable = controller;
            }
            if (turntable != null && turntable.isFormed()) {
                return step - 1;
            }
            if (isRailNode(level, probe)) {
                return -1;
            }
        }
        return -1;
    }

    /**
     * Formed turntable one block above or below the belt at {@code current} (touching it from the
     * side or lying 1..3 cells ahead), or null. Used to tell the player that the belt and the disc
     * are on different layers.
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
     * Status of the configured output side of a turntable: {@code 0} = at least one belt pointing
     * away from the disc (usable exit), {@code 1} = belts are present on that side but all of them
     * point into the disc (they are inputs, payloads cannot leave onto them), {@code 2} = no belt
     * touches that side at all.
     */
    public static int outputSideStatus(Level level, ControllerBlockEntity turntable) {
        boolean inward = false;
        for (BlockPos pos : exitRailPositions(turntable)) {
            if (pos.getY() != turntableRailY(turntable) || !isRailNode(level, pos)) {
                continue;
            }
            if (railPointsInto(level, pos, turntable)) {
                inward = true;
            } else {
                return 0;
            }
        }
        return inward ? 1 : 2;
    }

    /**
     * True when a belt lies on the outer belt row of the turntable at the OLD placement layer (the
     * controller/base layer, one block below the disc). Older saves built the 7x7x1 base level
     * with the belts, which no longer connects to the sunken turntable; the controller GUI uses
     * this to warn the player to move the turntable down one block (or raise the belts).
     */
    public static boolean legacyBeltsOnControllerLayer(Level level, ControllerBlockEntity turntable) {
        int legacyY = turntable.getBlockPos().getY();
        for (int side = 0; side < 4; side++) {
            Direction dir = sideDirection(turntable, side);
            Direction tangent = dir.getClockWise();
            BlockPos front = turntable.turntableCenter().relative(dir, 4);
            for (int t = -3; t <= 3; t++) {
                BlockPos flat = front.relative(tangent, t);
                BlockPos probe = new BlockPos(flat.getX(), legacyY, flat.getZ());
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
        if (isTurntable(level, next)) {
            return level.getBlockEntity(next) instanceof ControllerBlockEntity turntable && turntable.isFormed()
                    && turntableRailY(turntable) == current.getY() ? turntable : null;
        }
        ControllerBlockEntity turntable = ControllerBlockEntity.turntableContaining(level, next);
        return turntable != null && turntable.isFormed() ? turntable : null;
    }

    /** World position where a payload rests on a node: belt top or turntable disc top (centred on the disc). */
    public static Vec3 nodeSurface(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ControllerBlockEntity controller
                && controller.type().kind == MultiblockType.Kind.TURNTABLE) {
            // The turntable node is the controller block (base layer); its disc surface is on the
            // rail layer above, at exactly the same height as the conveyor belt surface.
            BlockPos center = controller.turntableCenter();
            return new Vec3(center.getX() + 0.5, pos.getY() + TURNTABLE_RAIL_OFFSET + RAIL_TOP, center.getZ() + 0.5);
        }
        return new Vec3(pos.getX() + 0.5, pos.getY() + RAIL_TOP, pos.getZ() + 0.5);
    }

    public static float yawFromDir(double dx, double dz) {
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        if (yaw < 0.0F) {
            yaw += 360.0F;
        }
        return yaw;
    }

    public static float yawOfFacing(Direction facing) {
        return yawFromDir(facing.getStepX(), facing.getStepZ());
    }

    /** Yaw a payload should have while resting on a turntable: aligned with the exit side. */
    public static float turntableYaw(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ControllerBlockEntity controller
                && controller.type().kind == MultiblockType.Kind.TURNTABLE) {
            return yawOfFacing(exitDirection(controller));
        }
        return 0.0F;
    }

    /**
     * Route cache: the BFS from a given node for a given module type is reused for
     * {@link #ROUTE_TTL_TICKS} ticks (or until the rail/turntable/port topology changes, which
     * bumps {@link #ROUTE_EPOCH}). A cached route that ends at a consumer is only reused while that
     * consumer still accepts the payload; otherwise it is recomputed immediately.
     */
    private static final long ROUTE_TTL_TICKS = 20;
    private static final int MAX_CACHED_ROUTES = 4096;
    private static final AtomicLong ROUTE_EPOCH = new AtomicLong();
    private static final Map<MinecraftServer, Map<ResourceKey<Level>, Map<RouteKey, CachedRoute>>> ROUTE_CACHE =
            new WeakHashMap<>();

    private record RouteKey(long cell, int moduleType) {
    }

    private record CachedRoute(Route route, long expiresAt, long epoch) {
    }

    /** Invalidates every cached route (rail / controller / port topology changed). */
    public static void invalidateRoutes() {
        ROUTE_EPOCH.incrementAndGet();
    }

    /** Drops all cached routes of a stopping server. */
    public static void discardCache(MinecraftServer server) {
        ROUTE_CACHE.remove(server);
    }

    /** Drops the cached routes of an unloading dimension. */
    public static void onLevelUnload(ServerLevel level) {
        Map<ResourceKey<Level>, Map<RouteKey, CachedRoute>> dimensions = ROUTE_CACHE.get(level.getServer());
        if (dimensions != null) {
            dimensions.remove(level.dimension());
        }
    }

    private static Map<RouteKey, CachedRoute> routeCache(ServerLevel level) {
        return ROUTE_CACHE.computeIfAbsent(level.getServer(), key -> new HashMap<>())
                .computeIfAbsent(level.dimension(), key -> new HashMap<>());
    }

    private static boolean consumerStillAccepts(Route route, ItemStack payload) {
        ControllerBlockEntity consumer = route.consumer();
        return consumer == null
                || (!consumer.isRemoved() && consumer.isFormed() && consumer.canAcceptPayload(payload));
    }

    /**
     * True when a payload entity currently occupies or is moving into the given node. Entities that
     * are removed or that are nowhere near the node (broken position from an older save, e.g. NaN
     * or a payload frozen far away) are ignored so they can never block a node forever.
     */
    public static boolean isNodeOccupied(ServerLevel level, BlockPos node) {
        return PayloadOccupancy.isOccupied(level, node);
    }

    /** Spawns a physical payload module resting on a rail node. Returns null if invalid or occupied. */
    public static PayloadModuleEntity spawnOnNode(ServerLevel level, BlockPos node, ItemStack stack) {
        int type = PayloadModules.typeOf(stack);
        if (type < 0 || !isRailNode(level, node) || isNodeOccupied(level, node)) {
            return null;
        }
        PayloadModuleEntity entity = new PayloadModuleEntity(ModEntities.PAYLOAD_MODULE.get(), level);
        entity.setModuleType(type);
        entity.setCurrentNode(node);
        Vec3 surface = nodeSurface(level, node);
        float yaw;
        if (isTurntable(level, node)) {
            yaw = turntableYaw(level, node);
        } else {
            var state = level.getBlockState(node);
            yaw = state.getBlock() instanceof HeavyRailBlock && state.hasProperty(HeavyRailBlock.FACING)
                    ? yawOfFacing(state.getValue(HeavyRailBlock.FACING)) : 0.0F;
        }
        entity.setYRot(yaw);
        entity.setPos(surface.x, surface.y, surface.z);
        level.addFreshEntity(entity);
        return entity;
    }

    /**
     * Spawns a payload module on the first free conveyor node touching one of the controller's
     * orbital docking ports. Used by assemblers and the station receiver to output modules.
     * A port may also touch any rim cell of a formed turntable directly (no belt in between): the
     * payload is placed on the disc centre, the touched side becomes the turntable input side and
     * the payload then leaves through the configured output side like one arriving on a belt.
     */
    public static PayloadModuleEntity spawnAtPort(ServerLevel level, ControllerBlockEntity controller, ItemStack stack) {
        if (PayloadModules.typeOf(stack) < 0) {
            return null;
        }
        for (BlockPos port : controller.portPositions()) {
            for (Direction dir : Direction.values()) {
                BlockPos next = port.relative(dir);
                // 1) the port touches the rim of a formed turntable: put the payload on the disc centre.
                ControllerBlockEntity turntable = ControllerBlockEntity.turntableContaining(level, next);
                if (turntable != null && turntable.isFormed()
                        && turntable.type().kind == MultiblockType.Kind.TURNTABLE) {
                    int side = rimSide(turntable, next, dir.getOpposite());
                    BlockPos discNode = turntable.getBlockPos();
                    if (side >= 0 && !isNodeOccupied(level, discNode)) {
                        turntable.setTurntableInputSide(side);
                        PayloadModuleEntity entity = spawnOnNode(level, discNode, stack);
                        if (entity != null) {
                            return entity;
                        }
                    }
                    continue;
                }
                // 2) the port touches a belt node: put the payload on the belt.
                if (isRailNode(level, next) && !isNodeOccupied(level, next)) {
                    PayloadModuleEntity entity = spawnOnNode(level, next, stack);
                    if (entity != null) {
                        return entity;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Any consumer (launch matrix / deconstructor) touching the rail node directly or through an
     * orbital docking port, regardless of whether it can currently accept the payload. Used to
     * explain why a payload is stuck in front of a consumer.
     */
    @Nullable
    public static ControllerBlockEntity adjacentConsumer(Level level, BlockPos node) {
        for (Direction dir : Direction.values()) {
            BlockPos next = node.relative(dir);
            if (level.getBlockEntity(next) instanceof ControllerBlockEntity consumer && isConsumer(consumer)) {
                return consumer;
            }
            if (level.getBlockState(next).getBlock() instanceof com.adastra.dyson.block.HatchBlock hatch
                    && hatch.kind() == com.adastra.dyson.multiblock.HatchKind.ORBITAL_DOCKING_PORT) {
                ControllerBlockEntity owner = ControllerBlockEntity.portOwner(level, next);
                if (owner != null && isConsumer(owner)) {
                    return owner;
                }
            }
        }
        return null;
    }

    /** Finds an accepting consumer (launch matrix / deconstructor) next to a rail node, directly or through a port. */
    @Nullable
    public static ControllerBlockEntity findAcceptingConsumer(Level level, BlockPos node, ItemStack payload) {
        for (Direction dir : Direction.values()) {
            BlockPos next = node.relative(dir);
            if (level.getBlockEntity(next) instanceof ControllerBlockEntity consumer
                    && isConsumer(consumer) && consumer.canAcceptPayload(payload)) {
                return consumer;
            }
            if (level.getBlockState(next).getBlock() instanceof com.adastra.dyson.block.HatchBlock hatch
                    && hatch.kind() == com.adastra.dyson.multiblock.HatchKind.ORBITAL_DOCKING_PORT) {
                ControllerBlockEntity owner = ControllerBlockEntity.portOwner(level, next);
                if (owner != null && isConsumer(owner) && owner.canAcceptPayload(payload)) {
                    return owner;
                }
            }
        }
        return null;
    }

    /**
     * Finds the route for a payload at {@code origin}: either an adjacent accepting consumer or the
     * ordered list of rail/turntable nodes to walk (first node = next step).
     */
    public static Route findRoute(ServerLevel level, BlockPos origin, ItemStack payload) {
        int moduleType = PayloadModules.typeOf(payload);
        if (moduleType < 0) {
            return computeRoute(level, origin, payload);
        }
        long now = level.getGameTime();
        long epoch = ROUTE_EPOCH.get();
        Map<RouteKey, CachedRoute> cache = routeCache(level);
        RouteKey key = new RouteKey(origin.asLong(), moduleType);
        CachedRoute cached = cache.get(key);
        if (cached != null) {
            if (cached.epoch() == epoch && cached.expiresAt() >= now
                    && consumerStillAccepts(cached.route(), payload)) {
                return cached.route();
            }
            cache.remove(key);
        }
        Route route = computeRoute(level, origin, payload);
        if (cache.size() > MAX_CACHED_ROUTES) {
            cache.clear();
        }
        cache.put(key, new CachedRoute(route, now + ROUTE_TTL_TICKS, epoch));
        return route;
    }

    /** BFS over the rail/turntable graph, looking for an adjacent accepting consumer. */
    private static Route computeRoute(ServerLevel level, BlockPos origin, ItemStack payload) {
        if (!isRailNode(level, origin)) {
            return new Route(null, List.of());
        }
        if (!isTurntable(level, origin)) {
            ControllerBlockEntity direct = findAcceptingConsumer(level, origin, payload);
            if (direct != null) {
                return new Route(direct, List.of());
            }
        }
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        visited.add(origin);
        queue.add(origin);
        BlockPos target = null;
        while (!queue.isEmpty() && target == null) {
            BlockPos current = queue.poll();
            for (BlockPos next : neighbours(level, current)) {
                if (!visited.add(next)) {
                    continue;
                }
                parent.put(next, current);
                queue.add(next);
                if (!isTurntable(level, next) && findAcceptingConsumer(level, next, payload) != null) {
                    target = next;
                    break;
                }
            }
        }
        if (target == null) {
            return new Route(null, List.of());
        }
        List<BlockPos> path = new ArrayList<>();
        BlockPos step = target;
        while (!step.equals(origin)) {
            path.add(step);
            step = parent.get(step);
        }
        Collections.reverse(path);
        return new Route(null, path);
    }

    /**
     * Next step when no consumer is reachable: ride the belt in its {@link HeavyRailBlock#FACING}
     * direction, or leave a formed turntable through its configured output side. Returns null when
     * the belt ends, the next node is occupied or the step is not a legal track connection.
     */
    @Nullable
    public static BlockPos nextBeltStep(ServerLevel level, BlockPos current) {
        if (level.getBlockEntity(current) instanceof ControllerBlockEntity controller
                && controller.type().kind == MultiblockType.Kind.TURNTABLE) {
            if (!controller.isFormed()) {
                return null;
            }
            for (BlockPos exit : exitRailPositions(controller)) {
                if (exit.getY() == turntableRailY(controller) && isRailNode(level, exit)
                        && !railPointsInto(level, exit, controller) && !isNodeOccupied(level, exit)) {
                    return exit;
                }
            }
            return null;
        }
        if (!isRailNode(level, current)) {
            return null;
        }
        var state = level.getBlockState(current);
        if (!(state.getBlock() instanceof HeavyRailBlock) || !state.hasProperty(HeavyRailBlock.FACING)) {
            return null;
        }
        BlockPos next = current.relative(state.getValue(HeavyRailBlock.FACING));
        List<BlockPos> candidates = neighbours(level, current);
        BlockPos step = null;
        if (candidates.contains(next)) {
            step = next;
        } else {
            // The belt points into a turntable footprint cell: ride onto the disc controller node.
            ControllerBlockEntity turntable = ControllerBlockEntity.turntableContaining(level, next);
            if (turntable != null && turntable.isFormed() && candidates.contains(turntable.getBlockPos())) {
                step = turntable.getBlockPos();
            }
        }
        if (step == null || isNodeOccupied(level, step)) {
            return null;
        }
        return step;
    }

    private static List<BlockPos> neighbours(ServerLevel level, BlockPos current) {
        if (level.getBlockEntity(current) instanceof ControllerBlockEntity controller
                && controller.type().kind == MultiblockType.Kind.TURNTABLE) {
            if (!controller.isFormed()) {
                return List.of();
            }
            List<BlockPos> exits = new ArrayList<>();
            for (BlockPos rail : exitRailPositions(controller)) {
                if (isRailNode(level, rail) && rail.getY() == turntableRailY(controller)
                        && !railPointsInto(level, rail, controller)) {
                    exits.add(rail);
                }
            }
            return exits;
        }
        List<BlockPos> result = new ArrayList<>();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos next = current.relative(dir);
            if (isRailNode(level, next)) {
                if (isTurntable(level, next)) {
                    if (level.getBlockEntity(next) instanceof ControllerBlockEntity turntable
                            && turntable.isFormed() && turntableRailY(turntable) == current.getY()
                            && isEntryRail(turntable, current) && railPointsInto(level, current, turntable)) {
                        result.add(next);
                    }
                } else {
                    result.add(next);
                }
                continue;
            }
            ControllerBlockEntity turntable = ControllerBlockEntity.turntableContaining(level, next);
            if (turntable != null && turntable.isFormed() && turntableRailY(turntable) == current.getY()
                    && isEntryRail(turntable, current) && railPointsInto(level, current, turntable)
                    && !result.contains(turntable.getBlockPos())) {
                result.add(turntable.getBlockPos());
            }
        }
        return result;
    }
}
