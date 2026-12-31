package com.adastra.dyson.network;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.util.RecipeFill;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Client -> server: JEI / EMI recipe fill request. Moves the recipe's item inputs from the player
 * inventory into the open machine input slot or item hatch.
 */
public record RecipeFillPayload(String recipe, BlockPos pos, int recipeIndex, boolean maxTransfer)
        implements CustomPacketPayload {
    public static final Type<RecipeFillPayload> TYPE = new Type<>(AdAstraDyson.id("recipe_fill"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RecipeFillPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, RecipeFillPayload::recipe,
                    BlockPos.STREAM_CODEC, RecipeFillPayload::pos,
                    ByteBufCodecs.VAR_INT, RecipeFillPayload::recipeIndex,
                    ByteBufCodecs.BOOL, RecipeFillPayload::maxTransfer,
                    RecipeFillPayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RecipeFillPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                RecipeFill.apply(player, payload.pos(), payload.recipe(), payload.recipeIndex(),
                        payload.maxTransfer());
            }
        });
    }
}
