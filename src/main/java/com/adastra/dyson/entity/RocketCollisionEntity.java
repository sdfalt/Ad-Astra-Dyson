package com.adastra.dyson.entity;

import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Invisible, collision-only entity standing where a launch vehicle is parked on a launch pad.
 *
 * <p>A block's collision shape is only queried for blocks overlapping the moving entity, so a
 * shape extending two blocks in front of the controller block was never seen by a player walking
 * into the rocket from the pad side. This entity carries the rocket's bounding box instead
 * (2.25 x 2.25 x 10.75 blocks, nozzles on the pad floor, centred on the 5x5 pad two blocks in
 * front of the controller); the rocket itself is still drawn by the controller block entity
 * renderer. It is spawned/validated by {@code LaunchPadLogic} and removes itself as soon as the
 * rocket is no longer parked (lift-off, removal, structure broken) or the controller is gone.</p>
 */
public class RocketCollisionEntity extends Entity {
    /** Half width of the rocket collision box (boosters reach 18 px = 1.125 blocks). */
    public static final double HALF_WIDTH = 1.125;
    /** Height of the launch vehicle model: 172 px = 10.75 blocks. */
    public static final double HEIGHT = 10.75;
    /** Ticks the controller block entity may be missing while its chunk loads before self-removal. */
    private static final int MISSING_GRACE_TICKS = 20;

    @Nullable
    private BlockPos controllerPos;
    private int missingTicks;

    public RocketCollisionEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
    }

    public RocketCollisionEntity(Level level, BlockPos controllerPos, BlockPos center) {
        this(ModEntities.ROCKET_COLLISION.get(), level);
        this.controllerPos = controllerPos.immutable();
        setPos(center.getX() + 0.5, center.getY() + 1.0, center.getZ() + 0.5);
    }

    /** Launch pad controller block position this box belongs to, or null before the first save. */
    @Nullable
    public BlockPos controllerPos() {
        return controllerPos;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected AABB makeBoundingBox() {
        return new AABB(getX() - HALF_WIDTH, getY(), getZ() - HALF_WIDTH,
                getX() + HALF_WIDTH, getY() + HEIGHT, getZ() + HALF_WIDTH);
    }

    /** Solid for players and mobs: they collide with the parked rocket and cannot walk through it. */
    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    /** Not a target for attacks / crosshair picking; the rocket is part of the block entity visually. */
    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean skipAttackInteraction(Entity entity) {
        return true;
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public void push(Entity entity) {
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel)) {
            return;
        }
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        if (controllerPos == null) {
            discard();
            return;
        }
        if (!(level().getBlockEntity(controllerPos) instanceof ControllerBlockEntity controller)) {
            // The block entity may simply not be loaded yet while the chunk loads: keep the box for
            // a short grace period, then remove it if the controller is really gone.
            if (++missingTicks > MISSING_GRACE_TICKS) {
                discard();
            }
            return;
        }
        missingTicks = 0;
        if (!controller.isFormed() || !controller.hasParkedRocket()) {
            // Rocket lifted off, was removed or the structure broke: drop the box right away.
            discard();
            return;
        }
        // Follow the pad centre (keeps the box in place if the controller facing changes).
        BlockPos center = controller.launchPadCenter();
        double tx = center.getX() + 0.5;
        double ty = center.getY() + 1.0;
        double tz = center.getZ() + 0.5;
        if (getX() != tx || getY() != ty || getZ() != tz) {
            setPos(tx, ty, tz);
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (controllerPos != null) {
            tag.putLong("Controller", controllerPos.asLong());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("Controller")) {
            controllerPos = BlockPos.of(tag.getLong("Controller"));
        }
    }
}
