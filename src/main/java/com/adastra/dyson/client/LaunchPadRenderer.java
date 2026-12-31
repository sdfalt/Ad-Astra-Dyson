package com.adastra.dyson.client;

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
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the docked launch vehicle standing on the 5x5 launch pad and plays its lift-off ascent
 * after a launch. It uses the same 1:1 3D model as the launch vehicle item (172 px = 10.75 blocks
 * tall): the nozzles rest on the pad floor and the nose reaches ~11.75 blocks above the controller.
 */
final class LaunchPadRenderer {
    /** Distance from the model origin down to the lowest nozzle pixel: (25 + 27) px / 16. */
    private static final float NOZZLE_BELOW_ORIGIN = 3.25F;
    /** Height of the pad floor blocks above the controller block position. */
    private static final float PAD_FLOOR_Y = 1.0F;
    /** Upward acceleration (blocks / s^2) of the lift-off animation. */
    private static final double LIFT_ACCELERATION = 18.0;
    private final LaunchVehicleModel model;

    LaunchPadRenderer(BlockEntityRendererProvider.Context context) {
        this.model = new LaunchVehicleModel(context.bakeLayer(LaunchVehicleModel.LAYER));
    }

    void render(ControllerBlockEntity be, float partialTick, PoseStack poseStack, MultiBufferSource buffer,
                int packedLight, int packedOverlay) {
        if (be.type().kind != MultiblockType.Kind.LAUNCH_PAD || !be.isFormed() || be.getLevel() == null) {
            return;
        }
        if (!(be.getBlockState().getBlock() instanceof ControllerBlock)) {
            return;
        }
        ItemStack rocket = be.launchPadRocket();
        boolean lifting = be.liftTicks() > 0;
        if (rocket.isEmpty() && !lifting) {
            return;
        }
        BlockPos pos = be.getBlockPos();
        BlockPos center = be.launchPadCenter();
        Direction facing = be.getBlockState().getValue(ControllerBlock.FACING);
        float yaw = PayloadRouting.yawOfFacing(facing);
        double rise = 0.0;
        if (lifting) {
            double age = (ControllerBlockEntity.LIFT_ANIMATION_TICKS - be.liftTicks()) + partialTick;
            double t = age / 20.0;
            rise = 0.5 * LIFT_ACCELERATION * t * t;
        }
        int light = LevelRenderer.getLightColor(be.getLevel(), center.above(2));
        poseStack.pushPose();
        poseStack.translate(center.getX() - pos.getX() + 0.5,
                PAD_FLOOR_Y - NOZZLE_BELOW_ORIGIN + rise,
                center.getZ() - pos.getZ() + 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(LaunchVehicleItemRenderer.TEXTURE));
        model.renderToBuffer(poseStack, consumer, light, OverlayTexture.NO_OVERLAY, -1);
        poseStack.popPose();
    }
}
