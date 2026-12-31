package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.multiblock.MultiblockBlueprint;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.network.ModNetwork;
import com.adastra.dyson.network.PlaceStructurePayload;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

/** Key handling for the projection: G locks/unlocks in PROJECT mode, double-G places in PLACE mode. */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID, value = Dist.CLIENT)
public final class ProjectionKeys {
    private static final String CATEGORY = "key.categories.ad_astra_dyson.projection";
    private static final long CONFIRM_WINDOW_MS = 5000L;
    public static final KeyMapping CONFIRM = new KeyMapping(
            "key.ad_astra_dyson.projection.confirm", Type.KEYSYM, 71, CATEGORY);
    private static long armedAt = 0L;

    private ProjectionKeys() {
    }

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(CONFIRM);
    }

    @SubscribeEvent
    public static void onClientTick(Post event) {
        while (CONFIRM.consumeClick()) {
            if (ProjectionState.mode() == ProjectionState.Mode.PLACE) {
                handlePlaceConfirm();
            } else if (ProjectionRenderer.isLocked()) {
                ProjectionRenderer.unlock();
            } else {
                ProjectionRenderer.lock();
            }
        }
    }

    private static void handlePlaceConfirm() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }
        BlockPos origin = ProjectionRenderer.origin();
        MultiblockType selected = ProjectionState.selected();
        if (origin == null || selected == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (armedAt != 0L && now - armedAt <= CONFIRM_WINDOW_MS) {
            armedAt = 0L;
            ModNetwork.sendToServer(new PlaceStructurePayload(selected.name(), origin, ProjectionRenderer.facing()));
            player.displayClientMessage(Component.translatable(
                    "message.ad_astra_dyson.projection.placed",
                    Component.translatable(MultiblockBlueprint.nameKey(selected))), true);
        } else {
            armedAt = now;
            player.displayClientMessage(Component.translatable(
                    "message.ad_astra_dyson.projection.confirm_place",
                    Component.translatable(MultiblockBlueprint.nameKey(selected)),
                    CONFIRM.getTranslatedKeyMessage()), true);
        }
    }

    public static void disarm() {
        armedAt = 0L;
    }
}
