package com.adastra.dyson.world;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The solar station dimension above the sun.
 *
 * <p>The dimension itself is an empty void (like Ad Astra's orbit space); a single small station
 * platform made of coronal alloy floats at the origin and is generated on demand. The station is
 * an Ad Astra planet (tier 4, no oxygen, 1000 degrees) so only a tier 4 rocket can reach it and
 * the native Ad Astra heat system burns anyone who is not wearing a full advanced space suit
 * (netherite or jet suit). The coronal alloy block itself never melts; any other block survives
 * only when it sits on top of a vertical column of blocks that reaches a coronal alloy block
 * (i.e. the building rests on the alloy deck). Anything floating or standing on other blocks
 * melts away.</p>
 */
public final class SolarStation {
    public static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
            AdAstraDyson.id("solar_station"));
    public static final ResourceKey<Level> ORBIT = ResourceKey.create(Registries.DIMENSION,
            AdAstraDyson.id("solar_orbit"));
    /** Ad Astra's advanced space suit tag (netherite suit and jet suit): protects from extreme heat. */
    public static final TagKey<Item> ADVANCED_SUIT = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("ad_astra", "netherite_space_suit_items"));

    /** Y of the station deck (top surface is DECK_Y + 1). */
    public static final int DECK_Y = 64;
    /** Half size of the 15x15 deck; the whole station fits inside four chunks around the origin. */
    public static final int HALF = 7;
    public static final double STATION_X = 0.5D;
    public static final double STATION_Z = 0.5D;

    private static final int SCAN_RADIUS = 16;
    private static final int SCAN_UP = 16;
    private static final int SCAN_DOWN = 10;
    private static final int MAX_MELTS_PER_SCAN = 48;
    private static final int MELT_HINT_COOLDOWN = 40;
    private static final Map<UUID, Long> LAST_MELT_HINT = new HashMap<>();
    private static boolean stationBuilt = false;

    private SolarStation() {
    }

    public static boolean isSolarStation(Level level) {
        return isSolarStation(level.dimension());
    }

    /** Pure dimension-key check (self-testable without a level). */
    public static boolean isSolarStation(ResourceKey<Level> dimension) {
        return dimension.equals(DIMENSION);
    }

    /** True when every armour slot holds an advanced space suit piece (netherite suit or jet suit). */
    public static boolean isHeatProtected(LivingEntity entity) {
        for (ItemStack stack : entity.getArmorSlots()) {
            if (!stack.is(ADVANCED_SUIT)) {
                return false;
            }
        }
        return true;
    }

    /** True when the block itself is a coronal alloy block. */
    public static boolean isSolarAlloy(BlockState state) {
        return state.is(ModRegistry.SOLAR_ALLOY_BLOCK.get());
    }

    /**
     * True when the block at {@code pos} is protected by the coronal alloy: either it is a coronal
     * alloy block itself, or there is a coronal alloy block anywhere below it in the same vertical
     * column. Distance and air gaps do not matter: anything placed above an alloy block is safe,
     * while blocks with no alloy below them in their column melt.
     */
    public static boolean isOnSolarAlloy(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return true;
        }
        if (isSolarAlloy(state)) {
            return true;
        }
        return hasSolarAlloyBelow(level, pos.getX(), pos.getY() - 1, pos.getZ());
    }

    /**
     * Walks down from {@code y} to the bottom of the world and returns true as soon as a coronal
     * alloy block is found. Air and any other blocks in between are ignored: only the presence of
     * an alloy block somewhere below matters.
     */
    private static boolean hasSolarAlloyBelow(Level level, int x, int y, int z) {
        int minY = level.getMinBuildHeight();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(x, y, z);
        while (y >= minY) {
            pos.setY(y);
            if (isSolarAlloy(level.getBlockState(pos))) {
                return true;
            }
            y--;
        }
        return false;
    }

    public static void clear() {
        LAST_MELT_HINT.clear();
        stationBuilt = false;
    }

    /**
     * Builds the small coronal-alloy station platform at the origin once (15x15 coronal alloy
     * deck at {@link #DECK_Y}, a one-block rim with 3-wide openings and four corner pillars).
     * The rest of the dimension stays empty void.
     */
    public static void ensureStation(ServerLevel level) {
        if (stationBuilt) {
            return;
        }
        BlockState alloy = ModRegistry.SOLAR_ALLOY_BLOCK.get().defaultBlockState();
        BlockPos center = new BlockPos(0, DECK_Y, 0);
        BlockState atCenter = level.getBlockState(center);
        BlockState atPillar = level.getBlockState(new BlockPos(HALF, DECK_Y + 2, HALF));
        if (isSolarAlloy(atCenter) || isSolarAlloy(atPillar)) {
            stationBuilt = true;
            return;
        }
        // Solid coronal alloy deck (the only heat-resistant base of the station).
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                level.setBlock(center.offset(dx, 0, dz), alloy, Block.UPDATE_ALL);
            }
        }
        // Rim at deck level + 1, with a 3-wide opening in the middle of each side.
        for (int i = -HALF; i <= HALF; i++) {
            boolean opening = Math.abs(i) <= 1;
            if (!opening) {
                level.setBlock(center.offset(i, 1, -HALF), alloy, Block.UPDATE_ALL);
                level.setBlock(center.offset(i, 1, HALF), alloy, Block.UPDATE_ALL);
                level.setBlock(center.offset(-HALF, 1, i), alloy, Block.UPDATE_ALL);
                level.setBlock(center.offset(HALF, 1, i), alloy, Block.UPDATE_ALL);
            }
        }
        // Corner pillars (3 blocks above the deck).
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                for (int y = 1; y <= 3; y++) {
                    level.setBlock(center.offset(sx * HALF, y, sz * HALF), alloy, Block.UPDATE_ALL);
                }
            }
        }
        stationBuilt = true;
    }

    /** Moves an Ad Astra lander arriving in the solar station above the station deck. */
    public static void onEntityJoin(ServerLevel level, Entity entity) {
        if (!isSolarStation(level)) {
            return;
        }
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (id != null && "ad_astra".equals(id.getNamespace()) && "lander".equals(id.getPath())) {
            ensureStation(level);
            entity.setPos(STATION_X, entity.getY(), STATION_Z);
            entity.setDeltaMovement(Vec3.ZERO);
        }
    }

    public static void serverTick(MinecraftServer server) {
        ServerLevel level = server.getLevel(DIMENSION);
        if (level == null) {
            return;
        }
        ensureStation(level);
        long time = level.getGameTime();
        if (time % 20L == 0L) {
            for (ServerPlayer player : level.players()) {
                tickHeatHint(player);
            }
        }
        if (time % 10L == 0L) {
            for (ServerPlayer player : level.players()) {
                meltForeignBlocks(level, player.blockPosition(), player);
            }
        }
    }

    public static void tickHeatHint(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        if (isHeatProtected(player)) {
            return;
        }
        if (player.hasEffect(MobEffects.FIRE_RESISTANCE)) {
            return;
        }
        player.displayClientMessage(Component.translatable("message.ad_astra_dyson.solar_station.burn"), true);
    }

    /**
     * Melts every block around {@code origin} that is not protected by the coronal alloy (see
     * {@link #isOnSolarAlloy}). The scan is column based: once a coronal alloy block is seen in a
     * column, every block above it in that column is safe no matter how far above or how much air
     * is in between. Returns the number of melted blocks.
     * {@code feedback} (may be null) receives the action-bar warning, throttled per player.
     *
     * <p>Performance: the scan runs for every player in the station dimension every 10 ticks, so
     * the downward "is there alloy below the window" probe is resolved lazily per column — only
     * when a non-air, non-alloy block is actually found. Columns that are pure air (most of the
     * 33x33 area around the small station platform) and columns whose lowest block in the window
     * is already alloy never walk down to the bottom of the world.</p>
     */
    public static int meltForeignBlocks(ServerLevel level, BlockPos origin, ServerPlayer feedback) {
        int minY = Math.max(level.getMinBuildHeight(), origin.getY() - SCAN_DOWN);
        int maxY = Math.min(level.getMaxBuildHeight() - 1, origin.getY() + SCAN_UP);
        int melted = 0;
        String sample = null;
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        outer:
        for (int dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
            for (int dz = -SCAN_RADIUS; dz <= SCAN_RADIUS; dz++) {
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                // null = not resolved yet; TRUE/FALSE = alloy-below answer for this column.
                Boolean anchoredBelow = null;
                for (int y = minY; y <= maxY; y++) {
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir()) {
                        continue;
                    }
                    if (isSolarAlloy(state)) {
                        anchoredBelow = Boolean.TRUE;
                        continue;
                    }
                    if (anchoredBelow == null) {
                        anchoredBelow = hasSolarAlloyBelow(level, x, minY - 1, z);
                    }
                    if (anchoredBelow) {
                        continue;
                    }
                    BlockPos pos = cursor.immutable();
                    if (sample == null) {
                        sample = state.getBlock().getName().getString();
                    }
                    if (level.getBlockEntity(pos) instanceof Container container) {
                        Containers.dropContents(level, pos, container);
                    }
                    level.removeBlock(pos, false);
                    level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                            4, 0.3, 0.3, 0.3, 0.01);
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                            2, 0.25, 0.25, 0.25, 0.01);
                    level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F,
                            0.8F + level.random.nextFloat() * 0.4F);
                    melted++;
                    if (melted >= MAX_MELTS_PER_SCAN) {
                        break outer;
                    }
                }
            }
        }
        if (melted > 0 && feedback != null) {
            long now = level.getGameTime();
            Long last = LAST_MELT_HINT.get(feedback.getUUID());
            if (last == null || now - last >= MELT_HINT_COOLDOWN) {
                LAST_MELT_HINT.put(feedback.getUUID(), now);
                feedback.displayClientMessage(Component.translatable("message.ad_astra_dyson.solar_station.melt",
                        melted, sample == null ? "" : sample), true);
            }
        }
        return melted;
    }
}
