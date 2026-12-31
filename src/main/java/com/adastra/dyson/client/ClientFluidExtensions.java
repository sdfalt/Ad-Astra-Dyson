package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.registry.ModFluids;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Client-side textures for the seven custom fluids. */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID, value = Dist.CLIENT)
public final class ClientFluidExtensions {
    private ClientFluidExtensions() {
    }

    @SubscribeEvent
    public static void register(RegisterClientExtensionsEvent event) {
        for (ModFluids.Entry entry : ModFluids.ALL.values()) {
            event.registerFluidType(new IClientFluidTypeExtensions() {
                @Override
                public ResourceLocation getStillTexture() {
                    return AdAstraDyson.id("block/" + entry.name + "_still");
                }

                @Override
                public ResourceLocation getFlowingTexture() {
                    return AdAstraDyson.id("block/" + entry.name + "_flow");
                }
            }, entry.type.get());
        }
    }
}
