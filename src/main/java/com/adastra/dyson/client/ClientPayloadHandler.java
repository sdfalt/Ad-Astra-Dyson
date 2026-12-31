package com.adastra.dyson.client;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Client-side cache for controller validation reasons pushed by the server. */
public final class ClientPayloadHandler {
    private static final Map<BlockPos, Component> CONTROLLER_STATUS = new ConcurrentHashMap<>();

    private ClientPayloadHandler() {
    }

    public static void handleControllerStatus(BlockPos pos, Component status) {
        if (status == null || status.getString().isEmpty()) {
            CONTROLLER_STATUS.remove(pos);
        } else {
            CONTROLLER_STATUS.put(pos.immutable(), status);
        }
    }

    /** Localizable validation reason for the controller at the given position, or an empty component. */
    public static Component controllerStatus(BlockPos pos) {
        return CONTROLLER_STATUS.getOrDefault(pos, Component.empty());
    }

    /** Stores the Dyson ring progress pushed by the server for the sky renderers. */
    public static void handleDysonRing(int[] frames, int[] sails, int mask) {
        ClientDysonRingState.update(frames, sails, mask);
    }
}
