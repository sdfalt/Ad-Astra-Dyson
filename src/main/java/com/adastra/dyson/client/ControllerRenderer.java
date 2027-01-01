package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.TurntableRouting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.Map;

/**
 * Client renderer for every controller block entity: dispatches to the rotating 7x7 turntable disc
 * or to the launch pad's docked rocket.
 *
 * <p>Also draws the launch pad and space station receiver rocket animations
 * ({@link RocketAnimationRenderer}).</p>
 *
 * <p>The turntable disc is a single textured thin slab (one 112x112 texture holding the 7x7 tile
 * pattern) drawn as an axis-aligned box, so the top face is flat and free of per-block seams or
 * z-fighting with the casing below. It turns smoothly toward the configured output side with a
 * kinematic profile: it accelerates up to {@link #MAX_TURN_SPEED}, brakes within the remaining
 * distance and comes to rest exactly on the target side.</p>
 */
public class ControllerRenderer implements BlockEntityRenderer<ControllerBlockEntity> {
    private static final ResourceLocation DISC_TEXTURE = AdAstraDyson.id("textures/block/turntable_disc.png");
    /**
     * Bottom of the rotating disc relative to the controller/base layer: the 7x7x1 base sits one
     * block below the belts, so the disc top ({@code DISC_Y + DISC_THICKNESS} = 1.25) is flush with
     * the belt surface on the layer above.
     */
    private static final float DISC_Y = (float) TurntableRouting.DISC_OFFSET_Y;
    private static final float DISC_THICKNESS = 0.15F;
    private static final float HALF = 3.5F;
    /** Peak angular speed of the turntable disc in degrees per second. */
    private static final float MAX_TURN_SPEED = 720.0F;
    /** Angular acceleration / braking rate of the turntable disc in degrees per second squared. */
    private static final float TURN_ACCELERATION = 1440.0F;
    /** Below this remaining angle the disc snaps onto the target side. */
    private static final float SNAP_DEGREES = 0.5F;

    private static final class Spin {
        float angle;
        float velocity;
    }

    private static final Map<BlockPos, Spin> SPINS = new HashMap<>();
    private static final Map<BlockPos, Long> LAST_FRAME_NANOS = new HashMap<>();

    private final RocketAnimationRenderer rocketRenderer;

    public ControllerRenderer(BlockEntityRendererProvider.Context context) {
        this.rocketRenderer = new RocketAnimationRenderer(context);
    }

    /**
     * The turntable disc is centred three blocks in front of the controller and spans 7x7 blocks,
     * and the launch pad rocket climbs ~98 blocks during lift-off, so the default 1x1x1
     * controller bounding box would cull them whenever the controller block itself is outside the
     * camera frustum. Expand the render bounding box accordingly.
     */
    @Override
    public AABB getRenderBoundingBox(ControllerBlockEntity be) {
        if (!(be.getBlockState().getBlock() instanceof ControllerBlock)) {
            return new AABB(be.getBlockPos());
        }
        if (be.type().kind == MultiblockType.Kind.TURNTABLE) {
            BlockPos center = be.turntableCenter();
            return new AABB(center.getX() - HALF, be.getBlockPos().getY(), center.getZ() - HALF,
                    center.getX() + 1.0 + HALF, be.getBlockPos().getY() + 2.0,
                    center.getZ() + 1.0 + HALF);
        }
        if (be.type().kind == MultiblockType.Kind.LAUNCH_PAD) {
            BlockPos center = be.launchPadCenter();
            // Covers the docked rocket (~12 blocks) and the whole lift-off ascent (~98 blocks).
            return new AABB(center.getX() - 2.0, be.getBlockPos().getY(), center.getZ() - 2.0,
                    center.getX() + 3.0, be.getBlockPos().getY() + 122.0,
                    center.getZ() + 3.0);
        }
        if (be.type().kind == MultiblockType.Kind.STATION_RECEIVER) {
            BlockPos center = be.stationCenter();
            // Covers the arrival descent (starts 60 blocks up) and the return flight (~72 blocks up).
            return new AABB(center.getX() - 3.0, be.getBlockPos().getY(), center.getZ() - 3.0,
                    center.getX() + 4.0, be.getBlockPos().getY() + 90.0,
                    center.getZ() + 4.0);
        }
        return new AABB(be.getBlockPos());
    }

    @Override
    public void render(ControllerBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int packedLight, int packedOverlay) {
        if (be.type().kind == MultiblockType.Kind.LAUNCH_PAD) {
            rocketRenderer.renderLaunchPad(be, partialTick, poseStack, buffer, packedLight, packedOverlay);
            return;
        }
        if (be.type().kind == MultiblockType.Kind.STATION_RECEIVER) {
            rocketRenderer.renderStationReceiver(be, partialTick, poseStack, buffer, packedLight, packedOverlay);
            return;
        }
        if (be.type().kind != MultiblockType.Kind.TURNTABLE || !be.isFormed() || be.getLevel() == null) {
            return;
        }
        if (!(be.getBlockState().getBlock() instanceof ControllerBlock)) {
            return;
        }
        Direction facing = be.getBlockState().getValue(ControllerBlock.FACING);
        BlockPos center = be.turntableCenter();
        float displayAngle = smoothAngle(be.getBlockPos(), be.turntableAngle());
        float yaw = PayloadRouting.yawOfFacing(facing) + displayAngle;
        int light = LevelRenderer.getLightColor(be.getLevel(), center.above());
        poseStack.pushPose();
        poseStack.translate(center.getX() - be.getBlockPos().getX() + 0.5,
                DISC_Y,
                center.getZ() - be.getBlockPos().getZ() + 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(DISC_TEXTURE));
        renderDisc(consumer, poseStack, light);
        poseStack.popPose();
    }

    private static void renderDisc(VertexConsumer consumer, PoseStack poseStack, int light) {
        float h = DISC_THICKNESS;
        float x = HALF;
        float z = HALF;
        // top (+Y)
        vertex(consumer, poseStack, -x, h, -z, 0.0F, 0.0F, 0, 1, 0, light);
        vertex(consumer, poseStack, -x, h, z, 0.0F, 1.0F, 0, 1, 0, light);
        vertex(consumer, poseStack, x, h, z, 1.0F, 1.0F, 0, 1, 0, light);
        vertex(consumer, poseStack, x, h, -z, 1.0F, 0.0F, 0, 1, 0, light);
        // bottom (-Y), rarely visible
        vertex(consumer, poseStack, -x, 0.0F, z, 0.0F, 1.0F, 0, -1, 0, light);
        vertex(consumer, poseStack, -x, 0.0F, -z, 0.0F, 0.0F, 0, -1, 0, light);
        vertex(consumer, poseStack, x, 0.0F, -z, 1.0F, 0.0F, 0, -1, 0, light);
        vertex(consumer, poseStack, x, 0.0F, z, 1.0F, 1.0F, 0, -1, 0, light);
        // sides: sample the dark rim strip at the top edge of the texture (v 0..0.12)
        float v0 = 0.0F;
        float v1 = 0.12F;
        vertex(consumer, poseStack, x, 0.0F, -z, 0.0F, v1, 1, 0, 0, light);
        vertex(consumer, poseStack, x, h, -z, 0.0F, v0, 1, 0, 0, light);
        vertex(consumer, poseStack, x, h, z, 1.0F, v0, 1, 0, 0, light);
        vertex(consumer, poseStack, x, 0.0F, z, 1.0F, v1, 1, 0, 0, light);

        vertex(consumer, poseStack, -x, 0.0F, z, 0.0F, v1, -1, 0, 0, light);
        vertex(consumer, poseStack, -x, h, z, 0.0F, v0, -1, 0, 0, light);
        vertex(consumer, poseStack, -x, h, -z, 1.0F, v0, -1, 0, 0, light);
        vertex(consumer, poseStack, -x, 0.0F, -z, 1.0F, v1, -1, 0, 0, light);

        vertex(consumer, poseStack, x, 0.0F, z, 0.0F, v1, 0, 0, 1, light);
        vertex(consumer, poseStack, x, h, z, 0.0F, v0, 0, 0, 1, light);
        vertex(consumer, poseStack, -x, h, z, 1.0F, v0, 0, 0, 1, light);
        vertex(consumer, poseStack, -x, 0.0F, z, 1.0F, v1, 0, 0, 1, light);

        vertex(consumer, poseStack, -x, 0.0F, -z, 0.0F, v1, 0, 0, -1, light);
        vertex(consumer, poseStack, -x, h, -z, 0.0F, v0, 0, 0, -1, light);
        vertex(consumer, poseStack, x, h, -z, 1.0F, v0, 0, 0, -1, light);
        vertex(consumer, poseStack, x, 0.0F, -z, 1.0F, v1, 0, 0, -1, light);
    }

    private static void vertex(VertexConsumer consumer, PoseStack poseStack, float x, float y, float z,
                               float u, float v, float nx, float ny, float nz, int light) {
        consumer.addVertex(poseStack.last().pose(), x, y, z)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(poseStack.last(), nx, ny, nz);
    }

    /**
     * Advances the displayed disc angle toward {@code target} with a kinematic profile: accelerate
     * at {@link #TURN_ACCELERATION} up to {@link #MAX_TURN_SPEED}, brake once the remaining angle
     * is within the stopping distance, and snap onto the target when close enough.
     */
    private static float smoothAngle(BlockPos pos, float target) {
        long now = System.nanoTime();
        Spin spin = SPINS.get(pos);
        if (spin == null) {
            spin = new Spin();
            spin.angle = target;
            SPINS.put(pos, spin);
            LAST_FRAME_NANOS.put(pos, now);
            return target;
        }
        long last = LAST_FRAME_NANOS.getOrDefault(pos, now);
        LAST_FRAME_NANOS.put(pos, now);
        float dt = (float) Math.min(0.25, (now - last) / 1_000_000_000.0);
        if (dt <= 0.0F) {
            return spin.angle;
        }
        float delta = ((target - spin.angle) % 360.0F + 540.0F) % 360.0F - 180.0F;
        float absDelta = Math.abs(delta);
        if (absDelta < SNAP_DEGREES) {
            SPINS.remove(pos);
            LAST_FRAME_NANOS.remove(pos);
            return target;
        }
        float direction = delta > 0.0F ? 1.0F : -1.0F;
        // Highest speed from which the disc can still brake to rest exactly on the target.
        float targetSpeed = (float) Math.min(MAX_TURN_SPEED, Math.sqrt(2.0 * TURN_ACCELERATION * absDelta));
        float along = spin.velocity * direction;
        if (along < 0.0F || along < targetSpeed) {
            // Accelerate (or first brake a wrong-way motion, e.g. after the output side changed).
            along = Math.min(targetSpeed, along + TURN_ACCELERATION * dt);
        } else {
            // Brake at the maximum rate down to the speed that lands on the target.
            along = Math.max(targetSpeed, along - TURN_ACCELERATION * dt);
        }
        float velocity = direction * along;
        float step = velocity * dt;
        if (step >= absDelta) {
            SPINS.remove(pos);
            LAST_FRAME_NANOS.remove(pos);
            return target;
        }
        float next = (spin.angle + step) % 360.0F;
        if (next < 0.0F) {
            next += 360.0F;
        }
        spin.angle = next;
        spin.velocity = velocity;
        return next;
    }
}
