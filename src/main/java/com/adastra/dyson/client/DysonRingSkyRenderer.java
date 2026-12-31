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
import org.joml.Matrix4fStack;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * Draws the Dyson belts wrapped around the overworld sun.
 *
 * <p>Every ring that has been started gets its own straight rectangular strip lying on the sun's
 * sphere along a great circle: the near half is seen as a wide flat band pressed onto the sun's
 * face and reaching both limbs, while the rest of the strip wraps around the sun's edge to the far
 * side, where the sun hides it. A ring that is not finished yet only covers the share of the lap
 * it has actually built (centred on the middle of the sun's face, growing towards both limbs), so
 * an unfinished ring shows a partial belt rather than a complete one. Each belt's texture scrolls
 * along its great circle, so the hull plates and plasma channels travel across the sun's face,
 * vanish around one limb and re-emerge from the other. Rings differ in orbit radius, crossing
 * angle, tilt and phase so that two or more completed rings show up as separate crossing bands.</p>
 */
public final class DysonRingSkyRenderer {
    private static final ResourceLocation RING_TEXTURE = AdAstraDyson.id("textures/environment/dyson_ring.png");

    /**
     * Per-ring belt layout, indexed by ring (0..3). Every ring that has any progress gets its own
     * belt: slightly different orbit radius, crossing angle (roll), pole tilt and texture phase so
     * two or more rings read as separate bands crossing the sun instead of one merged band.
     */
    private static final float[] RING_RADIUS = {1.30F, 1.36F, 1.42F, 1.48F};
    private static final float[] RING_ROLL_DEGREES = {-18.0F, 16.0F, -36.0F, 34.0F};
    private static final float[] RING_POLE_TILT_DEGREES = {5.0F, -6.0F, 8.0F, -9.0F};
    private static final float[] RING_PHASE_OFFSET = {0.0F, 2.1F, 4.2F, 1.3F};
    /** Angular half-width of a belt across the sphere (degrees): how wide the band is. */
    private static final float HALF_WIDTH_DEGREES = 8.0F;
    /** Texture repeats around one full lap of a belt. */
    private static final float TEXTURE_REPEATS = 5.0F;
    /** Angular speed of a belt's material along the great circle (radians per tick): one lap per ~17 s. */
    private static final float SPIN = 0.018F;
    /** Arc segments used to approximate a belt's great circle. */
    private static final int SEGMENTS = 72;
    /** Everything is drawn on the same 100-unit sky shell vanilla uses for the sun. */
    private static final float DISTANCE = 100.0F;

    private DysonRingSkyRenderer() {
    }

    /**
     * @param modelViewMatrix camera rotation-only matrix (the same matrix vanilla hands to sky rendering)
     * @param sunDir          world-space unit direction from the camera towards the sun
     * @param discRadius      radius of the visible sun disc in sky units (6.6 overworld, 14 station)
     * @param time            game time in ticks (drives the belt's travel around the sun)
     * @param brightness      alpha multiplier (1.0 clear, lowered by rain)
     */
    public static void render(Matrix4f modelViewMatrix, Vector3f sunDir, float discRadius, float time, float brightness) {
        if (!ClientDysonRingState.synced() || !ClientDysonRingState.anyProgress()) {
            return;
        }
        float halfWidth = HALF_WIDTH_DEGREES * Mth.DEG_TO_RAD;
        Matrix4f matrix = new Matrix4f(modelViewMatrix).mul(billboardPose(sunDir, DISTANCE));

        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE,
                GlStateManager.DestFactor.ZERO);
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, brightness);

        // BufferUploader multiplies vertices by RenderSystem.getModelViewMatrix(); the camera rotation
        // is already baked into 'matrix', so draw under an identity model-view matrix.
        // Depth-test the belts against each other so where two belts cross the nearer one covers
        // the farther one; the depth buffer is cleared again afterwards so the belts, like the
        // vanilla sun, never occlude clouds or terrain drawn later in the frame.
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        Matrix4fStack stack = pushIdentityModelView();
        try {
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            for (int ring = 0; ring < DysonRingData.STAGES; ring++) {
                float built = ringProgress(ring);
                if (built <= 0.0F) {
                    continue;
                }
                float phase = (float) ((time * (double) SPIN + RING_PHASE_OFFSET[ring]) % (Math.PI * 2.0));
                appendBelt(buffer, matrix, discRadius * RING_RADIUS[ring], halfWidth,
                        RING_ROLL_DEGREES[ring] * Mth.DEG_TO_RAD,
                        RING_POLE_TILT_DEGREES[ring] * Mth.DEG_TO_RAD, phase, built);
            }
            RenderSystem.setShaderTexture(0, RING_TEXTURE);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        } finally {
            popModelView(stack);
        }
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, false);
        RenderSystem.depthMask(false);

        RenderSystem.enableCull();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    /**
     * Built fraction of one ring in [0, 1]: 1 once the ring is complete, otherwise the share of
     * its frames and sails that have actually been deployed. The overworld belt for that ring only
     * spans this fraction of the full lap, so a half-built ring shows a half-built belt instead of
     * a complete one.
     */
    public static float ringProgress(int ring) {
        if (ClientDysonRingState.complete(ring)) {
            return 1.0F;
        }
        int frames = DysonRingData.FRAMES[ring];
        int sails = DysonRingData.SAILS[ring];
        int total = frames + sails;
        if (total <= 0) {
            return 0.0F;
        }
        int placed = Math.max(0, Math.min(ClientDysonRingState.frames(ring), frames))
                + Math.max(0, Math.min(ClientDysonRingState.sails(ring), sails));
        return Mth.clamp((float) placed / (float) total, 0.0F, 1.0F);
    }

    /**
     * Appends one belt to the vertex buffer.
     *
     * @param radius    orbit radius of the belt (sky units, around the sun centre)
     * @param halfWidth angular half-width of the band across the sphere (radians)
     * @param roll      roll of the belt's great circle on screen (radians)
     * @param poleTilt  tilt of the belt's pole towards the camera (radians): a subtle 3D bow
     * @param phase     texture scroll phase (radians)
     * @param built     built fraction of the ring in (0, 1]: the belt only covers this share of the
     *                  great circle, centred on the middle of the sun's visible face, so a
     *                  partially built ring grows outwards from the sun's centre towards both limbs
     *                  (and wraps behind the sun once the front half is complete)
     */
    private static void appendBelt(BufferBuilder buffer, Matrix4f matrix, float radius, float halfWidth,
                                   float roll, float poleTilt, float phase, float built) {
        // Great-circle frame around the sun, in the sun billboard's local space (sun centre at
        // (0, 0, -DISTANCE), local +Z towards the camera): e1 is the line where the belt reaches the
        // sun's limbs, e2 the in-plane perpendicular, N the belt's pole.
        float cosR = Mth.cos(roll);
        float sinR = Mth.sin(roll);
        float cosP = Mth.cos(poleTilt);
        float sinP = Mth.sin(poleTilt);
        Vector3f e1 = new Vector3f(cosR, sinR, 0.0F);
        Vector3f e2 = new Vector3f(sinP * sinR, -sinP * cosR, -cosP);
        Vector3f pole = new Vector3f(-cosP * sinR, cosP * cosR, -sinP);

        // Angle a = -pi/2 is the middle of the sun's visible face; a = -pi and a = 0 are the two
        // limbs (where the belt wraps round to the far side). The built part of the ring is the
        // arc centred on the face middle with length built * 2*pi.
        float halfArc = built * (float) Math.PI;
        float faceCentre = (float) (-Math.PI / 2.0);
        float aStart = faceCentre - halfArc;
        float aEnd = faceCentre + halfArc;
        int segments = Math.max(1, Mth.ceil(built * SEGMENTS));
        float step = (aEnd - aStart) / segments;

        Vector3f c1 = new Vector3f();
        Vector3f c2 = new Vector3f();
        float cosW = Mth.cos(halfWidth);
        float sinW = Mth.sin(halfWidth);
        for (int i = 0; i < segments; i++) {
            float a1 = aStart + i * step;
            float a2 = a1 + step;
            centre(c1, e1, e2, a1);
            centre(c2, e1, e2, a2);
            // Only the near half of the orbit is drawn: the far half is the part the sun hides,
            // so it must never show up on the sun's visible side.
            if (c1.z() <= 0.0F && c2.z() <= 0.0F) {
                continue;
            }
            float u1 = uCoord(a1, phase);
            float u2 = uCoord(a2, phase);
            // Taper the belt towards the limbs so its ends look like they wrap around the sun's
            // edge instead of stopping in mid-air.
            float t1 = taper(a1);
            float t2 = taper(a2);
            addVertex(buffer, matrix, c1, pole, cosW, -sinW * t1, radius, u1, 0.0F);
            addVertex(buffer, matrix, c1, pole, cosW, sinW * t1, radius, u1, 1.0F);
            addVertex(buffer, matrix, c2, pole, cosW, sinW * t2, radius, u2, 1.0F);
            addVertex(buffer, matrix, c2, pole, cosW, -sinW * t2, radius, u2, 0.0F);
        }
    }

    /** Taper factor of the belt at great-circle angle {@code a}: 1 in the middle, 0 at the limbs. */
    private static float taper(float a) {
        float s = Mth.abs(Mth.sin(a));
        return Mth.clamp(s / 0.20F, 0.0F, 1.0F);
    }

    /** Unit vector of the great circle's centreline at angle {@code a}. */
    private static void centre(Vector3f out, Vector3f e1, Vector3f e2, float a) {
        float ca = Mth.cos(a);
        float sa = Mth.sin(a);
        out.set(ca * e1.x() + sa * e2.x(), ca * e1.y() + sa * e2.y(), ca * e1.z() + sa * e2.z());
    }

    /**
     * Adds one belt vertex: the sphere point at great-circle angle {@code a} (centre vector
     * {@code c}) shifted across the belt by {@code cosW * c + sinB * pole}, placed on the orbit
     * sphere of the given radius.
     */
    private static void addVertex(BufferBuilder buffer, Matrix4f matrix, Vector3f c, Vector3f pole,
                                  float cosW, float sinB, float radius, float uu, float vv) {
        float nx = cosW * c.x() + sinB * pole.x();
        float ny = cosW * c.y() + sinB * pole.y();
        float nz = cosW * c.z() + sinB * pole.z();
        float len = Mth.sqrt(nx * nx + ny * ny + nz * nz);
        nx /= len;
        ny /= len;
        nz /= len;
        buffer.addVertex(matrix, radius * nx, radius * ny, radius * nz - DISTANCE).setUv(uu, vv);
    }

    /** Texture U along the belt for great-circle angle {@code a}: repeats around the lap and scrolls with time. */
    private static float uCoord(float a, float phase) {
        return (a - phase) * (TEXTURE_REPEATS / (float) (Math.PI * 2.0));
    }

    /** Overall construction progress in [0, 1] across all rings (frames and sails combined). */
    public static float progressFraction() {
        long placed = 0L;
        long total = 0L;
        for (int ring = 0; ring < DysonRingData.STAGES; ring++) {
            int frames = DysonRingData.FRAMES[ring];
            int sails = DysonRingData.SAILS[ring];
            total += frames + sails;
            if (ClientDysonRingState.complete(ring)) {
                placed += frames + sails;
            } else {
                placed += Math.max(0, Math.min(ClientDysonRingState.frames(ring), frames));
                placed += Math.max(0, Math.min(ClientDysonRingState.sails(ring), sails));
            }
        }
        if (total <= 0L) {
            return 0.0F;
        }
        return Mth.clamp((float) placed / (float) total, 0.0F, 1.0F);
    }

    /**
     * Up vector for the camera-facing basis of a sky billboard. World up (+Y) is used so that local
     * +X really is screen-right and local +Y really is screen-up for a camera without roll (the
     * overworld sun and the station sun are both viewed by such a camera). +Z is only used as a
     * fallback when the sun is straight overhead, where the horizontal basis is degenerate anyway.
     */
    public static Vector3f upFor(Vector3f dir) {
        return Math.abs(dir.y()) > 0.995F ? new Vector3f(0.0F, 0.0F, 1.0F) : new Vector3f(0.0F, 1.0F, 0.0F);
    }

    /**
     * Camera-to-world pose for camera-facing sky geometry: local {@code (0, 0, -distance)} maps to
     * world direction {@code dir * distance}, local +X is screen-right, local +Y is screen-up and
     * local +Z points back towards the camera.
     *
     * <p>JOML's {@link Matrix4f#lookAt(Vector3f, Vector3f, Vector3f)} builds the world-to-camera view
     * matrix, so it has to be inverted to place geometry in the world. Using it directly (as earlier
     * versions did) sent the billboard to {@code lookAt * (0, 0, -100)} instead of {@code dir * 100},
     * which is why the rings were drawn around a point below the horizon: misaligned in the station
     * and completely out of view in the overworld.</p>
     */
    public static Matrix4f billboardPose(Vector3f dir, float distance) {
        Vector3f up = upFor(dir);
        return new Matrix4f().lookAt(new Vector3f(0.0F, 0.0F, 0.0F), new Vector3f(dir).mul(distance), up).invert();
    }

    /** Pushes an identity model-view matrix so BufferUploader does not re-apply the camera rotation. */
    public static Matrix4fStack pushIdentityModelView() {
        Matrix4fStack stack = RenderSystem.getModelViewStack();
        stack.pushMatrix();
        stack.identity();
        RenderSystem.applyModelViewMatrix();
        return stack;
    }

    /** Restores the model-view stack pushed by {@link #pushIdentityModelView()}. */
    public static void popModelView(Matrix4fStack stack) {
        stack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
}
