package com.adastra.dyson.network;

import com.adastra.dyson.AdAstraDyson;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Sends the localizable multiblock validation reason for a controller to the client GUI.
 *
 * <p>The reason travels as a {@link Component} (a translation key plus its arguments), so the
 * client resolves it in its own language instead of receiving a pre-rendered server-side string.</p>
 */
public record SyncControllerStatusPayload(BlockPos pos, Component status) implements CustomPacketPayload {
    public static final Type<SyncControllerStatusPayload> TYPE = new Type<>(AdAstraDyson.id("controller_status"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncControllerStatusPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SyncControllerStatusPayload::pos,
                    ComponentSerialization.STREAM_CODEC, SyncControllerStatusPayload::status,
                    SyncControllerStatusPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
