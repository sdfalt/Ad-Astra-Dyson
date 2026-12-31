package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FogType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

/** Draws the Dyson belt around the vanilla overworld sun right after the sky pass. */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID, value = Dist.CLIENT)
public final class ClientSkyEvents {
    /** Half-size of the vanilla sun quad: vanilla draws it at distance 100 with half-size 30. */
    private static final float VANILLA_SUN_RADIUS = 30.0F;
    /**
     * Radius of the visible vanilla sun disc: sun.png is a soft additive glow whose bright core
     * covers roughly 22% of the 30-unit quad half-size (measured in-game).
     */
    private static final float VANILLA_SUN_DISC_RADIUS = VANILLA_SUN_RADIUS * 0.22F;

    private ClientSkyEvents() {
    }

    /** Drops the cached ring progress when leaving a world so a new world starts clean. */
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientDysonRingState.clear();
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level.dimension() != Level.OVERWORLD) {
            return;
        }
        FogType fluid = event.getCamera().getFluidInCamera();
        if (fluid == FogType.POWDER_SNOW || fluid == FogType.LAVA) {
            // Vanilla skips the whole sky (sun included) while the camera is inside these fluids.
            return;
        }
        if (!ClientDysonRingState.synced() || !ClientDysonRingState.anyProgress()) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        // Vanilla rotates the sky by Axis.YP(-90) then Axis.XP(timeOfDay * 360); the sun centre ends
        // up at (-sin(angle), cos(angle), 0) with angle = timeOfDay * 2*PI.
        double angle = level.getTimeOfDay(partial) * Math.PI * 2.0;
        Vector3f sunDir = new Vector3f((float) -Math.sin(angle), (float) Math.cos(angle), 0.0F);
        float brightness = 1.0F - level.getRainLevel(partial);
        DysonRingSkyRenderer.render(event.getModelViewMatrix(), sunDir, VANILLA_SUN_DISC_RADIUS,
                level.getGameTime() + partial, brightness);

        // Restore the state vanilla renderSky leaves behind (see the tail of LevelRenderer.renderSky).
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }
}
