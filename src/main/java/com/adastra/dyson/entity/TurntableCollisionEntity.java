package com.adastra.dyson.entity;

import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModEntities;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.TurntableRouting;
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
 * Invisible, collision-only slab for the 7x7 maglev turntable disc.
 *
 * <p>The disc is drawn by the controller block entity renderer (a flat 7x7x0.25 slab sitting on
 * top of the 7x7x1 base, flush with the conveyor belt surface one layer above the base), so
 * without a collision box players would walk straight through it with their feet sunk into the
 * disc. This entity carries the 7x7x0.25 box: players step onto the disc from a belt exactly like
 * stepping onto another belt (both tops are at rail level + 0.25). It is spawned/validated by
 * {@code TurntableLogic} and removes itself as soon as the structure breaks or the controller is
 * gone.</p>
 */
public class TurntableCollisionEntity extends Entity {
    /** Half width of the disc (7x7 blocks). */
    public static final double HALF = 3.5;
    /** Thickness of the disc collision slab, matching {@link PayloadRouting#DISC_THICKNESS}. */
    public static final double THICKNESS = TurntableRouting.DISC_THICKNESS;
    /** Ticks the controller block entity may be missing while its chunk loads before self-removal. */
    private static final int MISSING_GRACE_TICKS = 20;

    @Nullable
    private BlockPos controllerPos;
    private int missingTicks;

    public TurntableCollisionEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
    }

    public TurntableCollisionEntity(Level level, BlockPos controllerPos, BlockPos center) {
        this(ModEntities.TURNTABLE_COLLISION.get(), level);
        this.controllerPos = controllerPos.immutable();
        setPos(center.getX() + 0.5, center.getY() + TurntableRouting.DISC_OFFSET_Y, center.getZ() + 0.5);
    }

    /** Turntable controller block position this box belongs to, or null before the first save. */
    @Nullable
    public BlockPos controllerPos() {
        return controllerPos;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected AABB makeBoundingBox() {
        return new AABB(getX() - HALF, getY(), getZ() - HALF,
                getX() + HALF, getY() + THICKNESS, getZ() + HALF);
    }

    /** Solid for players and mobs: they stand on the disc surface (same height as a belt top). */
    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    /** Not a target for attacks / crosshair picking; the disc is part of the controller renderer. */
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
            if (++missingTicks > MISSING_GRACE_TICKS) {
                discard();
            }
            return;
        }
        missingTicks = 0;
        if (!controller.isFormed() || controller.type().kind != MultiblockType.Kind.TURNTABLE) {
            discard();
            return;
        }
        BlockPos center = controller.turntableCenter();
        double tx = center.getX() + 0.5;
        double ty = center.getY() + TurntableRouting.DISC_OFFSET_Y;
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
