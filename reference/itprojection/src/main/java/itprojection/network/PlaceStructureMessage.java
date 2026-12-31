package itprojection.network;

import itprojection.Reference;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PlaceStructureMessage(String multiblock, BlockPos origin, Direction facing)
        implements CustomPacketPayload {
    public static final Type<PlaceStructureMessage> TYPE = new Type<>(Reference.rl("place_structure"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PlaceStructureMessage> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, PlaceStructureMessage::multiblock,
                    BlockPos.STREAM_CODEC, PlaceStructureMessage::origin,
                    Direction.STREAM_CODEC, PlaceStructureMessage::facing,
                    PlaceStructureMessage::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PlaceStructureMessage msg, IPayloadContext context) {
        context.enqueueWork(() -> StructurePlacer.place(context.player(), msg.multiblock(), msg.origin(), msg.facing()));
    }
}
