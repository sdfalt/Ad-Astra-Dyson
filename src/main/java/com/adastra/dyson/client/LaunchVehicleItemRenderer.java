package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;

/**
 * Draws the launch vehicle item as a full 3D cargo rocket (instead of a flat sprite).
 * <p>
 * The model itself is built at 1:1 size (172 px = 10.75 blocks tall, core 20 px wide, twin
 * boosters out to 36 px, fins to 48 px), so it is longer and thicker than Ad Astra's tier 4
 * rocket (165 px model at 0.8 display scale = 8.25 blocks) without any extra upscaling.
 * <p>
 * Third person: {@link LaunchVehicleArmPose} raises both arms overhead and the transform below
 * is solved for that raised-arm hand frame, so the rocket lies flat on top of the head, nose to
 * the player's right, core resting on the head (core bottom y = -0.465 vs head top y = -0.50).
 * <p>
 * First person: like Ad Astra's rocket, it is carried horizontally above the head, nose to the
 * right, spanning the full screen width and occluding the top of the view only. The rocket's
 * midpoint (model y = -59) sits exactly on the screen's horizontal centre, so both ends run off
 * screen evenly; about 32% of the viewport is covered (top 43% of the screen height; Ad Astra
 * tier 4 is 26%), and the lower part of the view including the crosshair stays clear. The JSON
 * keeps both hand contexts at identity and the hand-frame transforms live here, because the
 * JSON left-hand mirroring does not reproduce the off-hand frame of this model.
 * <p>
 * Other contexts (GUI, ground, fixed, head) keep their transforms in the item model JSON.
 */
public final class LaunchVehicleItemRenderer extends BlockEntityWithoutLevelRenderer {
    public static final ResourceLocation TEXTURE =
            AdAstraDyson.id("textures/entity/rocket/launch_vehicle.png");

    /** Item-space rotation (degrees, XYZ order) that lays the rocket flat across the head. */
    private static final float FLAT_ROT_X_DEG = -81.8873F;
    private static final float FLAT_ROT_Z_DEG = -90.0F;
    /** 1.0x: the 172 px model is 10.75 blocks long as-is (tier 4 rocket at 0.8 is 8.25). */
    private static final float FLAT_SCALE = 1.0F;
    /**
     * Offsets in the hand frame: right hand (main hand for right-handed players). Solved against
     * the real render chain, which applies the item display transform and then the engine's
     * {@code translate(-0.5, -0.5, -0.5)} before {@code renderByItem} runs.
     */
    private static final float[] FLAT_OFFSET_RIGHT = {-3.50100F, 0.54646F, -0.07784F};
    /** Offsets in the hand frame: left hand (main hand for left-handed players). */
    private static final float[] FLAT_OFFSET_LEFT = {-2.75100F, 0.54646F, -0.07784F};

    /**
     * First person: rocket lying horizontally above the head (nose to the right, spanning the
     * screen width), occluding only the top part of the view like Ad Astra's rocket.
     * Rotation Rz(-90) maps model x -> +Y (up), model y -> -X (nose at -y points right),
     * model z -> +Z. Scale 0.38 (4.1 blocks) and offsets solved against the real first-person
     * chain: hand translate(+-0.56, -0.52, -0.72) -> engine translate(-0.5) -> these offsets ->
     * rotation -> scale. Design position T0 = (0.00, 0.68, -1.15): the rocket's midpoint sits at
     * view x = 0 (screen horizontal centre), both ends run off screen, coverage 32.5% of the
     * 1366x706 viewport (top y 0..305 px, 43% of height), crosshair clear.
     */
    private static final float FP_ROT_X_DEG = 0.0F;
    private static final float FP_ROT_Z_DEG = -90.0F;
    private static final float FP_SCALE = 0.38F;
    private static final float[] FP_OFFSET_RIGHT = {-1.43788F, 1.70000F, 0.07000F};
    private static final float[] FP_OFFSET_LEFT = {-0.31788F, 1.70000F, 0.07000F};

    private LaunchVehicleModel model;

    public LaunchVehicleItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                             MultiBufferSource buffer, int light, int overlay) {
        if (model == null) {
            model = new LaunchVehicleModel(
                    Minecraft.getInstance().getEntityModels().bakeLayer(LaunchVehicleModel.LAYER));
        }
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCullZOffset(TEXTURE));
        poseStack.pushPose();
        if (context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND) {
            if (LaunchVehicleArmPose.pose() != null) {
                float[] offset = context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND
                        ? FLAT_OFFSET_RIGHT : FLAT_OFFSET_LEFT;
                poseStack.translate(offset[0], offset[1], offset[2]);
                poseStack.mulPose(new Quaternionf().rotationXYZ(
                        (float) Math.toRadians(FLAT_ROT_X_DEG), 0.0F, (float) Math.toRadians(FLAT_ROT_Z_DEG)));
                poseStack.scale(FLAT_SCALE, FLAT_SCALE, FLAT_SCALE);
            } else {
                // Arm pose unavailable (enum extension missing): fall back to the Ad Astra-style
                // horizontal carry so the rocket still sits at shoulder height instead of drifting.
                poseStack.translate(-25.0F * 0.0625F, 4.5F * 0.0625F, -1.0F * 0.0625F);
                poseStack.mulPose(new Quaternionf().rotationXYZ(
                        (float) Math.toRadians(-90.0F), 0.0F, (float) Math.toRadians(-90.0F)));
                poseStack.scale(0.8F, 0.8F, 0.8F);
            }
        } else if (context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                || context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND) {
            float[] offset = context == ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                    ? FP_OFFSET_RIGHT : FP_OFFSET_LEFT;
            poseStack.translate(offset[0], offset[1], offset[2]);
            poseStack.mulPose(new Quaternionf().rotationXYZ(
                    (float) Math.toRadians(FP_ROT_X_DEG), 0.0F, (float) Math.toRadians(FP_ROT_Z_DEG)));
            poseStack.scale(FP_SCALE, FP_SCALE, FP_SCALE);
        }
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.translate(0.0, -1.501, 0.0);
        model.renderToBuffer(poseStack, consumer, light, overlay, -1);
        poseStack.popPose();
    }
}
