package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;

/** Registers the custom solar station sky (no clouds, huge sun overhead). */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID, value = Dist.CLIENT)
public final class ClientDimensionEffects {
    private ClientDimensionEffects() {
    }

    @SubscribeEvent
    public static void register(RegisterDimensionSpecialEffectsEvent event) {
        event.register(AdAstraDyson.id("solar_station"), new SolarStationEffects());
    }
}
