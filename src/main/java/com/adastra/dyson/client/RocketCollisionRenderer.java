package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.entity.RocketCollisionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Invisible renderer for {@link RocketCollisionEntity}: the parked rocket itself is drawn by the
 * controller block entity renderer, this entity only carries its collision box.
 */
public class RocketCollisionRenderer extends EntityRenderer<RocketCollisionEntity> {
    public RocketCollisionRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(RocketCollisionEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
    }

    @Override
    public ResourceLocation getTextureLocation(RocketCollisionEntity entity) {
        return AdAstraDyson.id("textures/entity/rocket_collision.png");
    }
}
