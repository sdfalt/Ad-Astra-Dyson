package com.adastra.dyson.item;

import com.adastra.dyson.Config;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.util.PayloadModules;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Reusable cargo launch vehicle: carries payload modules and cargo fuel (players cannot ride it).
 * Right-click a payload module entity to load it (one frame or up to six sails per launch); insert
 * it into a formed launch pad (right-click the controller, the GUI slot or the item input hatch)
 * where the pad fills its propellant tank and its cargo fuel tank, then launches the cargo to a
 * formed space station receiving module on the same channel.
 */
public class RocketItem extends Item {
    public RocketItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.pass(stack);
        }
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(
                    Component.translatable("message.ad_astra_dyson.rocket.need_launch_pad"), true);
        }
        return InteractionResultHolder.fail(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0) > 0
                || stack.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0) != 0
                || stack.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0) > 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        int fuel = stack.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0);
        int cargo = stack.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
        int cargoFuel = stack.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
        tooltip.add(Component.translatable("tooltip.ad_astra_dyson.rocket_fuel", fuel).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.ad_astra_dyson.rocket_cargo_fuel", cargoFuel,
                Config.ROCKET_CARGO_FUEL_CAPACITY.get()).withStyle(ChatFormatting.GOLD));
        if (cargo == 0) {
            tooltip.add(Component.translatable("tooltip.ad_astra_dyson.rocket_cargo_empty").withStyle(ChatFormatting.GRAY));
        } else {
            int count = Math.abs(cargo);
            int max = cargo > 0 ? PayloadModules.ROCKET_MAX_FRAMES : PayloadModules.ROCKET_MAX_SAILS;
            tooltip.add(Component.translatable("tooltip.ad_astra_dyson.rocket_cargo",
                    Component.translatable(cargo > 0
                            ? "item.ad_astra_dyson.orbital_frame_module" : "item.ad_astra_dyson.solar_sail_module"),
                    count, max).withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("tooltip.ad_astra_dyson.rocket_usage").withStyle(ChatFormatting.GRAY));
    }
}
