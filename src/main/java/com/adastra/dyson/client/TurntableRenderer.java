package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.world.PayloadRouting;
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
 * Renders the rotating 7x7 turntable disc on top of the flat 7x7x1 maglev turntable.
 *
 * <p>The disc is a single textured thin slab (one 112x112 texture holding the 7x7 tile pattern) drawn
 * as an axis-aligned box, so the top face is flat and free of per-block seams or z-fighting with the
 * casing below. It turns smoothly toward the configured output side.</p>
 */
public class TurntableRenderer implements BlockEntityRenderer<ControllerBlockEntity> {
    private static final ResourceLocation DISC_TEXTURE = AdAstraDyson.id("textures/block/turntable_disc.png");
    /** Top of the 7x7x1 base blocks; the disc sits just above it. */
    private static final float DISC_Y = 1.01F;
    private static final float DISC_THICKNESS = 0.15F;
    private static final float HALF = 3.5F;
    private static final float TURN_SPEED_DEGREES_PER_SECOND = 720.0F;
    private static final Map<BlockPos, Float> DISPLAY_ANGLE = new HashMap<>();
    private static final Map<BlockPos, Long> LAST_FRAME_NANOS = new HashMap<>();

    public TurntableRenderer(BlockEntityRendererProvider.Context context) {
    }

    /**
     * The disc is centred three blocks in front of the controller and spans 7x7 blocks, so the
     * default 1x1x1 controller bounding box would cull the whole disc whenever the controller block
     * itself is just outside the camera frustum. Expand the render bounding box to cover the disc.
     */
    @Override
    public AABB getRenderBoundingBox(ControllerBlockEntity be) {
        if (be.type().kind == MultiblockType.Kind.TURNTABLE
                && be.getBlockState().getBlock() instanceof ControllerBlock) {
            BlockPos center = be.turntableCenter();
            return new AABB(center.getX() - HALF, be.getBlockPos().getY(), center.getZ() - HALF,
                    center.getX() + 1.0 + HALF, be.getBlockPos().getY() + 2.0,
                    center.getZ() + 1.0 + HALF);
        }
        return new AABB(be.getBlockPos());
    }

    @Override
    public void render(ControllerBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                       int packedLight, int packedOverlay) {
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

    private static float smoothAngle(BlockPos pos, float target) {
        long now = System.nanoTime();
        Float current = DISPLAY_ANGLE.get(pos);
        if (current == null) {
            DISPLAY_ANGLE.put(pos, target);
            LAST_FRAME_NANOS.put(pos, now);
            return target;
        }
        long last = LAST_FRAME_NANOS.getOrDefault(pos, now);
        LAST_FRAME_NANOS.put(pos, now);
        double dt = Math.min(0.25, (now - last) / 1_000_000_000.0);
        float delta = ((target - current) % 360.0F + 540.0F) % 360.0F - 180.0F;
        if (Math.abs(delta) < 0.05F) {
            DISPLAY_ANGLE.remove(pos);
            LAST_FRAME_NANOS.remove(pos);
            return target;
        }
        float step = (float) Math.min(Math.abs(delta), dt * TURN_SPEED_DEGREES_PER_SECOND);
        float next = (current + Math.signum(delta) * step) % 360.0F;
        if (next < 0.0F) {
            next += 360.0F;
        }
        DISPLAY_ANGLE.put(pos, next);
        return next;
    }
}
