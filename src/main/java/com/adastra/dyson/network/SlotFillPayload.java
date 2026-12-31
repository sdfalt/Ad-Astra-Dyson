package com.adastra.dyson.network;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.util.RecipeFill;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server: JEI / EMI drag-and-drop fill request. Moves up to one stack of the dragged
 * item from the player inventory into the open machine input slot or item hatch.
 */
public record SlotFillPayload(BlockPos pos, ItemStack stack) implements CustomPacketPayload {
    public static final Type<SlotFillPayload> TYPE = new Type<>(AdAstraDyson.id("slot_fill"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SlotFillPayload> STREAM_CODEC =
            StreamCodec.composite(
                    BlockPos.STREAM_CODEC, SlotFillPayload::pos,
                    ItemStack.STREAM_CODEC, SlotFillPayload::stack,
                    SlotFillPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SlotFillPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                RecipeFill.applyDragged(player, payload.pos(), payload.stack());
            }
        });
    }
}
