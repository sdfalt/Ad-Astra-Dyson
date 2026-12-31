package com.adastra.dyson.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;

import java.util.HashMap;
import java.util.Map;

/** Wraps a buffer source and forces a fixed alpha on every vertex, used for ghost blocks. */
final class GhostBuffer implements MultiBufferSource {
    private final MultiBufferSource delegate;
    private final int alpha;
    private final Map<RenderType, VertexConsumer> cache = new HashMap<>();

    GhostBuffer(MultiBufferSource delegate, int alpha) {
        this.delegate = delegate;
        this.alpha = alpha;
    }

    /** The wrapped buffer source (used to reuse a GhostBuffer across frames). */
    MultiBufferSource delegate() {
        return this.delegate;
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return this.cache.computeIfAbsent(type,
                t -> new AlphaVertexConsumer(this.delegate.getBuffer(t), this.alpha));
    }

    private record AlphaVertexConsumer(VertexConsumer inner, int alpha) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            this.inner.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer addVertex(Matrix4f m, float x, float y, float z) {
            this.inner.addVertex(m, x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            this.inner.setColor(r, g, b, this.alpha);
            return this;
        }

        @Override
        public VertexConsumer setColor(int packed) {
            this.inner.setColor(packed);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            this.inner.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            this.inner.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            this.inner.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            this.inner.setNormal(x, y, z);
            return this;
        }
    }
}
