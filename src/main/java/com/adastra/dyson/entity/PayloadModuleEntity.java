package com.adastra.dyson.entity;

import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.registry.ModEntities;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.util.PayloadModules;
import com.adastra.dyson.world.DysonRingData;
import com.adastra.dyson.world.PayloadOccupancy;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.SolarStation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Physical payload module (orbital frame 3x3x6 or solar sail 3x1x3) travelling on the heavy-load
 * track. The entity walks node by node (rail segments and the maglev turntable) toward the nearest
 * accepting launch matrix, pauses on the turntable disc and turns with it.
 */
public class PayloadModuleEntity extends Entity {
    private static final EntityDataAccessor<Integer> DATA_MODULE =
            SynchedEntityData.defineId(PayloadModuleEntity.class, EntityDataSerializers.INT);
    /** Blocks per tick while travelling between two nodes. */
    private static final float SPEED = 0.1F;
    private static final int TURNTABLE_DWELL = 10;

    private BlockPos currentNode;
    private BlockPos nextNode;
    private Vec3 fromPos = Vec3.ZERO;
    private Vec3 toPos = Vec3.ZERO;
    private float progress;
    private float stepPerTick;
    private float moveYaw;
    private int dwell;
    private int age;
    /** Smooth turn performed at the turntable centre: yaw goes from turnFromYaw to the exit yaw. */
    private float turnFromYaw;
    private int turnTicks;
    private int turnTotalTicks;

    public PayloadModuleEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_MODULE, PayloadModules.FRAME);
    }

    public int getModuleType() {
        return entityData.get(DATA_MODULE);
    }

    public void setModuleType(int type) {
        entityData.set(DATA_MODULE, type == PayloadModules.SAIL ? PayloadModules.SAIL : PayloadModules.FRAME);
    }

    public ItemStack moduleStack() {
        return PayloadModules.stackFor(getModuleType());
    }

    /**
     * Display name shown by Jade / WTHIT and the pick-name tooltip: the module item's name
     * ("轨道框架模块" / "太阳帆模块") instead of the raw entity type key.
     */
    @Override
    public Component getDisplayName() {
        return moduleStack().getHoverName();
    }

    public BlockPos currentNode() {
        return currentNode;
    }

    public void setCurrentNode(BlockPos pos) {
        this.currentNode = pos;
        this.nextNode = null;
        this.progress = 0.0F;
        syncOccupancy();
    }

    /** Publishes the nodes this payload occupies to the per-level occupancy index. */
    private void syncOccupancy() {
        if (level() instanceof ServerLevel serverLevel) {
            PayloadOccupancy.update(serverLevel, this, currentNode, nextNode);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel serverLevel) {
            PayloadOccupancy.remove(serverLevel, this);
        }
        super.remove(reason);
    }

    /**
     * Bounding box matching the physical module: 3 blocks wide, 6 (frame) or 3 (sail) blocks long
     * along the entity yaw and 3 (frame) or 1 (sail) blocks high. It rotates with the entity, so
     * players collide with the module itself instead of walking through it.
     */
    @Override
    protected AABB makeBoundingBox() {
        int type = getModuleType();
        float halfWidth = 1.5F;
        float halfLength = type == PayloadModules.SAIL ? 1.5F : 3.0F;
        float height = type == PayloadModules.SAIL ? 1.0F : 3.0F;
        float yawRad = getYRot() * (float) (Math.PI / 180.0);
        float cos = Math.abs(Mth.cos(yawRad));
        float sin = Math.abs(Mth.sin(yawRad));
        double halfX = cos * halfWidth + sin * halfLength;
        double halfZ = sin * halfWidth + cos * halfLength;
        return new AABB(getX() - halfX, getY(), getZ() - halfZ,
                getX() + halfX, getY() + height, getZ() + halfZ);
    }

    /** Solid for players: they collide with the placed module and cannot walk through it. */
    @Override
    public boolean canBeCollidedWith() {
        return true;
    }

    /** True when this payload sits on or is moving into the given node (used to keep nodes exclusive). */
    public boolean occupies(BlockPos node) {
        return node.equals(currentNode) || node.equals(nextNode);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) {
            return;
        }
        setNoGravity(true);
        if (currentNode == null) {
            BlockPos near = blockPosition();
            if (PayloadRouting.isRailNode(level, near)) {
                currentNode = near;
                syncOccupancy();
            } else {
                return;
            }
        }
        if (nextNode != null) {
            progress += stepPerTick;
            if (progress >= 1.0F) {
                progress = 1.0F;
                currentNode = nextNode;
                nextNode = null;
                onArrive(level);
                syncOccupancy();
            }
        } else if (dwell > 0) {
            dwell--;
            turnTicks++;
        } else if ((++age + getId()) % 4 == 0) {
            plan(level);
        }
        applyPosition(level);
    }

    private void plan(ServerLevel level) {
        if (!PayloadRouting.isRailNode(level, currentNode)) {
            // The belt/controller under the payload was removed: try to re-seat it on a rail node
            // at or next to its current position so it never stays frozen and blocking forever.
            BlockPos near = blockPosition();
            BlockPos recovered = null;
            if (PayloadRouting.isRailNode(level, near)) {
                recovered = near;
            } else {
                for (Direction dir : Direction.values()) {
                    BlockPos candidate = near.relative(dir);
                    if (PayloadRouting.isRailNode(level, candidate)) {
                        recovered = candidate;
                        break;
                    }
                }
            }
            if (recovered == null) {
                return;
            }
            currentNode = recovered;
            nextNode = null;
            progress = 0.0F;
            syncOccupancy();
        }
        ItemStack payload = moduleStack();
        PayloadRouting.Route route = PayloadRouting.findRoute(level, currentNode, payload);
        if (route.consumer() != null) {
            ItemStack remainder = route.consumer().acceptPayload(payload);
            if (remainder.getCount() < payload.getCount()) {
                discard();
            }
            return;
        }
        if (route.nodes().isEmpty()) {
            // No accepting consumer reachable: keep riding the belt in its facing direction so a
            // loaded module visibly travels along the conveyor instead of standing still.
            BlockPos beltNext = PayloadRouting.nextBeltStep(level, currentNode);
            if (beltNext == null) {
                if ((age + getId()) % 40 == 0) {
                    hintStuck(level);
                }
                return;
            }
            adoptEntrySide(level, beltNext);
            startMove(level, beltNext);
            return;
        }
        BlockPos first = route.nodes().get(0);
        adoptEntrySide(level, first);
        startMove(level, first);
    }

    /** Tells nearby players why this payload cannot advance, naming the exact cause. */
    private void hintStuck(ServerLevel level) {
        if (PayloadRouting.isTurntable(level, currentNode)) {
            if (level.getBlockEntity(currentNode) instanceof ControllerBlockEntity turntable
                    && PayloadRouting.outputSideStatus(level, turntable) == 1) {
                hintNearby(level, "message.ad_astra_dyson.turntable.no_exit_inward");
            } else {
                hintNearby(level, "message.ad_astra_dyson.turntable.no_exit");
            }
            return;
        }
        int gap = PayloadRouting.gapCellsToTurntable(level, currentNode);
        if (gap > 0) {
            hintNearby(level, "message.ad_astra_dyson.turntable.belt_gap", gap);
            return;
        }
        ControllerBlockEntity ahead = PayloadRouting.turntableAhead(level, currentNode);
        if (ahead != null && !PayloadRouting.isEntryRail(ahead, currentNode)) {
            hintNearby(level, "message.ad_astra_dyson.turntable.wrong_side");
            return;
        }
        if (ahead != null && PayloadRouting.isNodeOccupied(level, ahead.getBlockPos())) {
            hintNearby(level, "message.ad_astra_dyson.turntable.occupied");
            return;
        }
        ControllerBlockEntity beside = PayloadRouting.turntableBeside(level, currentNode);
        if (beside != null && !PayloadRouting.railPointsInto(level, currentNode, beside)) {
            hintNearby(level, "message.ad_astra_dyson.turntable.belt_away");
            return;
        }
        ControllerBlockEntity sideAny = PayloadRouting.turntableBesideAny(level, currentNode);
        if (sideAny != null) {
            if (PayloadRouting.railPointsInto(level, currentNode, sideAny)) {
                hintNearby(level, "message.ad_astra_dyson.turntable.wrong_side");
            } else {
                hintNearby(level, "message.ad_astra_dyson.turntable.belt_away");
            }
            return;
        }
        ControllerBlockEntity otherLayer = PayloadRouting.turntableAtDifferentY(level, currentNode);
        if (otherLayer != null) {
            hintNearby(level, "message.ad_astra_dyson.turntable.y_mismatch",
                    PayloadRouting.turntableRailY(otherLayer));
            return;
        }
        ControllerBlockEntity consumer = PayloadRouting.adjacentConsumer(level, currentNode);
        if (consumer != null && consumer.isFormed() && consumer.type().kind == MultiblockType.Kind.LAUNCH_MATRIX) {
            if (!SolarStation.isSolarStation(level)) {
                hintNearby(level, "message.ad_astra_dyson.launch.wrong_dimension");
                return;
            }
            if (!DysonRingData.get(level).canAcceptPayload(moduleStack())) {
                hintNearby(level, "message.ad_astra_dyson.launch.rejected");
                return;
            }
            if (consumer.energy().getEnergyStored() < ControllerBlockEntity.launchEnergyCost()) {
                hintNearby(level, "message.ad_astra_dyson.launch.no_energy", ControllerBlockEntity.launchEnergyCost());
                return;
            }
            if (!consumer.hasLaunchFuel()) {
                int have = consumer.fuelTank() == null ? 0 : consumer.fuelTank().getFluidAmount();
                hintNearby(level, "message.ad_astra_dyson.launch.no_fuel", consumer.launchFuelCost(), have);
                return;
            }
        }
        if (consumer != null && consumer.isFormed() && consumer.type().kind == MultiblockType.Kind.LAUNCH_PAD) {
            if (consumer.launchPadRocket().isEmpty()) {
                hintNearby(level, "message.ad_astra_dyson.launch_pad.no_rocket");
                return;
            }
            hintNearby(level, "message.ad_astra_dyson.rocket.cargo_full");
            return;
        }
        hintNearby(level, "message.ad_astra_dyson.turntable.belt_end",
                currentNode.getX() + ", " + currentNode.getY() + ", " + currentNode.getZ());
    }

    private void hintNearby(ServerLevel level, String key, Object... args) {
        Component hint = Component.translatable(key, args);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(getX(), getY(), getZ()) <= 32.0 * 32.0) {
                player.displayClientMessage(hint, true);
            }
        }
    }

    /** A centred belt entering from any side becomes the turntable's recorded input side. */
    private void adoptEntrySide(ServerLevel level, BlockPos next) {
        if (!PayloadRouting.isTurntable(level, next)) {
            return;
        }
        if (level.getBlockEntity(next) instanceof ControllerBlockEntity turntable) {
            int side = PayloadRouting.entrySide(turntable, currentNode);
            if (side >= 0) {
                turntable.setTurntableInputSide(side);
            }
        }
    }

    private void startMove(ServerLevel level, BlockPos next) {
        fromPos = PayloadRouting.nodeSurface(level, currentNode);
        toPos = PayloadRouting.nodeSurface(level, next);
        double distance = Math.max(0.25, Math.sqrt(fromPos.distanceToSqr(toPos)));
        stepPerTick = (float) (SPEED / distance);
        progress = 0.0F;
        nextNode = next;
        syncOccupancy();
        dwell = 0;
        turnTotalTicks = 0;
        turnTicks = 0;
        moveYaw = PayloadRouting.yawFromDir(toPos.x - fromPos.x, toPos.z - fromPos.z);
        setYRot(moveYaw);
        setBoundingBox(makeBoundingBox());
    }

    private void onArrive(ServerLevel level) {
        if (PayloadRouting.isTurntable(level, currentNode)) {
            // Turn only at the disc centre: ride in straight along the input direction, then rotate
            // smoothly to the exit direction while dwelling on the centre.
            dwell = TURNTABLE_DWELL;
            turnFromYaw = getYRot();
            turnTicks = 0;
            turnTotalTicks = TURNTABLE_DWELL;
        }
    }

    private static float lerpYaw(float from, float to, float t) {
        float delta = Mth.wrapDegrees(to - from);
        return from + delta * t;
    }

    private void applyPosition(ServerLevel level) {
        if (nextNode != null) {
            Vec3 pos = fromPos.lerp(toPos, Math.max(0.0F, Math.min(1.0F, progress)));
            setPos(pos.x, pos.y, pos.z);
            setYRot(moveYaw);
            return;
        }
        if (PayloadRouting.isRailNode(level, currentNode)) {
            Vec3 pos = PayloadRouting.nodeSurface(level, currentNode);
            setPos(pos.x, pos.y, pos.z);
            if (PayloadRouting.isTurntable(level, currentNode)) {
                float targetYaw = PayloadRouting.turntableYaw(level, currentNode);
                if (turnTotalTicks > 0 && turnTicks < turnTotalTicks) {
                    float t = Math.max(0.0F, Math.min(1.0F, turnTicks / (float) turnTotalTicks));
                    setYRot(lerpYaw(turnFromYaw, targetYaw, t));
                } else {
                    setYRot(targetYaw);
                }
            }
        }
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void push(double x, double y, double z) {
    }

    @Override
    public void push(Entity entity) {
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        return false;
    }

    /**
     * Right-click handling: the payload dismantler breaks the module back into all of its raw
     * materials; the launch vehicle loads the module as cargo (1 frame or up to 6 sails per
     * launch). Empty-hand pickup is intentionally not supported.
     */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (held.is(ModRegistry.PAYLOAD_DISMANTLER.get())) {
            return dismantle(player);
        }
        if (held.is(ModRegistry.LAUNCH_VEHICLE.get())) {
            return loadIntoRocket(player, held);
        }
        return InteractionResult.PASS;
    }

    private InteractionResult dismantle(Player player) {
        if (!(level() instanceof ServerLevel) || isRemoved()) {
            return InteractionResult.PASS;
        }
        ItemStack module = moduleStack();
        for (ItemStack material : PayloadModules.materialsFor(getModuleType())) {
            if (player instanceof ServerPlayer serverPlayer) {
                ItemHandlerHelper.giveItemToPlayer(serverPlayer, material.copy());
            } else {
                player.getInventory().add(material.copy());
            }
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(Component.translatable(
                    "message.ad_astra_dyson.payload.dismantled", module.getHoverName()), true);
            serverPlayer.getCooldowns().addCooldown(ModRegistry.PAYLOAD_DISMANTLER.get(), 10);
        }
        discard();
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    private InteractionResult loadIntoRocket(Player player, ItemStack rocket) {
        if (!(level() instanceof ServerLevel) || isRemoved()) {
            return InteractionResult.PASS;
        }
        int code = rocket.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
        int type = getModuleType();
        int next;
        if (type == PayloadModules.FRAME) {
            if (code != 0) {
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.displayClientMessage(Component.translatable(
                            "message.ad_astra_dyson.rocket.cargo_full"), true);
                }
                return InteractionResult.sidedSuccess(true);
            }
            next = 1;
        } else {
            if (code > 0 || -code >= PayloadModules.ROCKET_MAX_SAILS) {
                if (player instanceof ServerPlayer serverPlayer) {
                    serverPlayer.displayClientMessage(Component.translatable(
                            "message.ad_astra_dyson.rocket.cargo_full"), true);
                }
                return InteractionResult.sidedSuccess(true);
            }
            next = code - 1;
        }
        rocket.set(ModComponents.ROCKET_CARGO.get(), next);
        if (player instanceof ServerPlayer serverPlayer) {
            int loaded = type == PayloadModules.FRAME ? 1 : -next;
            int max = type == PayloadModules.FRAME ? PayloadModules.ROCKET_MAX_FRAMES : PayloadModules.ROCKET_MAX_SAILS;
            serverPlayer.displayClientMessage(Component.translatable(
                    "message.ad_astra_dyson.rocket.loaded", moduleStack().getHoverName(), loaded, max), true);
        }
        discard();
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override
    public InteractionResult interactAt(Player player, Vec3 vec, InteractionHand hand) {
        return interact(player, hand);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("ModuleType", getModuleType());
        if (currentNode != null) {
            tag.putLong("CurrentNode", currentNode.asLong());
        }
        if (nextNode != null) {
            tag.putLong("NextNode", nextNode.asLong());
            tag.putFloat("Progress", progress);
        }
        tag.putInt("Dwell", dwell);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setModuleType(tag.getInt("ModuleType"));
        currentNode = tag.contains("CurrentNode") ? BlockPos.of(tag.getLong("CurrentNode")) : null;
        nextNode = tag.contains("NextNode") ? BlockPos.of(tag.getLong("NextNode")) : null;
        progress = tag.getFloat("Progress");
        dwell = tag.getInt("Dwell");
        syncOccupancy();
        if (level() instanceof ServerLevel level && currentNode != null) {
            if (nextNode != null) {
                fromPos = PayloadRouting.nodeSurface(level, currentNode);
                toPos = PayloadRouting.nodeSurface(level, nextNode);
                double distance = Math.max(0.25, Math.sqrt(fromPos.distanceToSqr(toPos)));
                stepPerTick = (float) (SPEED / distance);
                moveYaw = PayloadRouting.yawFromDir(toPos.x - fromPos.x, toPos.z - fromPos.z);
                Vec3 pos = fromPos.lerp(toPos, Math.max(0.0F, Math.min(1.0F, progress)));
                setPos(pos.x, pos.y, pos.z);
                setYRot(moveYaw);
            } else {
                Vec3 pos = PayloadRouting.nodeSurface(level, currentNode);
                setPos(pos.x, pos.y, pos.z);
                setYRot(PayloadRouting.isTurntable(level, currentNode)
                        ? PayloadRouting.turntableYaw(level, currentNode) : 0.0F);
            }
        }
    }
}
