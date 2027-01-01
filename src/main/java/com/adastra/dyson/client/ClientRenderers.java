package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.registry.ModBlockEntities;
import com.adastra.dyson.registry.ModEntities;
import com.adastra.dyson.registry.ModRegistry;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Registers the client-side renderers for payload modules, controllers (turntable disc / launch pad rocket) and the 3D launch vehicle item. */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID, value = Dist.CLIENT)
public final class ClientRenderers {
    private ClientRenderers() {
    }

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.PAYLOAD_MODULE.get(), PayloadModuleRenderer::new);
        event.registerEntityRenderer(ModEntities.ROCKET_COLLISION.get(), RocketCollisionRenderer::new);
        event.registerEntityRenderer(ModEntities.TURNTABLE_COLLISION.get(), TurntableCollisionRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CONTROLLER.get(), ControllerRenderer::new);
    }

    @SubscribeEvent
    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LaunchVehicleModel.LAYER, LaunchVehicleModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void registerItemExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private BlockEntityWithoutLevelRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) {
                    renderer = new LaunchVehicleItemRenderer();
                }
                return renderer;
            }

            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                return LaunchVehicleArmPose.pose();
            }
        }, ModRegistry.LAUNCH_VEHICLE.get());
    }
}
