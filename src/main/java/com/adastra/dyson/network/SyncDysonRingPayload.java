package com.adastra.dyson.network;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.world.DysonRingData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Syncs the four Dyson ring stages (frames, sails, completion mask) to every client for sky rendering. */
public record SyncDysonRingPayload(int[] frames, int[] sails, int mask) implements CustomPacketPayload {
    public static final Type<SyncDysonRingPayload> TYPE = new Type<>(AdAstraDyson.id("dyson_ring"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncDysonRingPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                for (int i = 0; i < DysonRingData.STAGES; i++) {
                    buf.writeVarInt(payload.frames[i]);
                    buf.writeVarInt(payload.sails[i]);
                }
                buf.writeByte(payload.mask);
            },
            buf -> {
                int[] frames = new int[DysonRingData.STAGES];
                int[] sails = new int[DysonRingData.STAGES];
                for (int i = 0; i < DysonRingData.STAGES; i++) {
                    frames[i] = buf.readVarInt();
                    sails[i] = buf.readVarInt();
                }
                return new SyncDysonRingPayload(frames, sails, buf.readUnsignedByte());
            });

    public static SyncDysonRingPayload of(DysonRingData data) {
        int[] frames = new int[DysonRingData.STAGES];
        int[] sails = new int[DysonRingData.STAGES];
        int mask = 0;
        for (int i = 0; i < DysonRingData.STAGES; i++) {
            frames[i] = data.framesPlaced(i);
            sails[i] = data.sailsPlaced(i);
            if (data.isComplete(i)) {
                mask |= 1 << i;
            }
        }
        return new SyncDysonRingPayload(frames, sails, mask);
    }

    public boolean complete(int ring) {
        return (mask & (1 << ring)) != 0;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
