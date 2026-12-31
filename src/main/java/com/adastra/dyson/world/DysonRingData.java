package com.adastra.dyson.world;

import com.adastra.dyson.compat.MekanismSunCompat;
import com.adastra.dyson.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * World-level state of the four-stage solar ring megastructure (stored on the overworld).
 * Also owns the per-tick power budget shared by laser receivers.
 */
public final class DysonRingData extends SavedData {
    public static final int[] FRAMES = {64, 128, 256, 512};
    public static final int[] SAILS = {128, 256, 512, 1024};
    public static final int[] GENERATION = {4_096, 5_120, 6_144, 7_168};
    /**
     * Total FE/t once all four rings are complete: 2.1 billion, a round number that still fits in a
     * signed 32-bit int (2,147,483,647). While some rings are still missing, the total is the sum of
     * the completed rings' {@link #GENERATION} values as before.
     */
    public static final int ALL_RINGS_GENERATION = 2_100_000_000;
    public static final int STAGES = 4;
    private static final String DATA_NAME = "ad_astra_dyson_rings";

    private final int[] frames = new int[STAGES];
    private final int[] sails = new int[STAGES];
    private final boolean[] complete = new boolean[STAGES];
    private long budgetTick = -1L;
    private int budgetRemaining;
    /** Bumped on every deployed frame/sail so the server can push the new progress to clients. */
    private int revision;

    public DysonRingData() {
    }

    public static DysonRingData get(ServerLevel anyLevel) {
        ServerLevel overworld = anyLevel.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(DysonRingData::new, DysonRingData::load), DATA_NAME);
    }

    public static DysonRingData load(CompoundTag tag, HolderLookup.Provider registries) {
        DysonRingData data = new DysonRingData();
        for (int i = 0; i < STAGES; i++) {
            data.frames[i] = tag.getInt("frames" + i);
            data.sails[i] = tag.getInt("sails" + i);
            data.complete[i] = tag.getBoolean("complete" + i);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < STAGES; i++) {
            tag.putInt("frames" + i, frames[i]);
            tag.putInt("sails" + i, sails[i]);
            tag.putBoolean("complete" + i, complete[i]);
        }
        return tag;
    }

    /** Index of the ring currently under construction, or {@link #STAGES} when all four are complete. */
    public int currentRing() {
        for (int i = 0; i < STAGES; i++) {
            if (!complete[i]) {
                return i;
            }
        }
        return STAGES;
    }

    public int framesPlaced(int ring) {
        return frames[ring];
    }

    public int sailsPlaced(int ring) {
        return sails[ring];
    }

    public boolean isComplete(int ring) {
        return complete[ring];
    }

    public int revision() {
        return revision;
    }

    /** Adds one orbital frame to the ring under construction. */
    public boolean tryDeployFrame() {
        int ring = currentRing();
        if (ring >= STAGES || frames[ring] >= FRAMES[ring]) {
            return false;
        }
        frames[ring]++;
        revision++;
        setDirty();
        return true;
    }

    /** Adds one solar sail; only allowed once the current ring's frame is 100% complete. */
    public boolean tryDeploySail() {
        int ring = currentRing();
        if (ring >= STAGES || frames[ring] < FRAMES[ring] || sails[ring] >= SAILS[ring]) {
            return false;
        }
        sails[ring]++;
        if (sails[ring] >= SAILS[ring]) {
            complete[ring] = true;
        }
        revision++;
        setDirty();
        return true;
    }

    /** Non-mutating check used by rails, the launch matrix and tooltips. */
    public boolean canAcceptPayload(ItemStack stack) {
        int ring = currentRing();
        if (ring >= STAGES) {
            return false;
        }
        if (stack.is(ModRegistry.ORBITAL_FRAME_MODULE.get())) {
            return frames[ring] < FRAMES[ring];
        }
        if (stack.is(ModRegistry.SOLAR_SAIL_MODULE.get())) {
            return frames[ring] >= FRAMES[ring] && sails[ring] < SAILS[ring];
        }
        return false;
    }

    /** Tries to deploy a payload module (frame or sail). Returns true when consumed. */
    public boolean acceptPayload(ItemStack stack) {
        if (stack.is(ModRegistry.ORBITAL_FRAME_MODULE.get())) {
            return tryDeployFrame();
        }
        if (stack.is(ModRegistry.SOLAR_SAIL_MODULE.get())) {
            return tryDeploySail();
        }
        return false;
    }

    /**
     * Total FE/t generated by all completed rings: the sum of the finished rings' individual output
     * while at least one ring is still missing, and {@link #ALL_RINGS_GENERATION} (2.1 billion FE/t)
     * once all four rings are complete.
     */
    public int totalGeneration() {
        int total = 0;
        boolean all = true;
        for (int i = 0; i < STAGES; i++) {
            if (complete[i]) {
                total += GENERATION[i];
            } else {
                all = false;
            }
        }
        return all ? ALL_RINGS_GENERATION : total;
    }

    /** Laser receivers draw from a shared per-tick pool equal to the total ring generation. */
    public int requestPower(ServerLevel level, int max) {
        long now = level.getGameTime();
        if (budgetTick != now) {
            budgetTick = now;
            budgetRemaining = totalGeneration();
        }
        int grant = Math.min(Math.max(max, 0), budgetRemaining);
        budgetRemaining -= grant;
        return grant;
    }

    /**
     * Laser receiver efficiency table (section nine of the design):
     * active Mekanism: Sun artificial sun 100%; clear day 100%; rain/thunder day 10%; night or
     * obstructed 0%. The artificial sun is the multiblock from the optional {@code mekanismsun}
     * mod, not a block of this mod.
     */
    public static float receiverEfficiency(ServerLevel level, BlockPos pos) {
        return receiverEfficiency(level, pos, 3);
    }

    /**
     * @param height height of the receiver structure; the controller sits on its bottom layer, so
     *               the sky probe has to be one block above the roof ({@code pos.above(height)}).
     *               The 3x3x3 laser receiver uses 3, the 5x5x5 advanced receiver uses 5.
     */
    public static float receiverEfficiency(ServerLevel level, BlockPos pos, int height) {
        if (level.dimension() != Level.OVERWORLD) {
            return 1.0F;
        }
        if (MekanismSunCompat.hasActiveArtificialSun(level)) {
            return 1.0F;
        }
        long timeOfDay = level.getDayTime() % 24_000L;
        boolean day = timeOfDay < 12_000L;
        if (!day) {
            return 0.0F;
        }
        // The laser receiver is a closed shell and the controller sits on its bottom layer, so
        // "two blocks up" would be the structure's own roof. Probe the air above the roof instead:
        // anything built over the receiver still counts as obstructed.
        if (!level.canSeeSky(pos.above(height))) {
            return 0.0F;
        }
        boolean storm = level.isRaining() || level.isThundering();
        return storm ? 0.10F : 1.0F;
    }
}
