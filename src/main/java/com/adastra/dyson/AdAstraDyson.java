package com.adastra.dyson;

import com.adastra.dyson.registry.ModBlockEntities;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.registry.ModCreativeTabs;
import com.adastra.dyson.registry.ModEntities;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.registry.ModMenus;
import com.adastra.dyson.registry.ModRecipes;
import com.adastra.dyson.registry.ModRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import org.slf4j.Logger;

@Mod(AdAstraDyson.MOD_ID)
public final class AdAstraDyson {
    public static final String MOD_ID = "ad_astra_dyson";
    public static final Logger LOGGER = LogUtils.getLogger();

    public AdAstraDyson(IEventBus modEventBus, ModContainer modContainer) {
        ModRegistry.register(modEventBus);
        ModFluids.register(modEventBus);
        ModComponents.register(modEventBus);
        ModEntities.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModRecipes.register(modEventBus);
        ModCreativeTabs.register(modEventBus);
        ModMenus.register(modEventBus);
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        LOGGER.info("Ad Astra Dyson v0.21 loaded: machines, fluids, pipes, multiblocks, rockets and Dyson rings.");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
