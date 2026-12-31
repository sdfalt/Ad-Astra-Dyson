package com.adastra.dyson.client;

import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.world.PayloadRouting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import java.util.HashMap;
import java.util.Map;

/**
 * Draws the reusable launch vehicle on the launch pad (lift-off, in-flight gap, return landing)
 * and on the space station receiving module (arrival descent, unload dwell, return flight).
 *
 * <p>Motion is interpolated on the client from the client level's game time plus the frame's
 * partial tick: the server only syncs when an animation starts and ends (see
 * {@code ControllerBlockEntity#liftTicks()} / {@code #arrivalTicks()}), so the rocket moves every
 * frame instead of jumping once per synced tick.</p>
 *
 * <p>The model uses entity-model space where +Y points down (nose at negative Y, nozzles at
 * positive Y), exactly like Ad Astra's rocket model; it is rotated 180 degrees around Z (nose up,
 * nozzles down) before the yaw rotation, mirroring the {@code Rz180} step of the item renderer.</p>
 */
final class RocketAnimationRenderer {
    /** Distance from the model origin down to the lowest nozzle pixel: (25 + 27) px / 16. */
    private static final float NOZZLE_BELOW_ORIGIN = 3.25F;
    /** Height of the pad floor blocks above the controller block position. */
    private static final float PAD_FLOOR_Y = 1.0F;
    private final LaunchVehicleModel model;
    /** Client-side animation clock per controller position. */
    private final Map<BlockPos, Anim> liftAnims = new HashMap<>();
    private final Map<BlockPos, Anim> arrivalAnims = new HashMap<>();

    /**
     * Local animation clock: {@code startTick} is the client game time (plus partial tick) when the
     * animation was first observed, {@code remainingAtStart} the server timer value at that moment.
     * A new launch/arrival resets the server timer to its full length, which is larger than the
     * monotonically decreasing value we recorded, so it reliably restarts the local clock.
     */
    private record Anim(double startTick, int remainingAtStart) {
    }

    RocketAnimationRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new LaunchVehicleModel(context.bakeLayer(LaunchVehicleModel.LAYER));
    }

    void renderLaunchPad(ControllerBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                         int packedLight, int packedOverlay) {
        if (be.getLevel() == null || !(be.getBlockState().getBlock() instanceof ControllerBlock)) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        if (!be.isFormed()) {
            liftAnims.remove(pos);
            return;
        }
        double now = be.getLevel().getGameTime() + partialTick;
        Anim anim = liftAnims.get(pos);
        if (be.liftTicks() > 0) {
            if (anim == null || be.liftTicks() > anim.remainingAtStart()) {
                anim = new Anim(now, be.liftTicks());
                liftAnims.put(pos, anim);
            }
        } else if (anim != null && now - anim.startTick() >= ControllerBlockEntity.LIFT_ANIMATION_TICKS) {
            liftAnims.remove(pos);
            anim = null;
        }
        if (anim == null) {
            // Parked rocket: drawn from the synced flag, because the vehicle item itself only lives
            // in the server-side slot of the block entity.
            if (be.hasDockedRocket()) {
                draw(be, poseStack, buffer, be.launchPadCenter(), 0.0);
            }
            return;
        }
        double elapsed = Math.max(0.0, now - anim.startTick());
        if (elapsed >= ControllerBlockEntity.LIFT_ANIMATION_TICKS) {
            liftAnims.remove(pos);
            // Parked rocket: drawn from the synced flag, because the vehicle item itself only lives
            // in the server-side slot of the block entity.
            if (be.hasDockedRocket()) {
                draw(be, poseStack, buffer, be.launchPadCenter(), 0.0);
            }
            return;
        }
        double rise;
        if (elapsed < ControllerBlockEntity.LIFT_ASCENT_TICKS) {
            rise = ControllerBlockEntity.liftRise(elapsed);
        } else if (elapsed < ControllerBlockEntity.LIFT_ASCENT_TICKS + ControllerBlockEntity.LIFT_AWAY_TICKS) {
            return; // in flight, out of sight
        } else {
            rise = ControllerBlockEntity.liftLandingRise(
                    elapsed - ControllerBlockEntity.LIFT_ASCENT_TICKS - ControllerBlockEntity.LIFT_AWAY_TICKS);
        }
        draw(be, poseStack, buffer, be.launchPadCenter(), rise);
    }

    void renderStationReceiver(ControllerBlockEntity be, float partialTick, PoseStack poseStack,
                               MultiBufferSource buffer, int packedLight, int packedOverlay) {
        if (be.getLevel() == null || !(be.getBlockState().getBlock() instanceof ControllerBlock)) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        if (!be.isFormed()) {
            arrivalAnims.remove(pos);
            return;
        }
        double now = be.getLevel().getGameTime() + partialTick;
        Anim anim = arrivalAnims.get(pos);
        if (be.arrivalTicks() > 0) {
            if (anim == null || be.arrivalTicks() > anim.remainingAtStart()) {
                anim = new Anim(now, be.arrivalTicks());
                arrivalAnims.put(pos, anim);
            }
        } else if (anim != null && now - anim.startTick() >= ControllerBlockEntity.ARRIVAL_ANIMATION_TICKS) {
            arrivalAnims.remove(pos);
            anim = null;
        }
        if (anim == null) {
            return;
        }
        double elapsed = Math.max(0.0, now - anim.startTick());
        if (elapsed >= ControllerBlockEntity.ARRIVAL_ANIMATION_TICKS) {
            arrivalAnims.remove(pos);
            return;
        }
        draw(be, poseStack, buffer, be.stationCenter(), ControllerBlockEntity.arrivalRise(elapsed));
    }

    /** Draws the upright rocket with its nozzles {@code rise} blocks above the floor of the footprint centre. */
    private void draw(ControllerBlockEntity be, PoseStack poseStack, MultiBufferSource buffer,
                      BlockPos center, double rise) {
        BlockPos pos = be.getBlockPos();
        Direction facing = be.getBlockState().getValue(ControllerBlock.FACING);
        float yaw = PayloadRouting.yawOfFacing(facing);
        // Sample light at the rocket's current height so a high-flying rocket stays sky-lit at night.
        int light = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(
                center.getX() + 0.5, center.getY() + 1.0 + rise + 2.0, center.getZ() + 0.5));
        poseStack.pushPose();
        // After the Z flip below the nozzles sit NOZZLE_BELOW_ORIGIN blocks below the model origin,
        // so the origin is placed that far above the floor to rest the nozzles on it.
        poseStack.translate(center.getX() - pos.getX() + 0.5,
                PAD_FLOOR_Y + NOZZLE_BELOW_ORIGIN + rise,
                center.getZ() - pos.getZ() + 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        // Model space has +Y pointing down: rotate 180 degrees around Z to stand the rocket upright.
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(LaunchVehicleItemRenderer.TEXTURE));
        model.renderToBuffer(poseStack, consumer, light, OverlayTexture.NO_OVERLAY, -1);
        poseStack.popPose();
    }
}
