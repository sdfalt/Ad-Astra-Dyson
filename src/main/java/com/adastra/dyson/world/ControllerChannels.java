package com.adastra.dyson.world;

import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.multiblock.MultiblockType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/**
 * Cargo-channel rules shared by launch pads and station receivers: value clamping and lookup of
 * the formed controller already using a channel (one channel per role) / of the station receiver
 * listening on a channel. Split out of {@link ControllerBlockEntity}.
 */
public final class ControllerChannels {
    private ControllerChannels() {
    }

    /** Clamps a channel value to the valid 0..{@link ControllerBlockEntity#CHANNEL_MAX} range. */
    public static int clamp(int value) {
        return Math.max(ControllerBlockEntity.CHANNEL_MIN,
                Math.min(ControllerBlockEntity.CHANNEL_MAX, value));
    }

    /**
     * Finds another formed controller of the same kind (launch pad or station receiver) in any
     * loaded dimension that already uses {@code channel}; used so one channel can only be assigned
     * once per role (one launch pad and one station receiver per channel).
     */
    @Nullable
    public static ControllerBlockEntity findOwner(MinecraftServer server, MultiblockType.Kind kind,
                                                  int channel, @Nullable ControllerBlockEntity except) {
        if (kind != MultiblockType.Kind.LAUNCH_PAD && kind != MultiblockType.Kind.STATION_RECEIVER) {
            return null;
        }
        for (ControllerBlockEntity candidate : ControllerIndex.of(server).controllers(kind)) {
            if (candidate != null && candidate != except && !candidate.isRemoved() && candidate.isFormed()
                    && candidate.type().kind == kind && candidate.channel() == channel) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * First formed space station receiver in the given level listening on {@code channel}, or null
     * when none is built on that channel.
     */
    @Nullable
    public static ControllerBlockEntity findStationReceiver(ServerLevel station, int channel) {
        for (ControllerBlockEntity candidate : ControllerIndex.of(station).stationReceivers(station.dimension())) {
            if (candidate != null && !candidate.isRemoved() && candidate.isFormed()
                    && candidate.type().kind == MultiblockType.Kind.STATION_RECEIVER
                    && candidate.getLevel() == station && candidate.channel() == channel) {
                return candidate;
            }
        }
        return null;
    }

    /** True when the given level has at least one formed space station receiver on any channel. */
    public static boolean hasStationReceiver(ServerLevel station) {
        for (ControllerBlockEntity candidate : ControllerIndex.of(station).stationReceivers(station.dimension())) {
            if (candidate != null && !candidate.isRemoved() && candidate.isFormed()
                    && candidate.type().kind == MultiblockType.Kind.STATION_RECEIVER && candidate.getLevel() == station) {
                return true;
            }
        }
        return false;
    }
}
