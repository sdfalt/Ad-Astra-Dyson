package com.adastra.dyson.client;

import com.adastra.dyson.multiblock.MultiblockBlueprint;
import com.adastra.dyson.multiblock.MultiblockType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Lists every registered multiblock structure so the player can pick one to project. */
public class ProjectionScreen extends Screen {
    private static final int ROW_HEIGHT = 20;
    private static final int ROW_WIDTH = 240;
    private static final int VISIBLE_ROWS = 9;
    private int scroll;

    public ProjectionScreen() {
        super(Component.translatable("message.ad_astra_dyson.projection.pick"));
    }

    @Override
    protected void init() {
        this.rebuild();
    }

    private void rebuild() {
        this.clearWidgets();
        MultiblockType[] all = MultiblockType.values();
        this.scroll = Math.max(0, Math.min(this.scroll, Math.max(0, all.length - VISIBLE_ROWS)));
        int left = (this.width - ROW_WIDTH) / 2;
        int top = 30;
        int last = Math.min(all.length, this.scroll + VISIBLE_ROWS);
        for (int i = this.scroll; i < last; i++) {
            MultiblockType type = all[i];
            boolean current = ProjectionState.selected() == type;
            String label = Component.translatable(MultiblockBlueprint.nameKey(type)).getString()
                    + " · " + type.sizeText() + (current ? " \u2714" : "");
            this.addRenderableWidget(Button.builder(Component.literal(label), b -> this.select(type))
                    .bounds(left, top + (i - this.scroll) * ROW_HEIGHT, ROW_WIDTH, 18).build());
        }
        this.addRenderableWidget(Button.builder(
                        Component.translatable("message.ad_astra_dyson.projection.clear"), b -> {
                            ProjectionState.clear();
                            ProjectionKeys.disarm();
                            this.onClose();
                        })
                .bounds(left, top + VISIBLE_ROWS * ROW_HEIGHT + 8, ROW_WIDTH, 18).build());
    }

    private void select(MultiblockType type) {
        ProjectionState.select(type);
        ProjectionKeys.disarm();
        this.onClose();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int max = Math.max(0, MultiblockType.values().length - VISIBLE_ROWS);
        int next = Math.max(0, Math.min(max, this.scroll - (int) Math.signum(scrollY)));
        if (next != this.scroll) {
            this.scroll = next;
            this.rebuild();
        }
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 14, 16777215);
        int total = MultiblockType.values().length;
        if (total > VISIBLE_ROWS) {
            graphics.drawCenteredString(this.font,
                    Component.translatable("message.ad_astra_dyson.projection.scroll",
                            this.scroll + 1, Math.min(total, this.scroll + VISIBLE_ROWS), total),
                    this.width / 2, this.height - 24, 10526880);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
