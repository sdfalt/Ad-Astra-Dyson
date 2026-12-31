package com.adastra.dyson.item;

import com.adastra.dyson.client.ClientProjectionHooks;
import com.adastra.dyson.client.ProjectionState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Opens the multiblock projection picker; ghosts follow the crosshair and show one layer at a time. */
public class ProjectionToolItem extends Item {
    public ProjectionToolItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            ProjectionState.setMode(ProjectionState.Mode.PROJECT);
            ClientProjectionHooks.openProjectionScreen();
        }
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }
}
