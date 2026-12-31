package com.adastra.dyson.world;

import com.adastra.dyson.entity.PayloadModuleEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Per-server index of which conveyor node each payload entity occupies or is moving into.
 *
 * <p>{@link PayloadRouting#isNodeOccupied} used to run an {@code getEntitiesOfClass} AABB query
 * (17x17x17 box) for every check, which scales with the number of payloads near the node. Payload
 * entities now register their {@code currentNode} / {@code nextNode} here whenever those fields
 * change, so an occupancy check is a hash lookup. The index is owned by the server instance and
 * pruned on server stop and dimension unload; entries of entities that were removed without going
 * through {@link PayloadModuleEntity#remove} are pruned lazily on lookup.</p>
 */
public final class PayloadOccupancy {
    private static final Map<MinecraftServer, Map<ResourceKey<Level>, LevelIndex>> BY_SERVER = new WeakHashMap<>();

    private static final class LevelIndex {
        final Map<Long, List<PayloadModuleEntity>> byCell = new HashMap<>();
        final Map<PayloadModuleEntity, long[]> byEntity = new IdentityHashMap<>();
    }

    private PayloadOccupancy() {
    }

    private static LevelIndex index(ServerLevel level) {
        return BY_SERVER.computeIfAbsent(level.getServer(), key -> new HashMap<>())
                .computeIfAbsent(level.dimension(), key -> new LevelIndex());
    }

    /** Registers the cells a payload currently occupies (its current node and the node it is moving into). */
    public static void update(ServerLevel level, PayloadModuleEntity entity, @Nullable BlockPos current, @Nullable BlockPos next) {
        LevelIndex index = index(level);
        long[] old = index.byEntity.remove(entity);
        if (old != null) {
            for (long cell : old) {
                unlink(index, cell, entity);
            }
        }
        long a = current == null ? Long.MIN_VALUE : current.asLong();
        long b = next == null ? Long.MIN_VALUE : next.asLong();
        if (a == Long.MIN_VALUE && b == Long.MIN_VALUE) {
            return;
        }
        long[] cells;
        if (a == Long.MIN_VALUE) {
            cells = new long[]{b};
        } else if (b == Long.MIN_VALUE || b == a) {
            cells = new long[]{a};
        } else {
            cells = new long[]{a, b};
        }
        index.byEntity.put(entity, cells);
        for (long cell : cells) {
            List<PayloadModuleEntity> list = index.byCell.computeIfAbsent(cell, key -> new ArrayList<>(1));
            if (!list.contains(entity)) {
                list.add(entity);
            }
        }
    }

    /** Removes a payload from the index (called when the entity is removed from the level). */
    public static void remove(ServerLevel level, PayloadModuleEntity entity) {
        Map<ResourceKey<Level>, LevelIndex> dimensions = BY_SERVER.get(level.getServer());
        if (dimensions == null) {
            return;
        }
        LevelIndex index = dimensions.get(level.dimension());
        if (index == null) {
            return;
        }
        long[] old = index.byEntity.remove(entity);
        if (old != null) {
            for (long cell : old) {
                unlink(index, cell, entity);
            }
        }
    }

    private static void unlink(LevelIndex index, long cell, PayloadModuleEntity entity) {
        List<PayloadModuleEntity> list = index.byCell.get(cell);
        if (list == null) {
            return;
        }
        list.remove(entity);
        if (list.isEmpty()) {
            index.byCell.remove(cell);
        }
    }

    /**
     * True when a live payload entity currently occupies the given node: its current or next node
     * is the node, it is not removed, and it is physically near the node (entities with a broken
     * position from an older save, e.g. NaN or far away, never block a node forever).
     */
    public static boolean isOccupied(ServerLevel level, BlockPos node) {
        Map<ResourceKey<Level>, LevelIndex> dimensions = BY_SERVER.get(level.getServer());
        if (dimensions == null) {
            return false;
        }
        LevelIndex index = dimensions.get(level.dimension());
        if (index == null) {
            return false;
        }
        List<PayloadModuleEntity> list = index.byCell.get(node.asLong());
        if (list == null || list.isEmpty()) {
            return false;
        }
        double cx = node.getX() + 0.5;
        double cy = node.getY() + 0.5;
        double cz = node.getZ() + 0.5;
        Iterator<PayloadModuleEntity> iterator = list.iterator();
        boolean occupied = false;
        while (iterator.hasNext()) {
            PayloadModuleEntity entity = iterator.next();
            if (entity.isRemoved()) {
                // Removed without unregistering (e.g. chunk unload): prune lazily.
                iterator.remove();
                index.byEntity.remove(entity);
                continue;
            }
            if (occupied || !entity.occupies(node)) {
                continue;
            }
            double dx = entity.getX() - cx;
            double dy = entity.getY() - cy;
            double dz = entity.getZ() - cz;
            // A payload resting on a node or sliding to the disc centre is never more than ~4.5 blocks away.
            if (Double.isNaN(dx + dy + dz) || dx * dx + dy * dy + dz * dz > 36.0) {
                continue;
            }
            occupied = true;
        }
        if (list.isEmpty()) {
            index.byCell.remove(node.asLong());
        }
        return occupied;
    }

    /** Drops all indexes of a stopping server. */
    public static void discard(MinecraftServer server) {
        BY_SERVER.remove(server);
    }

    /** Drops the index of an unloading dimension. */
    public static void onLevelUnload(ServerLevel level) {
        Map<ResourceKey<Level>, LevelIndex> dimensions = BY_SERVER.get(level.getServer());
        if (dimensions != null) {
            dimensions.remove(level.dimension());
        }
    }
}
