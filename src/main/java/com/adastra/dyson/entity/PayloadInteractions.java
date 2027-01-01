package com.adastra.dyson.entity;

import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.PayloadModules;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Right-click interactions of a payload module: dismantling it back into raw materials with the
 * payload dismantler, or loading it as cargo into a held launch vehicle. Split out of
 * {@link PayloadModuleEntity}.
 */
final class PayloadInteractions {
    private PayloadInteractions() {
    }

static InteractionResult dismantle(PayloadModuleEntity e, Player player) {
    if (!(e.level() instanceof ServerLevel) || e.isRemoved()) {
        return InteractionResult.PASS;
    }
    ItemStack module = e.moduleStack();
    for (ItemStack material : PayloadModules.materialsFor(e.getModuleType())) {
        if (player instanceof ServerPlayer serverPlayer) {
            ItemHandlerHelper.giveItemToPlayer(serverPlayer, material.copy());
        } else {
            player.getInventory().add(material.copy());
        }
    }
    if (player instanceof ServerPlayer serverPlayer) {
        serverPlayer.displayClientMessage(Component.translatable(
                "message.ad_astra_dyson.payload.dismantled", module.getHoverName()), true);
        serverPlayer.getCooldowns().addCooldown(ModRegistry.PAYLOAD_DISMANTLER.get(), 10);
    }
    e.discard();
    return InteractionResult.sidedSuccess(player.level().isClientSide);
}

static InteractionResult loadIntoRocket(PayloadModuleEntity e, Player player, ItemStack rocket) {
    if (!(e.level() instanceof ServerLevel) || e.isRemoved()) {
        return InteractionResult.PASS;
    }
    int code = rocket.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
    int type = e.getModuleType();
    int next;
    if (type == PayloadModules.FRAME) {
        if (code != 0) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.displayClientMessage(Component.translatable(
                        "message.ad_astra_dyson.rocket.cargo_full"), true);
            }
            return InteractionResult.sidedSuccess(true);
        }
        next = 1;
    } else {
        if (code > 0 || -code >= PayloadModules.ROCKET_MAX_SAILS) {
            if (player instanceof ServerPlayer serverPlayer) {
                serverPlayer.displayClientMessage(Component.translatable(
                        "message.ad_astra_dyson.rocket.cargo_full"), true);
            }
            return InteractionResult.sidedSuccess(true);
        }
        next = code - 1;
    }
    rocket.set(ModComponents.ROCKET_CARGO.get(), next);
    if (player instanceof ServerPlayer serverPlayer) {
        int loaded = type == PayloadModules.FRAME ? 1 : -next;
        int max = type == PayloadModules.FRAME ? PayloadModules.ROCKET_MAX_FRAMES : PayloadModules.ROCKET_MAX_SAILS;
        serverPlayer.displayClientMessage(Component.translatable(
                "message.ad_astra_dyson.rocket.loaded", e.moduleStack().getHoverName(), loaded, max), true);
    }
    e.discard();
    return InteractionResult.sidedSuccess(player.level().isClientSide);
}

}
