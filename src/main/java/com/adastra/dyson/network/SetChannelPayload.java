package com.adastra.dyson.network;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.world.ControllerChannels;
import com.adastra.dyson.multiblock.MultiblockType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server: sets the cargo channel (0..1000) of a launch pad or station receiver controller.
 * Sent by the channel input of the controller screen.
 */
public record SetChannelPayload(BlockPos pos, int channel) implements CustomPacketPayload {
    public static final Type<SetChannelPayload> TYPE = new Type<>(AdAstraDyson.id("set_channel"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetChannelPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SetChannelPayload::pos,
                    ByteBufCodecs.VAR_INT, SetChannelPayload::channel,
                    SetChannelPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SetChannelPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            BlockPos pos = payload.pos();
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 64.0) {
                return;
            }
            if (!(player.level().getBlockEntity(pos) instanceof ControllerBlockEntity controller)
                    || !controller.supportsChannel()) {
                return;
            }
            int clamped = ControllerChannels.clamp(payload.channel());
            ControllerBlockEntity owner = ControllerChannels.findOwner(
                    player.server, controller.type().kind, clamped, controller);
            if (owner != null && clamped != controller.channel()) {
                // One channel can only be assigned once per role: another launch pad (or station
                // receiver) already uses it.
                Component message = Component.translatable(controller.type().kind == MultiblockType.Kind.LAUNCH_PAD
                        ? "message.ad_astra_dyson.channel.in_use_launch_pad"
                        : "message.ad_astra_dyson.channel.in_use_station", clamped);
                player.displayClientMessage(message, true);
                return;
            }
            controller.setChannel(clamped);
            player.displayClientMessage(
                    Component.translatable("message.ad_astra_dyson.channel.set", clamped), true);
        });
    }
}
