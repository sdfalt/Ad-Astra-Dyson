package com.adastra.dyson.item;

import com.adastra.dyson.client.ClientProjectionHooks;
import com.adastra.dyson.client.ProjectionState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Creative-only helper: projects the whole structure at once and places it on double confirm. */
public class CreativeStructurePlacerItem extends Item {
    public CreativeStructurePlacerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            ProjectionState.setMode(ProjectionState.Mode.PLACE);
            ClientProjectionHooks.openProjectionScreen();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }
}
