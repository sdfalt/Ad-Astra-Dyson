package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.registry.ModMenus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** Binds the three menu types to their client screens. */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID, value = Dist.CLIENT)
public final class ClientScreens {
    private ClientScreens() {
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(ModMenus.MACHINE.get(), MachineScreen::new);
        event.register(ModMenus.HATCH.get(), HatchScreen::new);
        event.register(ModMenus.CONTROLLER.get(), ControllerScreen::new);
    }
}
