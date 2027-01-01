package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.entity.TurntableCollisionEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/**
 * Invisible renderer for {@link TurntableCollisionEntity}: the turntable disc itself is drawn by
 * the controller block entity renderer, this entity only carries its collision slab.
 */
public class TurntableCollisionRenderer extends EntityRenderer<TurntableCollisionEntity> {
    public TurntableCollisionRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(TurntableCollisionEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
    }

    @Override
    public ResourceLocation getTextureLocation(TurntableCollisionEntity entity) {
        return AdAstraDyson.id("textures/entity/turntable_collision.png");
    }
}
