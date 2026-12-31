package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Client-side sky for the solar station: no clouds, a hot orange haze and a huge sun hanging
 * almost directly overhead, so the station looks like it floats only about 10 km above the sun
 * instead of orbiting far away.
 */
public class SolarStationEffects extends DimensionSpecialEffects {
    private static final ResourceLocation SUN_TEXTURE =
            AdAstraDyson.id("textures/environment/solar_station_sun.png");
    private static final ResourceLocation GLOW_TEXTURE =
            AdAstraDyson.id("textures/environment/solar_station_glow.png");
    /** World direction of the sun: almost straight up (elevation ~67 degrees), slightly tilted. */
    private static final Vector3f SUN_DIR = new Vector3f(0.22F, 0.92F, 0.32F).normalize();
    /** Angular radius of the sun disc is about 21 degrees (it feels close, roughly 10 km away). */
    private static final float SUN_SIZE = 38.0F;
    private static final float GLOW_SIZE = 145.0F;

    public SolarStationEffects() {
        super(Float.NaN, false, SkyType.NORMAL, false, false);
    }

    /** No vanilla clouds in this dimension. */
    @Override
    public float getCloudHeight() {
        return Float.NaN;
    }

    /** Returning true tells vanilla the clouds were handled, so none are rendered. */
    @Override
    public boolean renderClouds(ClientLevel level, int ticks, float partialTick, PoseStack poseStack,
                                double camX, double camY, double camZ, Matrix4f modelViewMatrix,
                                Matrix4f projectionMatrix) {
        return true;
    }

    @Override
    public boolean renderSnowAndRain(ClientLevel level, int ticks, float partialTick, LightTexture lightTexture,
                                     double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public boolean tickRain(ClientLevel level, int ticks, Camera camera) {
        return true;
    }

    @Override
    public float[] getSunriseColor(float skyAngle, float partialTick) {
        return null;
    }

    /** Hot orange haze instead of the biome fog colour. */
    @Override
    public Vec3 getBrightnessDependentFogColor(Vec3 fogColor, float brightness) {
        double b = brightness * 0.94D + 0.06D;
        return new Vec3(1.0D * b, 0.48D * b, 0.30D * b);
    }

    @Override
    public boolean isFoggyAt(int x, int z) {
        return false;
    }

    @Override
    public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix,
                             Camera camera, Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
        setupFog.run();
        if (isFoggy) {
            return true;
        }
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        drawBillboard(modelViewMatrix, SUN_DIR, GLOW_SIZE, GLOW_TEXTURE);
        drawBillboard(modelViewMatrix, SUN_DIR, SUN_SIZE, SUN_TEXTURE);
        // Dyson rings sit around the close-up sun; they grow piece by piece and collapse per ring.
        StationDysonRenderer.render(modelViewMatrix, SUN_DIR, SUN_SIZE, ticks + partialTick, 1.0F);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        return true;
    }

    /** Draws a camera-facing textured quad at distance 100 in the world direction {@code dir}. */
    private static void drawBillboard(Matrix4f modelViewMatrix, Vector3f dir, float size, ResourceLocation texture) {
        Vector3f up = Math.abs(dir.y()) > 0.9F ? new Vector3f(0.0F, 0.0F, 1.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
        Matrix4f sunPose = new Matrix4f().lookAt(new Vector3f(0.0F, 0.0F, 0.0F),
                new Vector3f(dir).mul(100.0F), up);
        Matrix4f matrix = new Matrix4f(modelViewMatrix).mul(sunPose);
        RenderSystem.setShaderTexture(0, texture);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,
                DefaultVertexFormat.POSITION_TEX);
        buffer.addVertex(matrix, -size, -size, -100.0F).setUv(0.0F, 0.0F);
        buffer.addVertex(matrix, size, -size, -100.0F).setUv(1.0F, 0.0F);
        buffer.addVertex(matrix, size, size, -100.0F).setUv(1.0F, 1.0F);
        buffer.addVertex(matrix, -size, size, -100.0F).setUv(0.0F, 1.0F);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
}
