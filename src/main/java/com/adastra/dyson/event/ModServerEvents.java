package com.adastra.dyson.event;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.compat.MekanismSunCompat;
import com.adastra.dyson.energy.EnergyNetwork;
import com.adastra.dyson.world.ControllerIndex;
import com.adastra.dyson.world.DysonRingSync;
import com.adastra.dyson.world.PayloadOccupancy;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.SolarStation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Per-server tick hooks (solar station heat, melting, Dyson ring sync) and cache cleanup on stop. */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID)
public final class ModServerEvents {
    private ModServerEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        SolarStation.serverTick(event.getServer());
        DysonRingSync.tick(event.getServer());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DysonRingSync.sendTo(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DysonRingSync.sendTo(player);
        }
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            SolarStation.onEntityJoin(level, event.getEntity());
        }
    }

    /** Prunes per-dimension runtime indexes when a level unloads (dimension change / world close). */
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ControllerIndex.of(level).onLevelUnload(level.dimension());
            EnergyNetwork.onLevelUnload(level);
            PayloadOccupancy.onLevelUnload(level);
            PayloadRouting.onLevelUnload(level);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ControllerBlockEntity.clearIndexes(event.getServer());
        EnergyNetwork.discard(event.getServer());
        PayloadOccupancy.discard(event.getServer());
        PayloadRouting.discardCache(event.getServer());
        MekanismSunCompat.clearCache();
        SolarStation.clear();
        DysonRingSync.reset();
    }
}
