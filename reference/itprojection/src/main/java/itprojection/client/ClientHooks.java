package itprojection.client;

import net.minecraft.client.Minecraft;

/** Client-only entry point; never loaded on a dedicated server. */
public final class ClientHooks {
    private ClientHooks() {
    }

    public static void openProjectionScreen() {
        Minecraft.getInstance().setScreen(new ProjectionScreen());
    }
}
