package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.compat.IntegrationContent;
import com.adastra.dyson.compat.RecipeViewerCompat;
import com.adastra.dyson.menu.ControllerMenu;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.network.ModNetwork;
import com.adastra.dyson.network.SetChannelPayload;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.util.LaunchRules;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.TurntableRouting;
import com.adastra.dyson.world.SolarStation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/** Status screen for the eleven multiblock controllers. */
public class ControllerScreen extends AbstractContainerScreen<ControllerMenu> {
    private static final int TEXT_WIDTH_FULL = 140;
    private static final int TEXT_WIDTH_TANKS = 86;

    /** How long a submitted channel waits for the server value to echo back before the box resyncs. */
    private static final long CHANNEL_SYNC_TIMEOUT_MS = 2000L;

    private final ResourceLocation texture;
    private final MultiblockType.Kind kind;
    @Nullable
    private EditBox channelBox;
    @Nullable
    private Button channelApply;
    @Nullable
    private Button launchModeButton;
    /** Channel sent to the server and not yet echoed back by the synced container data (-1 = none). */
    private int pendingChannel = -1;
    private long pendingChannelUntil;
    /** Turntable world-derived status (output belts / legacy belts), re-scanned every 5 client ticks. */
    private long turntableWorldTick = Long.MIN_VALUE;
    private long turntableWorldEpoch = Long.MIN_VALUE;
    private int cachedTurntableOutputStatus = -1;
    private boolean cachedTurntableLegacyBelts;

    public ControllerScreen(ControllerMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = GuiLayout.PANEL_W;
        this.imageHeight = GuiLayout.PANEL_H;
        this.inventoryLabelY = this.imageHeight - 94;
        this.kind = menu.type().kind;
        String suffix = kind == MultiblockType.Kind.FUEL_TOWER ? "_fuel_tower"
                : menu.hasPayloadSlot() ? "_payload" : "";
        this.texture = AdAstraDyson.id("textures/gui/controller" + suffix + ".png");
    }

    @Override
    protected void init() {
        super.init();
        if (kind == MultiblockType.Kind.TURNTABLE) {
            Component hint = Component.translatable("gui.ad_astra_dyson.turntable.hint");
            Button input = Button.builder(Component.translatable("gui.ad_astra_dyson.turntable.input_button"), b -> {
                        if (minecraft != null && minecraft.gameMode != null) {
                            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ControllerMenu.BUTTON_CYCLE_INPUT);
                        }
                    })
                    .bounds(leftPos + 26, topPos + 60, 69, 16)
                    .tooltip(Tooltip.create(hint))
                    .build();
            addRenderableWidget(input);
            Button output = Button.builder(Component.translatable("gui.ad_astra_dyson.turntable.output_button"), b -> {
                        if (minecraft != null && minecraft.gameMode != null) {
                            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, ControllerMenu.BUTTON_CYCLE_OUTPUT);
                        }
                    })
                    .bounds(leftPos + 99, topPos + 60, 69, 16)
                    .tooltip(Tooltip.create(hint))
                    .build();
            addRenderableWidget(output);
        }
        if (supportsChannel()) {
            PackedData.View d = PackedData.view(menu.data());
            GuiLayout.Rect box = GuiLayout.CONTROLLER_CHANNEL_BOX;
            channelBox = new EditBox(font, leftPos + box.x(), topPos + box.y(), box.w(), box.h(),
                    Component.translatable("gui.ad_astra_dyson.channel.label"));
            channelBox.setMaxLength(4);
            channelBox.setFilter(text -> text.isEmpty() || (text.length() <= 4
                    && text.chars().allMatch(c -> c >= '0' && c <= '9')
                    && Integer.parseInt(text) <= ControllerBlockEntity.CHANNEL_MAX));
            channelBox.setValue(Integer.toString(d.get(GuiLayout.C_CHANNEL)));
            addRenderableWidget(channelBox);
            GuiLayout.Rect btn = GuiLayout.CONTROLLER_CHANNEL_BUTTON;
            channelApply = Button.builder(Component.translatable("gui.ad_astra_dyson.channel.apply"), b -> applyChannel())
                    .bounds(leftPos + btn.x(), topPos + btn.y(), btn.w(), btn.h())
                    .tooltip(Tooltip.create(Component.translatable("gui.ad_astra_dyson.channel.tooltip")))
                    .build();
            addRenderableWidget(channelApply);
        }
        if (kind == MultiblockType.Kind.LAUNCH_PAD) {
            GuiLayout.Rect mode = GuiLayout.CONTROLLER_LAUNCH_MODE_BUTTON;
            launchModeButton = Button.builder(Component.empty(), b -> {
                        if (minecraft != null && minecraft.gameMode != null) {
                            minecraft.gameMode.handleInventoryButtonClick(menu.containerId,
                                    ControllerMenu.BUTTON_CYCLE_LAUNCH_MODE);
                        }
                    })
                    .bounds(leftPos + mode.x(), topPos + mode.y(), mode.w(), mode.h())
                    .tooltip(Tooltip.create(Component.translatable("gui.ad_astra_dyson.launch_pad.mode.tooltip")))
                    .build();
            addRenderableWidget(launchModeButton);
        }
    }

    /** True for the two controllers that take part in cargo launches (launch pad / station receiver). */
    private boolean supportsChannel() {
        return kind == MultiblockType.Kind.LAUNCH_PAD || kind == MultiblockType.Kind.STATION_RECEIVER;
    }

    /** Sends the typed channel to the server (clamped to 0..1000) and remembers it for the resync. */
    private void applyChannel() {
        if (channelBox == null) {
            return;
        }
        String text = channelBox.getValue().trim();
        int value = text.isEmpty() ? ControllerBlockEntity.CHANNEL_MIN : Integer.parseInt(text);
        value = Math.max(ControllerBlockEntity.CHANNEL_MIN, Math.min(ControllerBlockEntity.CHANNEL_MAX, value));
        channelBox.setValue(Integer.toString(value));
        channelBox.setFocused(false);
        pendingChannel = value;
        pendingChannelUntil = System.currentTimeMillis() + CHANNEL_SYNC_TIMEOUT_MS;
        ModNetwork.sendToServer(new SetChannelPayload(menu.pos(), value));
    }

    /**
     * Keeps the edit box showing the synced channel: while the player is typing nothing is touched,
     * and after an apply the typed value is kept until the server value echoes back (or times out).
     */
    private void syncChannelBox(int serverChannel) {
        if (channelBox == null) {
            return;
        }
        if (pendingChannel >= 0) {
            if (serverChannel == pendingChannel || System.currentTimeMillis() > pendingChannelUntil) {
                pendingChannel = -1;
            } else {
                return;
            }
        }
        if (!channelBox.isFocused()) {
            String current = Integer.toString(serverChannel);
            if (!channelBox.getValue().equals(current)) {
                channelBox.setValue(current);
            }
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (channelBox != null && channelBox.isFocused()
                && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)) {
            applyChannel();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private int textWidth() {
        return kind == MultiblockType.Kind.FUEL_TOWER ? TEXT_WIDTH_TANKS : TEXT_WIDTH_FULL;
    }

    private static int fuelFluidId(ModFluids.Entry entry) {
        return BuiltInRegistries.FLUID.getId(entry.source());
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        ControllerPanelRenderer.renderBg(panelContext(g));
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        ControllerPanelRenderer.renderLabels(panelContext(g));
    }

    private ControllerPanelRenderer.Context panelContext(GuiGraphics g) {
        boolean solarStation = minecraft != null && minecraft.level != null
                && SolarStation.isSolarStation(minecraft.level);
        return new ControllerPanelRenderer.Context(g, font, menu, kind, leftPos, topPos,
                GuiLayout.CONTROLLER_TEXT_X, textWidth(), titleLabelX, titleLabelY, inventoryLabelX, inventoryLabelY,
                title, playerInventoryTitle, solarStation, texture, imageWidth, imageHeight);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        if (channelBox != null) {
            PackedData.View d = PackedData.view(menu.data());
            boolean formed = d.get(GuiLayout.C_FORMED) != 0;
            channelBox.visible = formed;
            channelBox.active = formed;
            if (!formed && channelBox.isFocused()) {
                channelBox.setFocused(false);
            }
            if (channelApply != null) {
                channelApply.visible = formed;
                channelApply.active = formed;
            }
            if (launchModeButton != null) {
                launchModeButton.visible = formed;
                launchModeButton.active = formed;
                launchModeButton.setMessage(Component.translatable(
                        LaunchRules.modeLabelKey(d.get(GuiLayout.C_LAUNCH_MODE))));
            }
            syncChannelBox(d.get(GuiLayout.C_CHANNEL));
        }
        super.render(g, mouseX, mouseY, partialTick);
        renderInfoPanel(g);
        renderBarTooltips(g, mouseX, mouseY);
        this.renderTooltip(g, mouseX, mouseY);
    }

    /** Lines shown in the side information box next to the GUI. */
    private List<Component> infoPanelLines(PackedData.View d) {
        if (kind == MultiblockType.Kind.TURNTABLE) {
            long gameTime = minecraft != null && minecraft.level != null ? minecraft.level.getGameTime() : Long.MIN_VALUE;
            long epoch = minecraft != null && minecraft.level != null
                    ? PayloadRouting.routeEpoch(minecraft.level) : PayloadRouting.routeEpoch();
            if (gameTime != Long.MIN_VALUE && (turntableWorldTick == Long.MIN_VALUE || gameTime < turntableWorldTick
                    || gameTime - turntableWorldTick >= 5 || epoch != turntableWorldEpoch)) {
                turntableWorldTick = gameTime;
                turntableWorldEpoch = epoch;
                cachedTurntableOutputStatus = -1;
                cachedTurntableLegacyBelts = false;
                if (minecraft != null && minecraft.level != null
                        && minecraft.level.getBlockEntity(menu.pos()) instanceof ControllerBlockEntity be
                        && be.type().kind == MultiblockType.Kind.TURNTABLE) {
                    cachedTurntableOutputStatus = TurntableRouting.outputSideStatus(minecraft.level, be);
                    cachedTurntableLegacyBelts = TurntableRouting.legacyBeltsOnControllerLayer(minecraft.level, be);
                }
            }
            int rotateCost = ControllerBlockEntity.rotateCost(1);
            boolean hasEnergy = d.get(GuiLayout.C_ENERGY) >= rotateCost;
            return ControllerInfoContent.turntableInfoLines(d, cachedTurntableOutputStatus, cachedTurntableLegacyBelts,
                    hasEnergy, rotateCost);
        }
        return ControllerInfoContent.infoPanelLines(kind, d, menu.getSlot(0).getItem());
    }

    /**
     * Screen-space bounds of the side information box, or null for controllers without one. Also
     * reported to JEI as a GUI exclusion area so its ingredient panel moves aside instead of
     * overlapping the box.
     */
    @Nullable
    public Rect2i infoPanelArea() {
        if ((!supportsChannel() && kind != MultiblockType.Kind.TURNTABLE) || font == null) {
            return null;
        }
        PackedData.View d = PackedData.view(menu.data());
        int height = ControllerInfoPanel.measure(font, infoPanelLines(d));
        int panelX = GuiLayout.infoPanelX(leftPos, imageWidth, this.width);
        int panelY = GuiLayout.infoPanelY(topPos, height, this.height);
        return new Rect2i(panelX, panelY, ControllerInfoPanel.WIDTH, height);
    }

    /** Draws the small side information box next to the GUI for the launch pad / station receiver. */
    private void renderInfoPanel(GuiGraphics g) {
        Rect2i area = infoPanelArea();
        if (area == null) {
            return;
        }
        ControllerInfoPanel.render(g, font, area.getX(), area.getY(), infoPanelLines(PackedData.view(menu.data())));
    }

    /** Payload slot details: launch vehicle cargo / fuel on the pad, or the payload slot hint. */
    private List<Component> payloadSlotTooltip() {
        return ControllerInfoContent.payloadSlotTooltip(kind, PackedData.view(menu.data()), menu.getSlot(0).getItem());
    }

    @Override
    protected void renderTooltip(GuiGraphics g, int mouseX, int mouseY) {
        if (menu.hasPayloadSlot() && menu.getCarried().isEmpty()) {
            int mx = mouseX - leftPos;
            int my = mouseY - topPos;
            if (GuiLayout.CONTROLLER_PAYLOAD_SLOT.isInside(mx, my)) {
                List<Component> lines = payloadSlotTooltip();
                if (!lines.isEmpty()) {
                    GuiRenderHelper.tooltip(g, lines, mouseX, mouseY);
                    return;
                }
            }
        }
        super.renderTooltip(g, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && minecraft != null && !IntegrationContent.structureProcesses(menu.type()).isEmpty()) {
            GuiLayout.Rect progress = GuiLayout.CONTROLLER_PROGRESS;
            int mx = (int) Math.floor(mouseX - leftPos);
            int my = (int) Math.floor(mouseY - topPos);
            if (mx >= progress.x() && mx < progress.x() + progress.w()
                    && my >= progress.y() - 2 && my < progress.y() + progress.h() + 2) {
                // Jump straight to JEI's recipe screen for this structure's recipes.
                if (RecipeViewerCompat.openStructureRecipes(menu.type())) {
                    return true;
                }
                return false;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void renderBarTooltips(GuiGraphics g, int mouseX, int mouseY) {
        boolean solarStation = minecraft != null && minecraft.level != null
                && SolarStation.isSolarStation(minecraft.level);
        ControllerTooltips.render(g, font, menu, kind, leftPos, topPos, textWidth(), solarStation, mouseX, mouseY);
    }

}
