package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.world.DysonRingData;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * Draws the Dyson rings around the solar station's close-up sun (the station keeps its own look:
 * four tilted rings that grow piece by piece and collapse per ring). The overworld sun uses the
 * separate DysonRingSkyRenderer belt instead.
 *
 * <p>Every launched orbital frame and solar sail shows up as its own arc segment on its ring, so the
 * megastructure visibly grows one piece at a time. As soon as a ring has every sail deployed it
 * collapses into one continuous ring strip (a single draw call per completed ring) which keeps the
 * sky cheap even with all four rings finished.</p>
 */
public final class StationDysonRenderer {
    private static final ResourceLocation FRAME_TEXTURE = AdAstraDyson.id("textures/environment/dyson_frame.png");
    private static final ResourceLocation SAIL_TEXTURE = AdAstraDyson.id("textures/environment/dyson_sail.png");
    private static final ResourceLocation RING_TEXTURE = AdAstraDyson.id("textures/environment/dyson_station_ring.png");

    /** Ring radii as multiples of the sun disc half-size (station sun 38, overworld sun 30). */
    private static final float[] RADIUS = {1.18F, 1.40F, 1.62F, 1.84F};
    /** Tilt of each ring plane around the local X axis (degrees); gives the rings their ellipse look. */
    private static final float[] TILT_DEG = {48.0F, 62.0F, 40.0F, 70.0F};
    /** Roll of each ring around the view-to-sun axis (degrees) so the four rings are not parallel. */
    private static final float[] ROLL_DEG = {24.0F, -42.0F, 68.0F, -14.0F};
    /**
     * Orbital drift of each ring around the sun (radians per tick), alternating direction per ring:
     * roughly one lap per 31 / 39 / 52 / 63 seconds, so a ring (or the first few pieces of an
     * unfinished ring) visibly travels around the sun instead of looking frozen.
     */
    private static final float[] SPIN = {0.010F, -0.008F, 0.006F, -0.005F};

    /** Radial half-width of the frame band / sail band, as a fraction of the ring radius. */
    private static final float FRAME_HALF = 0.024F;
    private static final float SAIL_HALF = 0.060F;
    /** Arc segments of a completed ring's single strip mesh. */
    private static final int RING_SEGMENTS = 96;
    /** Everything is drawn on the same 100-unit sky shell vanilla uses for the sun. */
    private static final float DISTANCE = 100.0F;

    private StationDysonRenderer() {
    }

    /**
     * @param modelViewMatrix camera rotation-only matrix (the same matrix vanilla hands to sky rendering)
     * @param sunDir          world-space unit direction from the camera towards the sun
     * @param sunRadius       half-size of the sun disc billboard (38 station, 30 overworld)
     * @param time            game time in ticks (for the slow orbital drift)
     * @param brightness      alpha multiplier (1.0 clear, lowered by rain)
     */
    public static void render(Matrix4f modelViewMatrix, Vector3f sunDir, float sunRadius, float time, float brightness) {
        if (!ClientDysonRingState.synced() || !ClientDysonRingState.anyProgress()) {
            return;
        }
        // Keep the basis continuous while the overworld sun crosses the sky: the sun direction never
        // points along world Z, so using +Z as "up" avoids the orientation flip a vertical-up basis
        // would cause near the zenith.
        Vector3f up = Math.abs(sunDir.z()) > 0.99F ? new Vector3f(0.0F, 1.0F, 0.0F) : new Vector3f(0.0F, 0.0F, 1.0F);
        Matrix4f sunPose = new Matrix4f().lookAt(new Vector3f(0.0F, 0.0F, 0.0F),
                new Vector3f(sunDir).mul(DISTANCE), up);
        Matrix4f matrix = new Matrix4f(modelViewMatrix).mul(sunPose);

        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, brightness);

        // Depth-test the rings against each other so a near arc always covers a far arc; without
        // this, whichever ring happens to be drawn last paints over the others regardless of
        // depth (an inner ring would show on top of an outer ring's far side). The depth buffer
        // is cleared again right after, so the rings - like the sun - never occlude clouds or
        // terrain that are drawn later in the frame.
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        // Sails first, then frames on top, then the collapsed rings.
        drawPieceLayer(matrix, sunRadius, time, true);
        drawPieceLayer(matrix, sunRadius, time, false);
        drawCompleteRings(matrix, sunRadius, time);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, false);
        RenderSystem.depthMask(false);

        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** 0 = nothing built, 1 = individual frame/sail pieces, 2 = completed ring drawn as one strip. */
    public static int ringRenderMode(int ring) {
        if (ClientDysonRingState.complete(ring)) {
            return 2;
        }
        if (ClientDysonRingState.frames(ring) > 0 || ClientDysonRingState.sails(ring) > 0) {
            return 1;
        }
        return 0;
    }

    /** Number of individual quads drawn for the sail (or frame) layer of all unfinished rings. */
    public static int pieceQuadCount(boolean sails) {
        int quads = 0;
        for (int ring = 0; ring < DysonRingData.STAGES; ring++) {
            if (ringRenderMode(ring) != 1) {
                continue;
            }
            int count = sails ? ClientDysonRingState.sails(ring) : ClientDysonRingState.frames(ring);
            int total = sails ? DysonRingData.SAILS[ring] : DysonRingData.FRAMES[ring];
            quads += Math.max(0, Math.min(count, total));
        }
        return quads;
    }

    /** Number of quads used by all completed rings (each is one strip mesh of {@link #RING_SEGMENTS} quads). */
    public static int completeRingQuadCount() {
        int rings = 0;
        for (int ring = 0; ring < DysonRingData.STAGES; ring++) {
            if (ringRenderMode(ring) == 2) {
                rings++;
            }
        }
        return rings * RING_SEGMENTS;
    }

    private static boolean drawPieceLayer(Matrix4f matrix, float sunRadius, float time, boolean sails) {
        if (pieceQuadCount(sails) <= 0) {
            return false;
        }
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int ring = 0; ring < DysonRingData.STAGES; ring++) {
            if (ringRenderMode(ring) != 1) {
                continue;
            }
            int total = sails ? DysonRingData.SAILS[ring] : DysonRingData.FRAMES[ring];
            int count = Math.min(sails ? ClientDysonRingState.sails(ring) : ClientDysonRingState.frames(ring), total);
            if (count <= 0) {
                continue;
            }
            float radius = RADIUS[ring] * sunRadius;
            float half = radius * (sails ? SAIL_HALF : FRAME_HALF);
            RingBasis basis = basis(ring, time);
            float step = (float) (Math.PI * 2.0 / total);
            // Leave a seam between neighbouring panels so the progress reads as separate pieces.
            float gap = step * (sails ? 0.06F : 0.10F) * 0.5F;
            for (int k = 0; k < count; k++) {
                float a1 = basis.phase + k * step + gap;
                float a2 = basis.phase + (k + 1) * step - gap;
                addArcQuad(buffer, matrix, basis, a1, a2, radius - half, radius + half, 0.0F, 1.0F, 0.0F, 1.0F);
            }
        }
        RenderSystem.setShaderTexture(0, sails ? SAIL_TEXTURE : FRAME_TEXTURE);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        return true;
    }

    private static boolean drawCompleteRings(Matrix4f matrix, float sunRadius, float time) {
        if (completeRingQuadCount() <= 0) {
            return false;
        }
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        for (int ring = 0; ring < DysonRingData.STAGES; ring++) {
            if (ringRenderMode(ring) != 2) {
                continue;
            }
            float radius = RADIUS[ring] * sunRadius;
            float half = radius * SAIL_HALF;
            RingBasis basis = basis(ring, time);
            float step = (float) (Math.PI * 2.0 / RING_SEGMENTS);
            for (int k = 0; k < RING_SEGMENTS; k++) {
                float a1 = basis.phase + k * step;
                float a2 = a1 + step;
                float u1 = k / (float) RING_SEGMENTS;
                float u2 = (k + 1) / (float) RING_SEGMENTS;
                addArcQuad(buffer, matrix, basis, a1, a2, radius - half, radius + half, u1, u2, 0.0F, 1.0F);
            }
        }
        RenderSystem.setShaderTexture(0, RING_TEXTURE);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        return true;
    }

    private record RingBasis(float ux, float uy, float uz, float vx, float vy, float vz, float phase) {
    }

    /**
     * Orthonormal basis of a tilted ring in the sun billboard's local space: {@code u} lies in the
     * billboard plane, {@code v} is the billboard's Y axis tilted around X by the ring's tilt angle,
     * and both are rolled around the view axis. The ring centre is at (0, 0, -DISTANCE).
     */
    private static RingBasis basis(int ring, float time) {
        double tilt = Math.toRadians(TILT_DEG[ring]);
        double roll = Math.toRadians(ROLL_DEG[ring]);
        float ct = (float) Math.cos(tilt);
        float st = (float) Math.sin(tilt);
        float cr = (float) Math.cos(roll);
        float sr = (float) Math.sin(roll);
        return new RingBasis(cr, sr, 0.0F, -sr * ct, cr * ct, st, time * SPIN[ring]);
    }

    /** Adds one arc quad (angles a1..a2, radii r1..r2) with the given UV corners. */
    private static void addArcQuad(BufferBuilder buffer, Matrix4f matrix, RingBasis basis,
                                   float a1, float a2, float r1, float r2,
                                   float u1, float u2, float v1, float v2) {
        float c1 = Mth.cos(a1);
        float s1 = Mth.sin(a1);
        float c2 = Mth.cos(a2);
        float s2 = Mth.sin(a2);
        addVertex(buffer, matrix, basis, r1, c1, s1, u1, v1);
        addVertex(buffer, matrix, basis, r2, c1, s1, u1, v2);
        addVertex(buffer, matrix, basis, r2, c2, s2, u2, v2);
        addVertex(buffer, matrix, basis, r1, c2, s2, u2, v1);
    }

    private static void addVertex(BufferBuilder buffer, Matrix4f matrix, RingBasis basis,
                                  float r, float c, float s, float u, float v) {
        float x = r * (c * basis.ux + s * basis.vx);
        float y = r * (c * basis.uy + s * basis.vy);
        float z = -DISTANCE + r * (c * basis.uz + s * basis.vz);
        buffer.addVertex(matrix, x, y, z).setUv(u, v);
    }
}
