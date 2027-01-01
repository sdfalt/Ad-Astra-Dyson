package com.adastra.dyson.blockentity;

import com.adastra.dyson.entity.TurntableCollisionEntity;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.TurntableRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

/**
 * Maglev turntable: keeps its built-in FE port buffer topped up from the energy input hatch and
 * maintains the invisible 7x7x0.25 collision slab of the rotating disc (so players can walk on the
 * disc at belt height instead of clipping through it).
 */
final class TurntableLogic implements ControllerLogic {
    /** Ticks between checks whether the disc collision entity exists. */
    private static final int COLLISION_CHECK_INTERVAL = 5;
    private int collisionCheck;

    @Override
    public void tick(ControllerBlockEntity controller, ServerLevel level) {
        if (!controller.formed) {
            return;
        }
        if (++collisionCheck >= COLLISION_CHECK_INTERVAL) {
            collisionCheck = 0;
            ensureCollisionEntity(controller, level);
        }
        controller.pullEnergy();
    }

    /**
     * Makes sure exactly one disc collision slab stands at the turntable centre (duplicates or
     * stale slabs from an older save are discarded).
     */
    private static void ensureCollisionEntity(ControllerBlockEntity controller, ServerLevel level) {
        BlockPos center = controller.turntableCenter();
        double x = center.getX() + 0.5;
        double y = center.getY() + TurntableRouting.DISC_OFFSET_Y;
        double z = center.getZ() + 0.5;
        double reach = TurntableCollisionEntity.HALF + 0.2;
        AABB area = new AABB(x - reach, y - 0.2, z - reach, x + reach, y + TurntableCollisionEntity.THICKNESS + 0.2,
                z + reach);
        BlockPos controllerPos = controller.getBlockPos();
        boolean found = false;
        for (TurntableCollisionEntity entity : level.getEntitiesOfClass(TurntableCollisionEntity.class, area)) {
            if (!controllerPos.equals(entity.controllerPos())) {
                continue;
            }
            if (found) {
                entity.discard();
            } else {
                found = true;
            }
        }
        if (!found) {
            level.addFreshEntity(new TurntableCollisionEntity(level, controllerPos, center));
        }
    }
}
