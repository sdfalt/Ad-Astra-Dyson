package com.adastra.dyson.client;

import net.minecraft.client.model.HumanoidModel;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * Custom arm pose that raises both arms straight up so the player carries the launch vehicle
 * overhead with both hands, like lifting a rocket above the head.
 * <p>
 * The pose is registered through NeoForge's enum extension: {@code META-INF/enumextensions.json}
 * holds the entry and {@code neoforge.mods.toml} points at it with
 * {@code enumExtensions = "META-INF/enumextensions.json"} (without that key the file is ignored).
 * The transformer receives the whole humanoid model, so a single pose (applied to the hand that
 * holds the rocket) rotates both arms: the off-hand has no item and would otherwise keep the
 * default hanging pose.
 */
public final class LaunchVehicleArmPose {
    private LaunchVehicleArmPose() {
    }

    /** Arm pitch that points the arms straight up and slightly forward (radians). */
    public static final float ARM_X_ROT = -3.0F;

    public static final EnumProxy<HumanoidModel.ArmPose> CARRY_VEHICLE = new EnumProxy<>(
            HumanoidModel.ArmPose.class,
            false,
            (IArmPoseTransformer) (model, entity, arm) -> {
                model.rightArm.xRot = ARM_X_ROT;
                model.rightArm.yRot = 0.0F;
                model.rightArm.zRot = 0.0F;
                model.leftArm.xRot = ARM_X_ROT;
                model.leftArm.yRot = 0.0F;
                model.leftArm.zRot = 0.0F;
            });

    private static boolean resolved;
    private static HumanoidModel.ArmPose pose;

    /**
     * @return the registered pose, or {@code null} when the enum extension is unavailable
     *         (the caller then falls back to the vanilla holding pose and item transform).
     */
    public static HumanoidModel.ArmPose pose() {
        if (!resolved) {
            resolved = true;
            try {
                pose = CARRY_VEHICLE.getValue();
            } catch (RuntimeException e) {
                pose = null;
            }
        }
        return pose;
    }
}
