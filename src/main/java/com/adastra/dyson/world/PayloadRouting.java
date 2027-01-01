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
import java.util.function.Predicate;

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

    /** World position where a payload rests on a node: belt top or turntable disc top (centred on the disc). */
    public static Vec3 nodeSurface(Level level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof ControllerBlockEntity controller
                && controller.type().kind == MultiblockType.Kind.TURNTABLE) {
            // The turntable node is the controller block (base layer); its disc surface is on the
            // rail layer above, at exactly the same height as the conveyor belt surface.
            BlockPos center = controller.turntableCenter();
            return new Vec3(center.getX() + 0.5, pos.getY() + TurntableRouting.turntableSurfaceOffset(), center.getZ() + 0.5);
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

    /** Current topology epoch: bumped whenever rails, controllers or ports change (clients use it to refresh panels). */
    public static long routeEpoch() {
        return ROUTE_EPOCH.get();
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

    /**
     * Finds a rail node to re-seat a payload whose current node disappeared (belt or turntable
     * controller removed): the cell itself, its 6 neighbours, then horizontal rings of radius
     * 2..4 on the same layer and one above/below. This lets a payload sitting on a removed belt
     * roll onto a nearby belt and a payload on a broken turntable disc re-seat onto a belt four
     * cells away instead of floating in place forever. Pure predicate form for self tests.
     */
    @Nullable
    public static BlockPos findRecoveryNode(BlockPos near, Predicate<BlockPos> isRailNode) {
        return findRecoveryNode(near, isRailNode, pos -> false);
    }

    /**
     * Same as {@link #findRecoveryNode(BlockPos, Predicate)} but ring candidates (radius 2..4)
     * are only accepted when the straight path from {@code near} to the candidate does not pass
     * through a blocked cell, so a payload never re-seats through a wall or floor.
     */
    @Nullable
    public static BlockPos findRecoveryNode(BlockPos near, Predicate<BlockPos> isRailNode,
                                            Predicate<BlockPos> isBlocked) {
        if (isRailNode.test(near)) {
            return near;
        }
        for (Direction dir : Direction.values()) {
            BlockPos candidate = near.relative(dir);
            if (isRailNode.test(candidate)) {
                return candidate;
            }
        }
        for (int radius = 2; radius <= 4; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
                        continue;
                    }
                    for (int dy : new int[]{0, -1, 1}) {
                        BlockPos candidate = near.offset(dx, dy, dz);
                        if (!isRailNode.test(candidate)) {
                            continue;
                        }
                        if (!pathClear(near, candidate, isBlocked)) {
                            continue;
                        }
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    /**
     * Checks whether either axis-aligned path from {@code from} to {@code to} (X -> Z -> Y or
     * Z -> X -> Y) has no blocked intermediate cell, so an L-shaped detour around a wall is accepted.
     */
    private static boolean pathClear(BlockPos from, BlockPos to, Predicate<BlockPos> isBlocked) {
        return pathClear(from, to, isBlocked, true) || pathClear(from, to, isBlocked, false);
    }

    /** One axis-aligned path: {@code xFirst} = X -> Z -> Y, otherwise Z -> X -> Y. */
    private static boolean pathClear(BlockPos from, BlockPos to, Predicate<BlockPos> isBlocked, boolean xFirst) {
        int x = from.getX();
        int y = from.getY();
        int z = from.getZ();
        int tx = to.getX();
        int ty = to.getY();
        int tz = to.getZ();
        if (xFirst) {
            while (x != tx) {
                x += Integer.signum(tx - x);
                if (!isIntermediateEnd(x, y, z, tx, ty, tz) && isBlocked.test(new BlockPos(x, y, z))) {
                    return false;
                }
            }
            while (z != tz) {
                z += Integer.signum(tz - z);
                if (!isIntermediateEnd(x, y, z, tx, ty, tz) && isBlocked.test(new BlockPos(x, y, z))) {
                    return false;
                }
            }
        } else {
            while (z != tz) {
                z += Integer.signum(tz - z);
                if (!isIntermediateEnd(x, y, z, tx, ty, tz) && isBlocked.test(new BlockPos(x, y, z))) {
                    return false;
                }
            }
            while (x != tx) {
                x += Integer.signum(tx - x);
                if (!isIntermediateEnd(x, y, z, tx, ty, tz) && isBlocked.test(new BlockPos(x, y, z))) {
                    return false;
                }
            }
        }
        while (y != ty) {
            y += Integer.signum(ty - y);
            if (!isIntermediateEnd(x, y, z, tx, ty, tz) && isBlocked.test(new BlockPos(x, y, z))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isIntermediateEnd(int x, int y, int z, int tx, int ty, int tz) {
        return x == tx && y == ty && z == tz;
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
            yaw = TurntableRouting.turntableYaw(level, node);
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
                    int side = TurntableRouting.rimSide(turntable, next, dir.getOpposite());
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
            for (BlockPos exit : TurntableRouting.exitRailPositions(controller)) {
                if (exit.getY() == TurntableRouting.turntableRailY(controller) && isRailNode(level, exit)
                        && !TurntableRouting.railPointsInto(level, exit, controller) && !isNodeOccupied(level, exit)) {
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
            for (BlockPos rail : TurntableRouting.exitRailPositions(controller)) {
                if (isRailNode(level, rail) && rail.getY() == TurntableRouting.turntableRailY(controller)
                        && !TurntableRouting.railPointsInto(level, rail, controller)) {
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
                            && turntable.isFormed() && TurntableRouting.turntableRailY(turntable) == current.getY()
                            && TurntableRouting.isEntryRail(turntable, current) && TurntableRouting.railPointsInto(level, current, turntable)) {
                        result.add(next);
                    }
                } else {
                    result.add(next);
                }
                continue;
            }
            ControllerBlockEntity turntable = ControllerBlockEntity.turntableContaining(level, next);
            if (turntable != null && turntable.isFormed() && TurntableRouting.turntableRailY(turntable) == current.getY()
                    && TurntableRouting.isEntryRail(turntable, current) && TurntableRouting.railPointsInto(level, current, turntable)
                    && !result.contains(turntable.getBlockPos())) {
                result.add(turntable.getBlockPos());
            }
        }
        return result;
    }
}
