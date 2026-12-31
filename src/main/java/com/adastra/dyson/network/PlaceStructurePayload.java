package com.adastra.dyson.network;

import com.adastra.dyson.AdAstraDyson;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client -> server: creative one-click placement of the projected multiblock structure. */
public record PlaceStructurePayload(String structure, BlockPos origin, Direction facing) implements CustomPacketPayload {
    public static final Type<PlaceStructurePayload> TYPE = new Type<>(AdAstraDyson.id("place_structure"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PlaceStructurePayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, PlaceStructurePayload::structure,
                    BlockPos.STREAM_CODEC, PlaceStructurePayload::origin,
                    Direction.STREAM_CODEC, PlaceStructurePayload::facing,
                    PlaceStructurePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PlaceStructurePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> StructurePlacer.place(context.player(), payload.structure(),
                payload.origin(), payload.facing()));
    }
}
