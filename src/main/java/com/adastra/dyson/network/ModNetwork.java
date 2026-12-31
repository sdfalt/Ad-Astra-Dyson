package com.adastra.dyson.network;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.client.ClientPayloadHandler;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Registers the mod's clientbound payloads. */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID)
public final class ModNetwork {
    private ModNetwork() {
    }

    @SubscribeEvent
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(SyncControllerStatusPayload.TYPE, SyncControllerStatusPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        () -> ClientPayloadHandler.handleControllerStatus(payload.pos(), payload.status())));
        registrar.playToClient(SyncDysonRingPayload.TYPE, SyncDysonRingPayload.STREAM_CODEC,
                (payload, context) -> context.enqueueWork(
                        () -> ClientPayloadHandler.handleDysonRing(payload.frames(), payload.sails(), payload.mask())));
        registrar.playToServer(PlaceStructurePayload.TYPE, PlaceStructurePayload.STREAM_CODEC,
                PlaceStructurePayload::handle);
        registrar.playToServer(RecipeFillPayload.TYPE, RecipeFillPayload.STREAM_CODEC,
                RecipeFillPayload::handle);
        registrar.playToServer(SlotFillPayload.TYPE, SlotFillPayload.STREAM_CODEC,
                SlotFillPayload::handle);
        registrar.playToServer(SetChannelPayload.TYPE, SetChannelPayload.STREAM_CODEC,
                SetChannelPayload::handle);
    }

    public static void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
    }
}
