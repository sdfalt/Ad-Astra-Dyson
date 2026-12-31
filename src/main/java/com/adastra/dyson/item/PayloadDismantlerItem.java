package com.adastra.dyson.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Payload dismantler tool: right-click a payload module entity to break it back into all of its
 * raw materials (frame: 32 Special Steel Frames + 6 Cryo-Infused Energy Pipes; sail: 4 Lightweight
 * Sail Frames + 4 Solar Sail Membranes + 1 Sail Energy Core). It never yields a payload item, so
 * it cannot be used to bypass the launch vehicle.
 */
public class PayloadDismantlerItem extends Item {
    public PayloadDismantlerItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.ad_astra_dyson.payload_dismantler").withStyle(ChatFormatting.GRAY));
    }
}
