package com.adastra.dyson.blockentity;

import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.multiblock.MultiblockValidator;
import com.adastra.dyson.network.SyncControllerStatusPayload;
import com.adastra.dyson.util.ChannelRules;
import com.adastra.dyson.world.ControllerChannels;
import com.adastra.dyson.world.ControllerIndex;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.TurntableRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Structure validation, per-server index maintenance (turntable footprint cells, docking ports,
 * station receivers, launch pads) and forced-chunk bookkeeping of a controller. Split out of
 * {@link ControllerBlockEntity} so the block entity only keeps state, persistence and ticking.
 */
final class ControllerStructure {
    private ControllerStructure() {
    }

    /**
     * The 49 footprint cells of a c.formed turntable on the belt/disc travel layer (7x7 at
     * {@code controller Y + 1}); the 7x7x1 base itself sits one block lower, so the disc is flush
     * with the conveyor belts instead of sticking up above them.
     */
    static long[] turntableCells(ControllerBlockEntity c) {
        BlockPos center = c.turntableCenter();
        int railY = center.getY() + TurntableRouting.TURNTABLE_RAIL_OFFSET;
        long[] cells = new long[49];
        int i = 0;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                cells[i++] = new BlockPos(center.getX() + dx, railY, center.getZ() + dz).asLong();
            }
        }
        return cells;
    }

    /** Publishes this controller's formed state to the per-server index, pruning it when unformed/removed. */
    static void updateIndex(ControllerBlockEntity c) {
        Level level = c.getLevel();
        if (level == null || level.isClientSide) {
            return;
        }
        ControllerIndex index = ControllerIndex.of(c.getLevel());
        ResourceKey<Level> dimension = level.dimension();
        boolean active = c.formed && !c.isRemoved();

        long[] cells = active && c.type().kind == MultiblockType.Kind.TURNTABLE ? turntableCells(c) : null;
        if (!Arrays.equals(cells, c.indexedTurntableCells)) {
            if (c.indexedTurntableCells != null) {
                index.removeTurntableCells(dimension, c.indexedTurntableCells, c);
            }
            if (cells != null) {
                index.putTurntableCells(dimension, cells, c);
            }
            c.indexedTurntableCells = cells;
            PayloadRouting.invalidateRoutes();
        }

        List<BlockPos> ports = active ? c.portPositions() : List.of();
        if (!ports.equals(c.indexedPorts)) {
            index.setPorts(dimension, c, ports);
            c.indexedPorts = ports.isEmpty() ? List.of() : List.copyOf(ports);
            PayloadRouting.invalidateRoutes();
        }

        if (active && c.type().kind == MultiblockType.Kind.STATION_RECEIVER) {
            index.putStationReceiver(dimension, c);
        } else {
            index.removeStationReceiver(dimension, c.getBlockPos());
        }
        if (active && c.type().kind == MultiblockType.Kind.LAUNCH_PAD) {
            index.putLaunchPad(dimension, c);
        } else {
            index.removeLaunchPad(dimension, c.getBlockPos());
        }
    }

    /** Removes this controller from every index (called when the block entity is removed). */
    static void removeIndex(ControllerBlockEntity c) {
        Level level = c.getLevel();
        if (level == null) {
            return;
        }
        ControllerIndex index = ControllerIndex.of(c.getLevel());
        ResourceKey<Level> dimension = level.dimension();
        if (c.indexedTurntableCells != null) {
            index.removeTurntableCells(dimension, c.indexedTurntableCells, c);
            c.indexedTurntableCells = null;
        }
        if (!c.indexedPorts.isEmpty()) {
            index.setPorts(dimension, c, List.of());
            c.indexedPorts = List.of();
        }
        index.removeStationReceiver(dimension, c.getBlockPos());
        index.removeLaunchPad(dimension, c.getBlockPos());
        PayloadRouting.invalidateRoutes();
    }

    /**
     * Keeps the chunk of a formed launch pad / station receiver force-loaded (entity-ticking) so
     * the cross-dimension cargo launch keeps working while no player is nearby. Reference counted
     * per chunk (in {@link ControllerIndex}) because several controllers can share a chunk.
     */
    static void updateChunkForce(ControllerBlockEntity c, ServerLevel level) {
        boolean want = c.formed && (c.type().kind == MultiblockType.Kind.LAUNCH_PAD
                || c.type().kind == MultiblockType.Kind.STATION_RECEIVER);
        if (want == c.chunkForced) {
            return;
        }
        ControllerIndex index = ControllerIndex.of(c.getLevel());
        if (want) {
            c.chunkForced = true;
            index.acquireForcedChunk(level, c.getBlockPos());
        } else {
            c.chunkForced = false;
            index.releaseForcedChunk(level, c.getBlockPos());
        }
    }

    // ---- structure validation -----------------------------------------------------------
    static void validate(ControllerBlockEntity c, ServerLevel level) {
        Direction facing = c.getBlockState().getValue(ControllerBlock.FACING);
        MultiblockValidator.Match match = MultiblockValidator.validate(level, c.getBlockPos(), facing, c.type());
        boolean wasFormed = c.formed;
        boolean changed = match.formed != c.formed || !match.reason.equals(c.status);
        c.formed = match.formed;
        c.status = match.reason;
        c.hatches = match.hatches;
        updateIndex(c);
        updateChunkForce(c, level);
        // Channel allocation: every time the structure is newly built or rebuilt (and whenever a
        // loaded/older save has a duplicate channel), start from 0 and pick the lowest channel that
        // is not occupied by another formed controller of the same kind.
        if (c.formed && c.supportsChannel()) {
            boolean conflict = ControllerChannels.findOwner(level.getServer(), c.type().kind, c.channel, c) != null;
            int previousChannel = c.channel;
            int assigned = ChannelRules.assignOnFormation(previousChannel, wasFormed, conflict, ControllerBlockEntity.CHANNEL_MAX,
                    value -> ControllerChannels.findOwner(level.getServer(), c.type().kind, value, c) != null);
            if (assigned != previousChannel) {
                c.channel = assigned;
                changed = true;
                c.channelConflictNotified = false;
                notifyNearbyChannel(c, level, "message.ad_astra_dyson.channel.auto", assigned);
            } else if (conflict && !c.channelConflictNotified) {
                // Duplicate c.channel and every c.channel of this role is taken: keep the current value
                // and tell nearby players once.
                c.channelConflictNotified = true;
                notifyNearbyChannel(c, level, "message.ad_astra_dyson.channel.no_free", previousChannel);
            } else if (!conflict) {
                c.channelConflictNotified = false;
            }
        }
        if (changed) {
            PayloadRouting.invalidateRoutes();
            c.setChanged();
            c.syncToClient();
            if (!c.status.isEmpty() || c.formed) {
                SyncControllerStatusPayload payload = new SyncControllerStatusPayload(c.getBlockPos(), c.status.toComponent());
                for (ServerPlayer player : level.players()) {
                    if (player.distanceToSqr(c.getBlockPos().getX(), c.getBlockPos().getY(), c.getBlockPos().getZ()) <= 64.0 * 64.0) {
                        PacketDistributor.sendToPlayer(player, payload);
                    }
                }
            }
        }
    }

    /** Sends an action-bar notice (e.g. "channel auto-set to N") to players near this controller. */
    private static void notifyNearbyChannel(ControllerBlockEntity c, ServerLevel level, String key, int value) {
        Component message = Component.translatable(key, value);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(c.getBlockPos().getX() + 0.5, c.getBlockPos().getY() + 0.5,
                    c.getBlockPos().getZ() + 0.5) <= 64.0 * 64.0) {
                player.displayClientMessage(message, true);
            }
        }
    }

}
