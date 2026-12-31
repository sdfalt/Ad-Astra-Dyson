package com.adastra.dyson.energy;

import com.adastra.dyson.Config;
import com.adastra.dyson.block.EnergyConduitBlock;
import com.adastra.dyson.blockentity.EnergyPipeBlockEntity;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.ModEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * FE transfer through connected filled energy pipes.
 *
 * <p>Every tick each connected pipe network moves energy from adjacent extractable storages to
 * adjacent insertable storages, limited by the bottleneck throughput of the pipes in the network.
 * Redstone and resonant pipes are direct (buffer-less): with no output attached nothing is
 * extracted, so input energy dissipates.</p>
 *
 * <p>Cryo-solidified pipes additionally carry a per-segment buffer ({@link Config#CRYO_PIPE_BUFFER},
 * 100,000,000 FE by default). Within a tick the network first fills the buffers of its cryo
 * segments from the sources, then drains them into the sinks, and finally passes any remaining
 * throughput straight from sources to sinks when the buffers are full. With no consumer attached
 * the buffers simply charge up to their capacity; the stored FE is saved with the pipe and is
 * exposed as a normal energy capability so hatches, controllers and machines can also push/pull
 * it directly.</p>
 */
public final class EnergyNetwork {
    private static final class TickState {
        long tick = Long.MIN_VALUE;
        final Set<Long> processed = new HashSet<>();
        /** Cached network topology per origin pipe cell, valid for {@link #topologyEpoch}. */
        final Map<Long, Topology> topologies = new HashMap<>();
        long topologyEpoch = Long.MIN_VALUE;
    }

    private record Endpoint(BlockPos pos, IEnergyStorage storage) {
    }

    /** A non-pipe neighbour of the network and the face used for its capability lookup. */
    private record EndpointRef(BlockPos pos, Direction side) {
    }

    /**
     * Immutable result of one pipe-network flood fill. The throughput is derived from the pipe
     * kinds present and the current config values on every tick, so a config change applies
     * without rebuilding the topology.
     */
    private record Topology(List<BlockPos> pipes, List<Long> pipeCells, List<EndpointRef> endpoints,
                            boolean redstone, boolean resonant, boolean cryo) {
        int throughput() {
            int limit = Integer.MAX_VALUE;
            if (redstone) {
                limit = Math.min(limit, Config.REDSTONE_PIPE_THROUGHPUT.get());
            }
            if (resonant) {
                limit = Math.min(limit, Config.RESONANT_PIPE_THROUGHPUT.get());
            }
            if (cryo) {
                limit = Math.min(limit, Config.CRYO_PIPE_THROUGHPUT.get());
            }
            return limit;
        }
    }

    /**
     * Bumped whenever a pipe or a block next to a pipe is placed/removed (see
     * {@code EnergyPipeBlock.updateShape} / {@code EnergyConduitBlock.onPlace/onRemove}). All cached
     * topologies are rebuilt lazily on the next tick after a bump; while the base is static no
     * flood fill or neighbour scan happens at all.
     */
    private static final java.util.concurrent.atomic.AtomicLong TOPOLOGY_EPOCH =
            new java.util.concurrent.atomic.AtomicLong();

    /** Invalidates every cached pipe topology (called from block placement/removal/neighbour updates). */
    public static void invalidateTopology() {
        TOPOLOGY_EPOCH.incrementAndGet();
    }

    /**
     * Per-server, per-dimension tick state. Keyed by the server instance so a new world/server
     * never inherits stale entries; dropped on server stop and pruned per dimension on unload.
     */
    private static final Map<MinecraftServer, Map<ResourceKey<Level>, TickState>> STATES = new WeakHashMap<>();

    private EnergyNetwork() {
    }

    public static int throughputOf(EnergyConduitBlock conduit) {
        if (conduit == ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get()) {
            return Config.CRYO_PIPE_THROUGHPUT.get();
        }
        if (conduit == ModRegistry.RESONANCE_ENERGY_PIPE.get()) {
            return Config.RESONANT_PIPE_THROUGHPUT.get();
        }
        return Config.REDSTONE_PIPE_THROUGHPUT.get();
    }

    /** Drops all per-dimension state of a stopping server. */
    public static void discard(MinecraftServer server) {
        STATES.remove(server);
    }

    /** Drops the state of an unloading dimension. */
    public static void onLevelUnload(ServerLevel level) {
        Map<ResourceKey<Level>, TickState> states = STATES.get(level.getServer());
        if (states != null) {
            states.remove(level.dimension());
        }
    }

    public static void tick(ServerLevel level, BlockPos origin) {
        TickState state = STATES.computeIfAbsent(level.getServer(), key -> new HashMap<>())
                .computeIfAbsent(level.dimension(), key -> new TickState());
        long now = level.getGameTime();
        if (state.tick != now) {
            state.tick = now;
            state.processed.clear();
        }
        if (!state.processed.add(origin.asLong())) {
            return;
        }
        if (!(level.getBlockState(origin).getBlock() instanceof EnergyConduitBlock)) {
            return;
        }

        Topology topology = topologyFor(level, state, origin);
        for (long cell : topology.pipeCells()) {
            state.processed.add(cell);
        }
        if (topology.throughput() <= 0) {
            return;
        }

        // Endpoint capabilities and pipe buffers are resolved fresh every tick (a machine can
        // change its stored energy or expose a new capability), only the network shape is cached.
        List<Endpoint> endpoints = new ArrayList<>(topology.endpoints().size());
        for (EndpointRef ref : topology.endpoints()) {
            IEnergyStorage storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, ref.pos(), ref.side());
            if (storage != null) {
                endpoints.add(new Endpoint(ref.pos(), storage));
            }
        }

        List<EnergyPipeBlockEntity> buffers = new ArrayList<>();
        for (BlockPos pipePos : topology.pipes()) {
            if (level.getBlockEntity(pipePos) instanceof EnergyPipeBlockEntity pipe && pipe.hasEnergyBuffer()) {
                buffers.add(pipe);
            }
        }
        if (endpoints.isEmpty() && buffers.isEmpty()) {
            return;
        }

        List<Endpoint> sources = new ArrayList<>();
        List<Endpoint> sinks = new ArrayList<>();
        Set<BlockPos> sourcePositions = new HashSet<>();
        for (Endpoint endpoint : endpoints) {
            IEnergyStorage storage = endpoint.storage();
            if (storage.canExtract() && storage.extractEnergy(Integer.MAX_VALUE, true) > 0) {
                sources.add(endpoint);
                sourcePositions.add(endpoint.pos());
            }
        }
        long sinkCapacity = 0;
        for (Endpoint endpoint : endpoints) {
            IEnergyStorage storage = endpoint.storage();
            if (sourcePositions.contains(endpoint.pos()) || !storage.canReceive()) {
                continue;
            }
            int accepted = storage.receiveEnergy(Integer.MAX_VALUE, true);
            if (accepted > 0) {
                sinks.add(endpoint);
                sinkCapacity += accepted;
            }
        }
        if (sources.isEmpty() && sinks.isEmpty()) {
            return;
        }
        if (buffers.isEmpty() && (sources.isEmpty() || sinks.isEmpty())) {
            return;
        }

        long budget = topology.throughput();
        if (!buffers.isEmpty()) {
            if (!sources.isEmpty()) {
                budget = fillBuffers(sources, buffers, budget);
            }
            if (!sinks.isEmpty() && budget > 0) {
                budget = drainBuffers(buffers, sinks, budget);
            }
        }
        if (budget > 0 && !sources.isEmpty() && !sinks.isEmpty()) {
            directTransfer(sources, sinks, Math.min(budget, sinkCapacity));
        }
    }

    private static Topology topologyFor(ServerLevel level, TickState state, BlockPos origin) {
        long epoch = TOPOLOGY_EPOCH.get();
        if (state.topologyEpoch != epoch) {
            state.topologies.clear();
            state.topologyEpoch = epoch;
        }
        long key = origin.asLong();
        Topology topology = state.topologies.get(key);
        if (topology == null) {
            topology = buildTopology(level, origin);
            state.topologies.put(key, topology);
        }
        return topology;
    }

    /** Flood fill of the connected filled-pipe network starting at {@code origin}. */
    private static Topology buildTopology(ServerLevel level, BlockPos origin) {
        Set<Long> pipeCells = new HashSet<>();
        Set<Long> endpointSeen = new HashSet<>();
        List<BlockPos> pipes = new ArrayList<>();
        List<EndpointRef> endpoints = new ArrayList<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        pipeCells.add(origin.asLong());
        pipes.add(origin);
        queue.add(origin);
        boolean redstone = false;
        boolean resonant = false;
        boolean cryo = false;
        while (!queue.isEmpty()) {
            BlockPos pipePos = queue.poll();
            BlockState pipeState = level.getBlockState(pipePos);
            if (!(pipeState.getBlock() instanceof EnergyConduitBlock conduit)) {
                continue;
            }
            if (conduit == ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get()) {
                cryo = true;
            } else if (conduit == ModRegistry.RESONANCE_ENERGY_PIPE.get()) {
                resonant = true;
            } else {
                redstone = true;
            }
            for (Direction dir : Direction.values()) {
                BlockPos next = pipePos.relative(dir);
                long nextKey = next.asLong();
                if (pipeCells.contains(nextKey)) {
                    continue;
                }
                if (level.getBlockState(next).getBlock() instanceof EnergyConduitBlock) {
                    pipeCells.add(nextKey);
                    pipes.add(next);
                    queue.add(next);
                } else if (endpointSeen.add(nextKey)) {
                    endpoints.add(new EndpointRef(next, dir.getOpposite()));
                }
            }
        }
        return new Topology(List.copyOf(pipes), List.copyOf(pipeCells), List.copyOf(endpoints),
                redstone, resonant, cryo);
    }

    /** Fills the cryo pipe buffers from the external sources, spreading the intake evenly over the segments. */
    private static long fillBuffers(List<Endpoint> sources, List<EnergyPipeBlockEntity> buffers, long budget) {
        long totalRoom = 0;
        for (EnergyPipeBlockEntity pipe : buffers) {
            ModEnergyStorage buf = pipe.energy();
            totalRoom += Math.max(0, buf.getMaxEnergyStored() - buf.getEnergyStored());
        }
        long toMove = Math.min(budget, totalRoom);
        if (toMove <= 0) {
            return budget;
        }
        long moved = 0;
        int remainingBuffers = buffers.size();
        int sourceIndex = 0;
        for (EnergyPipeBlockEntity pipe : buffers) {
            long left = toMove - moved;
            if (left <= 0) {
                break;
            }
            long share = (left + remainingBuffers - 1) / remainingBuffers;
            ModEnergyStorage buf = pipe.energy();
            long want = Math.min(share, buf.getMaxEnergyStored() - buf.getEnergyStored());
            int attempts = 0;
            while (want > 0 && attempts < sources.size() * 2) {
                Endpoint source = sources.get(sourceIndex % sources.size());
                sourceIndex++;
                attempts++;
                int available = source.storage().extractEnergy((int) Math.min(Integer.MAX_VALUE, want), true);
                if (available <= 0) {
                    continue;
                }
                int extracted = source.storage().extractEnergy(available, false);
                if (extracted <= 0) {
                    continue;
                }
                int accepted = buf.receiveInternal(extracted, false);
                if (accepted < extracted) {
                    // Should not happen (room was checked); hand the excess back to the source.
                    source.storage().receiveEnergy(extracted - accepted, false);
                }
                want -= accepted;
                moved += accepted;
            }
            remainingBuffers--;
        }
        return budget - moved;
    }

    /** Drains the cryo pipe buffers into the external sinks, spreading the output evenly over the segments. */
    private static long drainBuffers(List<EnergyPipeBlockEntity> buffers, List<Endpoint> sinks, long budget) {
        long totalStored = 0;
        for (EnergyPipeBlockEntity pipe : buffers) {
            totalStored += pipe.energy().getEnergyStored();
        }
        long limit = Math.min(budget, totalStored);
        if (limit <= 0) {
            return budget;
        }
        long moved = 0;
        int sinkIndex = 0;
        int attempts = 0;
        while (moved < limit && attempts < sinks.size() * 3) {
            Endpoint sink = sinks.get(sinkIndex % sinks.size());
            sinkIndex++;
            attempts++;
            int canAccept = sink.storage().receiveEnergy((int) Math.min(Integer.MAX_VALUE, limit - moved), true);
            if (canAccept <= 0) {
                continue;
            }
            long remaining = canAccept;
            int start = sinkIndex % buffers.size();
            int leftCount = buffers.size();
            for (int i = 0; i < buffers.size() && remaining > 0; i++) {
                EnergyPipeBlockEntity pipe = buffers.get((start + i) % buffers.size());
                long share = (remaining + leftCount - 1) / leftCount;
                int extracted = pipe.energy().extractInternal((int) Math.min(Integer.MAX_VALUE, share), false);
                remaining -= extracted;
                leftCount--;
            }
            long drained = canAccept - remaining;
            if (drained <= 0) {
                continue;
            }
            int accepted = sink.storage().receiveEnergy((int) drained, false);
            if (accepted < drained) {
                // Should not happen right after a simulation; put the rest back into the buffers.
                long refund = drained - accepted;
                for (EnergyPipeBlockEntity pipe : buffers) {
                    if (refund <= 0) {
                        break;
                    }
                    refund -= pipe.energy().receiveInternal((int) Math.min(Integer.MAX_VALUE, refund), false);
                }
            }
            moved += accepted;
        }
        return budget - moved;
    }

    /** Direct source-to-sink transfer used by buffer-less networks and when the buffers are full. */
    private static void directTransfer(List<Endpoint> sources, List<Endpoint> sinks, long budget) {
        int sinkIndex = 0;
        for (Endpoint source : sources) {
            if (budget <= 0) {
                break;
            }
            int available = source.storage().extractEnergy((int) Math.min(Integer.MAX_VALUE, budget), true);
            if (available <= 0) {
                continue;
            }
            int extracted = source.storage().extractEnergy(available, false);
            if (extracted <= 0) {
                continue;
            }
            budget -= extracted;
            long remaining = extracted;
            int attempts = 0;
            while (remaining > 0 && attempts < sinks.size() * 2) {
                Endpoint sink = sinks.get(sinkIndex % sinks.size());
                sinkIndex++;
                attempts++;
                int accepted = sink.storage().receiveEnergy((int) Math.min(Integer.MAX_VALUE, remaining), false);
                if (accepted > 0) {
                    remaining -= accepted;
                }
            }
        }
    }
}
