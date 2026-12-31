package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.entity.PayloadModuleEntity;
import com.adastra.dyson.util.PayloadModules;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Renders a payload module as its physical 3x3x6 frame / 3x1x3 sail block structure. */
public class PayloadModuleRenderer extends EntityRenderer<PayloadModuleEntity> {
    private static final ResourceLocation TEXTURE = AdAstraDyson.id("textures/block/special_steel_block.png");

    private final BlockRenderDispatcher blockRenderer;

    public PayloadModuleRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.0F;
        this.shadowStrength = 0.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(PayloadModuleEntity entity) {
        return TEXTURE;
    }

    @Override
    public void render(PayloadModuleEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        int type = entity.getModuleType();
        float yaw = Mth.lerp(partialTick, entity.yRotO, entity.getYRot());
        int light = LevelRenderer.getLightColor(entity.level(), entity.blockPosition());
        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(-yaw));
        poseStack.translate(PayloadModules.offsetX(type), 0.0F, PayloadModules.offsetZ(type));
        for (PayloadModules.Cell cell : PayloadModules.layout(type)) {
            poseStack.pushPose();
            poseStack.translate(cell.x(), cell.y(), cell.z());
            BlockState state = cell.block().defaultBlockState();
            RenderType renderType = ItemBlockRenderTypes.getRenderType(state, false);
            blockRenderer.renderSingleBlock(state, poseStack, buffer, light, OverlayTexture.NO_OVERLAY,
                    ModelData.EMPTY, renderType);
            poseStack.popPose();
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }
}
