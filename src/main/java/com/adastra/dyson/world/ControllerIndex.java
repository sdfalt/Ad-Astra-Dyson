package com.adastra.dyson.world;

import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.multiblock.MultiblockType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Per-server runtime indexes of formed multiblock controllers.
 *
 * <p>Previously these were static maps keyed by dimension inside {@code ControllerBlockEntity},
 * cleared only when the whole server stopped: entries of an unloaded dimension lingered, the
 * turntable lookup linearly scanned every turntable of the dimension, and the state was shared
 * between successive server instances. The index now belongs to one {@link MinecraftServer}
 * (dropped on {@code ServerStoppedEvent}), is pruned per dimension on {@code LevelEvent.Unload},
 * and resolves turntables in O(1) through their 7x7 footprint cells.</p>
 *
 * <p>Forced-chunk reference counts live here too: formed launch pads and station receivers keep
 * their chunk force-loaded so cross-dimension cargo keeps ticking; the chunk force itself is not
 * released when a dimension unloads or the server stops (vanilla persists forced chunks, and the
 * controllers re-acquire their reference when the chunk loads again).</p>
 */
public final class ControllerIndex {
    private static final Map<MinecraftServer, ControllerIndex> BY_SERVER = new WeakHashMap<>();

    private final Map<ResourceKey<Level>, Map<Long, ControllerBlockEntity>> turntableCells = new HashMap<>();
    private final Map<ResourceKey<Level>, Map<BlockPos, ControllerBlockEntity>> ports = new HashMap<>();
    private final Map<ResourceKey<Level>, Map<BlockPos, ControllerBlockEntity>> stationReceivers = new HashMap<>();
    private final Map<ResourceKey<Level>, Map<BlockPos, ControllerBlockEntity>> launchPads = new HashMap<>();
    private final Map<ResourceKey<Level>, Map<Long, Integer>> forcedChunks = new HashMap<>();

    private ControllerIndex() {
    }

    public static ControllerIndex of(MinecraftServer server) {
        return BY_SERVER.computeIfAbsent(server, key -> new ControllerIndex());
    }

    /** Index of the server owning the level; a throwaway index for client levels (never stored). */
    public static ControllerIndex of(Level level) {
        MinecraftServer server = level.getServer();
        return server == null ? new ControllerIndex() : of(server);
    }

    /** Drops all indexes of a stopping server. Forced chunks stay forced (persisted by vanilla). */
    public static void discard(MinecraftServer server) {
        BY_SERVER.remove(server);
    }

    /** Drops the per-dimension indexes of an unloading level. */
    public void onLevelUnload(ResourceKey<Level> dimension) {
        turntableCells.remove(dimension);
        ports.remove(dimension);
        stationReceivers.remove(dimension);
        launchPads.remove(dimension);
        forcedChunks.remove(dimension);
    }

    // ---- turntables ------------------------------------------------------------------------

    public void putTurntableCells(ResourceKey<Level> dimension, long[] cells, ControllerBlockEntity turntable) {
        Map<Long, ControllerBlockEntity> map = turntableCells.computeIfAbsent(dimension, key -> new HashMap<>());
        for (long cell : cells) {
            map.put(cell, turntable);
        }
    }

    public void removeTurntableCells(ResourceKey<Level> dimension, long[] cells, ControllerBlockEntity turntable) {
        Map<Long, ControllerBlockEntity> map = turntableCells.get(dimension);
        if (map == null) {
            return;
        }
        for (long cell : cells) {
            map.remove(cell, turntable);
        }
        if (map.isEmpty()) {
            turntableCells.remove(dimension);
        }
    }

    public ControllerBlockEntity turntableAt(ResourceKey<Level> dimension, BlockPos cell) {
        Map<Long, ControllerBlockEntity> map = turntableCells.get(dimension);
        return map == null ? null : map.get(cell.asLong());
    }

    // ---- orbital docking ports --------------------------------------------------------------

    /** Replaces the ports owned by {@code owner} with the given positions. */
    public void setPorts(ResourceKey<Level> dimension, ControllerBlockEntity owner, List<BlockPos> newPorts) {
        Map<BlockPos, ControllerBlockEntity> map = ports.get(dimension);
        if (map != null) {
            map.values().removeIf(candidate -> candidate == owner);
            if (map.isEmpty()) {
                ports.remove(dimension);
            }
        }
        if (!newPorts.isEmpty()) {
            Map<BlockPos, ControllerBlockEntity> target = ports.computeIfAbsent(dimension, key -> new HashMap<>());
            for (BlockPos port : newPorts) {
                target.put(port.immutable(), owner);
            }
        }
    }

    public ControllerBlockEntity portOwner(ResourceKey<Level> dimension, BlockPos portPos) {
        Map<BlockPos, ControllerBlockEntity> map = ports.get(dimension);
        return map == null ? null : map.get(portPos);
    }

    // ---- station receivers -------------------------------------------------------------------

    public void putStationReceiver(ResourceKey<Level> dimension, ControllerBlockEntity receiver) {
        stationReceivers.computeIfAbsent(dimension, key -> new HashMap<>()).put(receiver.getBlockPos(), receiver);
    }

    public void removeStationReceiver(ResourceKey<Level> dimension, BlockPos pos) {
        Map<BlockPos, ControllerBlockEntity> map = stationReceivers.get(dimension);
        if (map != null) {
            map.remove(pos);
            if (map.isEmpty()) {
                stationReceivers.remove(dimension);
            }
        }
    }

    public Collection<ControllerBlockEntity> stationReceivers(ResourceKey<Level> dimension) {
        Map<BlockPos, ControllerBlockEntity> map = stationReceivers.get(dimension);
        return map == null ? List.of() : new ArrayList<>(map.values());
    }

    // ---- launch pads (channel uniqueness checks) --------------------------------------------

    public void putLaunchPad(ResourceKey<Level> dimension, ControllerBlockEntity pad) {
        launchPads.computeIfAbsent(dimension, key -> new HashMap<>()).put(pad.getBlockPos(), pad);
    }

    public void removeLaunchPad(ResourceKey<Level> dimension, BlockPos pos) {
        Map<BlockPos, ControllerBlockEntity> map = launchPads.get(dimension);
        if (map != null) {
            map.remove(pos);
            if (map.isEmpty()) {
                launchPads.remove(dimension);
            }
        }
    }

    /**
     * All formed controllers of the given kind across every loaded dimension (launch pads or
     * station receivers), used to keep cargo channels unique per controller kind.
     */
    public Collection<ControllerBlockEntity> controllers(MultiblockType.Kind kind) {
        Map<ResourceKey<Level>, Map<BlockPos, ControllerBlockEntity>> source =
                kind == MultiblockType.Kind.LAUNCH_PAD ? launchPads
                        : kind == MultiblockType.Kind.STATION_RECEIVER ? stationReceivers : Map.of();
        List<ControllerBlockEntity> result = new ArrayList<>();
        for (Map<BlockPos, ControllerBlockEntity> map : source.values()) {
            result.addAll(map.values());
        }
        return result;
    }

    // ---- forced chunks -----------------------------------------------------------------------

    /** Adds a force-load reference for the chunk containing {@code pos}. */
    public void acquireForcedChunk(ServerLevel level, BlockPos pos) {
        long chunkKey = ChunkPos.asLong(pos);
        Map<Long, Integer> counts = forcedChunks.computeIfAbsent(level.dimension(), key -> new HashMap<>());
        int next = counts.getOrDefault(chunkKey, 0) + 1;
        counts.put(chunkKey, next);
        if (next == 1) {
            level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, true);
        }
    }

    /** Releases one force-load reference; the chunk is unforced when the last reference is gone. */
    public void releaseForcedChunk(ServerLevel level, BlockPos pos) {
        Map<Long, Integer> counts = forcedChunks.get(level.dimension());
        if (counts == null) {
            return;
        }
        long chunkKey = ChunkPos.asLong(pos);
        int next = counts.getOrDefault(chunkKey, 0) - 1;
        if (next <= 0) {
            counts.remove(chunkKey);
            if (counts.isEmpty()) {
                forcedChunks.remove(level.dimension());
            }
            level.setChunkForced(pos.getX() >> 4, pos.getZ() >> 4, false);
        } else {
            counts.put(chunkKey, next);
        }
    }
}
