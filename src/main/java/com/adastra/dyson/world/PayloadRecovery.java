package com.adastra.dyson.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Re-seating search for a payload module whose current rail node disappeared (belt or turntable
 * controller removed). Kept separate from {@link PayloadRouting} and expressed with plain
 * predicates so the self tests can cover it without a world.
 */
public final class PayloadRecovery {
    private PayloadRecovery() {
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
     * True when {@code to} is reachable from {@code from} through unblocked cells inside the
     * bounding box of both endpoints expanded by one cell in every direction (a small BFS, so
     * arbitrary detours around walls are accepted instead of only two fixed L-shaped paths).
     */
    private static boolean pathClear(BlockPos from, BlockPos to, Predicate<BlockPos> isBlocked) {
        int minX = Math.min(from.getX(), to.getX()) - 1;
        int maxX = Math.max(from.getX(), to.getX()) + 1;
        int minY = Math.min(from.getY(), to.getY()) - 1;
        int maxY = Math.max(from.getY(), to.getY()) + 1;
        int minZ = Math.min(from.getZ(), to.getZ()) - 1;
        int maxZ = Math.max(from.getZ(), to.getZ()) + 1;
        Deque<BlockPos> queue = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        queue.add(from);
        visited.add(from.asLong());
        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            if (current.equals(to)) {
                return true;
            }
            for (Direction dir : Direction.values()) {
                BlockPos next = current.relative(dir);
                if (next.getX() < minX || next.getX() > maxX || next.getY() < minY || next.getY() > maxY
                        || next.getZ() < minZ || next.getZ() > maxZ) {
                    continue;
                }
                if (!visited.add(next.asLong())) {
                    continue;
                }
                if (!next.equals(to) && isBlocked.test(next)) {
                    continue;
                }
                queue.add(next);
            }
        }
        return false;
    }
}
