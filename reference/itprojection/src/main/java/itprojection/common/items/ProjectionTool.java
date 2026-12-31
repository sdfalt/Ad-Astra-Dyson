package itprojection.common.items;

import itprojection.client.ClientHooks;
import itprojection.client.ProjectionState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class ProjectionTool extends Item {
    public ProjectionTool() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            ProjectionState.setMode(ProjectionState.Mode.PROJECT);
            ClientHooks.openProjectionScreen();
        }
        return InteractionResultHolder.success(player.getItemInHand(hand));
    }
}
