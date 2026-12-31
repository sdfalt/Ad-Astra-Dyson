package com.adastra.dyson.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.fml.ModList;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Optional integration with Mekanism: Sun (mod id {@code mekanismsun}).
 *
 * <p>When a formed Mekanism artificial sun multiblock is actively burning hydrogen (positive burn
 * rate, hydrogen left in its fuel tank and room in its energy container), our laser receivers work
 * at 100% efficiency regardless of time, weather or sky obstruction. The other mod is not a build
 * dependency, so everything goes through reflection and degrades to "no artificial sun" when it is
 * missing or its internals change.</p>
 */
public final class MekanismSunCompat {
    public static final String MOD_ID = "mekanismsun";
    /** Chunk radius around each player scanned for artificial sun casings. */
    private static final int SCAN_RADIUS_CHUNKS = 16;
    /** The scan result is cached for this many game ticks. */
    private static final int SCAN_INTERVAL_TICKS = 40;

    private static final class ScanCache {
        long gameTime = Long.MIN_VALUE;
        boolean active;
    }

    private static final Map<ServerLevel, ScanCache> CACHE = new WeakHashMap<>();

    private MekanismSunCompat() {
    }

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MOD_ID);
    }

    /** Cached check: true when any formed, actively burning Mekanism artificial sun is loaded. */
    public static boolean hasActiveArtificialSun(ServerLevel level) {
        if (!isLoaded()) {
            return false;
        }
        ScanCache cache = CACHE.computeIfAbsent(level, k -> new ScanCache());
        long now = level.getGameTime();
        if (cache.gameTime != Long.MIN_VALUE && now >= cache.gameTime
                && now - cache.gameTime < SCAN_INTERVAL_TICKS) {
            return cache.active;
        }
        cache.gameTime = now;
        cache.active = scanLoadedArea(level);
        return cache.active;
    }

    /** Drops the cached scan results (server stopping / world switch). */
    public static void clearCache() {
        CACHE.clear();
    }

    private static boolean scanLoadedArea(ServerLevel level) {
        Set<Long> chunks = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            int centerX = player.chunkPosition().x;
            int centerZ = player.chunkPosition().z;
            for (int dx = -SCAN_RADIUS_CHUNKS; dx <= SCAN_RADIUS_CHUNKS; dx++) {
                for (int dz = -SCAN_RADIUS_CHUNKS; dz <= SCAN_RADIUS_CHUNKS; dz++) {
                    chunks.add(net.minecraft.world.level.ChunkPos.asLong(centerX + dx, centerZ + dz));
                }
            }
        }
        for (long packed : chunks) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(
                    net.minecraft.world.level.ChunkPos.getX(packed),
                    net.minecraft.world.level.ChunkPos.getZ(packed));
            if (chunk == null) {
                continue;
            }
            for (BlockEntity be : chunk.getBlockEntities().values()) {
                if (isActiveArtificialSun(be)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Reflective check of one block entity: must be a Mekanism: Sun artificial sun casing/port,
     * its multiblock must be formed AND actually burning right now.
     *
     * <p>"Burning" is taken from the same conditions the mod's own {@code ArtificialSunMultiblockData.tick}
     * uses to consume hydrogen and emit energy: a positive burn rate, hydrogen still left in the fuel
     * tank and room left in the energy container. The burn rate alone is not enough: the mod keeps
     * {@code lastBurnRate} at its last value once the fuel is gone (it only ever shrinks it when the
     * rate limit is lowered), so a formed sun that ran out of hydrogen still reports a positive
     * {@code lastBurnRate} and would otherwise be treated as active forever.</p>
     */
    public static boolean isActiveArtificialSun(BlockEntity be) {
        if (!isMekanismSunBlock(be)) {
            return false;
        }
        try {
            Method getMultiblock = be.getClass().getMethod("getMultiblock");
            Object multiblock = getMultiblock.invoke(be);
            if (multiblock == null) {
                return false;
            }
            Class<?> dataClass = multiblock.getClass();
            Method isFormed = dataClass.getMethod("isFormed");
            if (!Boolean.TRUE.equals(isFormed.invoke(multiblock))) {
                return false;
            }
            Field burnRateField = dataClass.getField("lastBurnRate");
            if (burnRateField.getLong(multiblock) <= 0L) {
                return false;
            }
            // Hydrogen actually present in the fuel tank.
            Object fuelTank = dataClass.getField("fuelTank").get(multiblock);
            if (fuelTank == null) {
                return false;
            }
            Method getStored = Class.forName("mekanism.api.chemical.IChemicalTank").getMethod("getStored");
            if (((Long) getStored.invoke(fuelTank)) <= 0L) {
                return false;
            }
            // Energy container still accepting power (the mod only burns hydrogen while it can emit).
            Object energy = dataClass.getField("energyContainer").get(multiblock);
            if (energy == null) {
                return false;
            }
            Method getNeeded = Class.forName("mekanism.api.energy.IEnergyContainer").getMethod("getNeeded");
            return ((Long) getNeeded.invoke(energy)) > 0L;
        } catch (ReflectiveOperationException | RuntimeException e) {
            return false;
        }
    }

    private static boolean isMekanismSunBlock(BlockEntity be) {
        if (be == null) {
            return false;
        }
        if (be.getClass().getName().startsWith("com.hamburger0abcde.mekanismsun.")) {
            return true;
        }
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(be.getBlockState().getBlock());
        return key != null && MOD_ID.equals(key.getNamespace()) && key.getPath().startsWith("artificial_sun");
    }
}
