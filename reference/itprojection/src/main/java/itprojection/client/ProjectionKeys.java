package itprojection.client;

import blusunrize.immersiveengineering.api.multiblocks.TemplateMultiblock;
import com.mojang.blaze3d.platform.InputConstants.Type;
import itprojection.ITProjection;
import itprojection.network.PlaceStructureMessage;
import itprojection.network.ProjectionNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent.Post;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;

@EventBusSubscriber(modid = ITProjection.MODID, value = Dist.CLIENT)
public final class ProjectionKeys {
    private static final String CATEGORY = "key.categories.itprojection";
    private static final long CONFIRM_WINDOW_MS = 5000L;
    public static final KeyMapping CONFIRM = new KeyMapping(
            "desc.itprojection.info.key.projection.confirm", Type.KEYSYM, 71, CATEGORY);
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
        TemplateMultiblock selected = ProjectionState.selected();
        if (origin == null || selected == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (armedAt != 0L && now - armedAt <= CONFIRM_WINDOW_MS) {
            armedAt = 0L;
            ProjectionNetwork.sendToServer(new PlaceStructureMessage(
                    selected.getUniqueName().toString(), origin, ProjectionRenderer.facing()));
            player.displayClientMessage(Component.translatable(
                    "desc.itprojection.info.projection.placed", ProjectionState.selectedName()), true);
        } else {
            armedAt = now;
            player.displayClientMessage(Component.translatable(
                    "desc.itprojection.info.projection.confirmPlace",
                    ProjectionState.selectedName(), CONFIRM.getTranslatedKeyMessage()), true);
        }
    }

    public static void disarm() {
        armedAt = 0L;
    }
}
