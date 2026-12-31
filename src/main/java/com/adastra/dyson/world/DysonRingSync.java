package com.adastra.dyson.world;

import com.adastra.dyson.network.SyncDysonRingPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Pushes Dyson ring progress to every client whenever it changes, and to players on join. */
public final class DysonRingSync {
    private static int lastRevision = -1;

    private DysonRingSync() {
    }

    /** Called every server tick; broadcasts only when a frame or sail was deployed since the last tick. */
    public static void tick(MinecraftServer server) {
        DysonRingData data = DysonRingData.get(server.overworld());
        if (data.revision() != lastRevision) {
            lastRevision = data.revision();
            PacketDistributor.sendToAllPlayers(SyncDysonRingPayload.of(data));
        }
    }

    public static void sendTo(ServerPlayer player) {
        DysonRingData data = DysonRingData.get(player.serverLevel());
        PacketDistributor.sendToPlayer(player, SyncDysonRingPayload.of(data));
    }

    public static void reset() {
        lastRevision = -1;
    }
}
