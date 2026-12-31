package com.adastra.dyson.network;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.multiblock.MultiblockBlueprint;
import com.adastra.dyson.multiblock.MultiblockType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/** Server-side handler for the creative structure placer: builds the blueprint at the projected origin. */
public final class StructurePlacer {
    private static final int MAX_CELLS = 20000;

    private StructurePlacer() {
    }

    public static void place(Player player, String structure, BlockPos origin, Direction facing) {
        if (player == null || !player.isCreative()) {
            return;
        }
        Level level = player.level();
        if (level.isClientSide) {
            return;
        }
        MultiblockType type;
        try {
            type = MultiblockType.valueOf(structure);
        } catch (IllegalArgumentException e) {
            return;
        }
        List<MultiblockBlueprint.PlannedBlock> plan = MultiblockBlueprint.plan(type, origin, facing);
        if (plan.isEmpty() || plan.size() > MAX_CELLS) {
            return;
        }
        int placed = 0;
        for (MultiblockBlueprint.PlannedBlock block : plan) {
            level.setBlock(block.pos(), block.state(), 3);
            placed++;
        }
        AdAstraDyson.LOGGER.debug("Placed {} blocks of multiblock {} at {}", placed, type, origin);
    }
}
