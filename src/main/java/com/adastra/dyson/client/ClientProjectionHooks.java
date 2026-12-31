package com.adastra.dyson.client;

import net.minecraft.client.Minecraft;

/** Client-only entry point; never loaded on a dedicated server. */
public final class ClientProjectionHooks {
    private ClientProjectionHooks() {
    }

    public static void openProjectionScreen() {
        Minecraft.getInstance().setScreen(new ProjectionScreen());
    }
}
