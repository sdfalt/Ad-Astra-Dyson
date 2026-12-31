package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.Entity;

/**
 * Cargo launch vehicle 3D item model: core stage, orange payload fairing with cargo doors,
 * nose cone, twin strap-on boosters, four fins and a triple engine cluster.
 * Same coordinate convention as Ad Astra rockets (root at y = 25, negative y is up) so
 * the Ad Astra-style item display transforms hold it overhead in third person.
 */
public final class LaunchVehicleModel extends EntityModel<Entity> {
    public static final ModelLayerLocation LAYER =
            new ModelLayerLocation(AdAstraDyson.id("launch_vehicle"), "main");

    private final ModelPart root;

    public LaunchVehicleModel(ModelPart root) {
        this.root = root.getChild("main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition main = mesh.getRoot().addOrReplaceChild("main", CubeListBuilder.create(),
                PartPose.offset(0.0F, 25.0F, 0.0F));

        main.addOrReplaceChild("core", CubeListBuilder.create()
                .texOffs(2, 2).addBox(-10F, -88F, -10F, 20F, 100F, 20F), PartPose.ZERO);
        main.addOrReplaceChild("interstage", CubeListBuilder.create()
                .texOffs(2, 124).addBox(-11F, -94F, -11F, 22F, 6F, 22F), PartPose.ZERO);
        main.addOrReplaceChild("fairing", CubeListBuilder.create()
                .texOffs(118, 2).addBox(-13F, -126F, -13F, 26F, 32F, 26F), PartPose.ZERO);
        main.addOrReplaceChild("nose1", CubeListBuilder.create()
                .texOffs(92, 124).addBox(-10F, -134F, -10F, 20F, 8F, 20F), PartPose.ZERO);
        main.addOrReplaceChild("nose2", CubeListBuilder.create()
                .texOffs(38, 154).addBox(-6F, -141F, -6F, 12F, 7F, 12F), PartPose.ZERO);
        main.addOrReplaceChild("nose3", CubeListBuilder.create()
                .texOffs(44, 176).addBox(-2F, -145F, -2F, 4F, 4F, 4F), PartPose.ZERO);
        main.addOrReplaceChild("engine_mount", CubeListBuilder.create()
                .texOffs(174, 124).addBox(-10F, 12F, -10F, 20F, 6F, 20F), PartPose.ZERO);
        main.addOrReplaceChild("nozzle_c", CubeListBuilder.create()
                .texOffs(120, 154).addBox(-4F, 18F, -4F, 8F, 8F, 8F), PartPose.ZERO);
        main.addOrReplaceChild("nozzle_l", CubeListBuilder.create()
                .texOffs(2, 176).addBox(-9F, 18F, -3F, 5F, 6F, 6F), PartPose.ZERO);
        main.addOrReplaceChild("nozzle_r", CubeListBuilder.create()
                .texOffs(2, 176).addBox(4F, 18F, -3F, 5F, 6F, 6F), PartPose.ZERO);
        main.addOrReplaceChild("booster_l", CubeListBuilder.create()
                .texOffs(84, 2).addBox(-18F, -46F, -4F, 8F, 66F, 8F), PartPose.ZERO);
        main.addOrReplaceChild("booster_r", CubeListBuilder.create()
                .texOffs(84, 2).addBox(10F, -46F, -4F, 8F, 66F, 8F), PartPose.ZERO);
        main.addOrReplaceChild("bnose1_l", CubeListBuilder.create()
                .texOffs(216, 154).addBox(-17F, -52F, -3F, 6F, 6F, 6F), PartPose.ZERO);
        main.addOrReplaceChild("bnose1_r", CubeListBuilder.create()
                .texOffs(216, 154).addBox(11F, -52F, -3F, 6F, 6F, 6F), PartPose.ZERO);
        main.addOrReplaceChild("bnose2_l", CubeListBuilder.create()
                .texOffs(26, 176).addBox(-16F, -56F, -2F, 4F, 4F, 4F), PartPose.ZERO);
        main.addOrReplaceChild("bnose2_r", CubeListBuilder.create()
                .texOffs(26, 176).addBox(12F, -56F, -2F, 4F, 4F, 4F), PartPose.ZERO);
        main.addOrReplaceChild("bnozzle_l", CubeListBuilder.create()
                .texOffs(190, 154).addBox(-17F, 20F, -3F, 6F, 7F, 6F), PartPose.ZERO);
        main.addOrReplaceChild("bnozzle_r", CubeListBuilder.create()
                .texOffs(190, 154).addBox(11F, 20F, -3F, 6F, 7F, 6F), PartPose.ZERO);
        main.addOrReplaceChild("fin_l", CubeListBuilder.create()
                .texOffs(172, 154).addBox(-24F, 4F, -1F, 6F, 14F, 2F), PartPose.ZERO);
        main.addOrReplaceChild("fin_r", CubeListBuilder.create()
                .texOffs(154, 154).addBox(18F, 4F, -1F, 6F, 14F, 2F), PartPose.ZERO);
        main.addOrReplaceChild("fin_f", CubeListBuilder.create()
                .texOffs(20, 154).addBox(-1F, 4F, 10F, 2F, 14F, 6F), PartPose.ZERO);
        main.addOrReplaceChild("fin_b", CubeListBuilder.create()
                .texOffs(2, 154).addBox(-1F, 4F, -16F, 2F, 14F, 6F), PartPose.ZERO);
        main.addOrReplaceChild("door_f", CubeListBuilder.create()
                .texOffs(88, 154).addBox(-7F, -122F, 13F, 14F, 18F, 1F), PartPose.ZERO);
        main.addOrReplaceChild("door_b", CubeListBuilder.create()
                .texOffs(88, 154).addBox(-7F, -122F, -14F, 14F, 18F, 1F), PartPose.ZERO);
        return LayerDefinition.create(mesh, 256, 256);
    }

    @Override
    public void setupAnim(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks,
                          float netHeadYaw, float headPitch) {
    }

    @Override
    public void renderToBuffer(com.mojang.blaze3d.vertex.PoseStack poseStack,
            com.mojang.blaze3d.vertex.VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
