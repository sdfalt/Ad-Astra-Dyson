package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.Config;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.compat.IntegrationContent;
import com.adastra.dyson.compat.jei.JeiCompat;
import com.adastra.dyson.menu.ControllerMenu;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.network.ModNetwork;
import com.adastra.dyson.network.SetChannelPayload;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.world.DysonRingData;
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
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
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
        g.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        PackedData.View d = PackedData.view(menu.data());
        GuiLayout.Rect energy = GuiLayout.CONTROLLER_ENERGY;
        GuiRenderHelper.drawEnergy(g, leftPos + energy.x(), topPos + energy.y(), energy.w(), energy.h(),
                d.get(GuiLayout.C_ENERGY), d.get(GuiLayout.C_MAX_ENERGY));
        GuiLayout.Rect progress = GuiLayout.CONTROLLER_PROGRESS;
        if (kind == MultiblockType.Kind.TURNTABLE) {
            // The turntable has no crafting progress; show the current output-side rotation instead.
            GuiRenderHelper.drawProgress(g, leftPos + progress.x(), topPos + progress.y(), progress.w(), progress.h(),
                    d.get(GuiLayout.C_AUX3), 360);
        } else {
            if (kind == MultiblockType.Kind.LAUNCH_MATRIX || kind == MultiblockType.Kind.STATION_RECEIVER) {
                // No crafting progress: reuse the bar for the rocket fuel buffer (launch matrix) or
                // the cargo fuel tank (station receiving module).
                GuiRenderHelper.drawBar(g, leftPos + progress.x(), topPos + progress.y(), progress.w(), progress.h(),
                        d.get(GuiLayout.C_TANK3), d.get(GuiLayout.C_TANK3_CAP), 0xFFC25A16, 0xFFFFC070);
            } else {
                GuiRenderHelper.drawProgress(g, leftPos + progress.x(), topPos + progress.y(), progress.w(), progress.h(),
                        d.get(GuiLayout.C_PROGRESS), d.get(GuiLayout.C_MAX_PROGRESS));
            }
        }
        if (kind == MultiblockType.Kind.FUEL_TOWER) {
            GuiLayout.Rect[] tanks = GuiLayout.CONTROLLER_FUEL_TANKS;
            GuiRenderHelper.drawFluid(g, leftPos + tanks[0].x(), topPos + tanks[0].y(), tanks[0].w(), tanks[0].h(),
                    fuelFluidId(ModFluids.LIQUID_HYDROGEN), d.get(GuiLayout.C_TANK1), d.get(GuiLayout.C_TANK1_CAP));
            GuiRenderHelper.drawFluid(g, leftPos + tanks[1].x(), topPos + tanks[1].y(), tanks[1].w(), tanks[1].h(),
                    fuelFluidId(ModFluids.LIQUID_OXYGEN), d.get(GuiLayout.C_TANK2), d.get(GuiLayout.C_TANK2_CAP));
            GuiRenderHelper.drawFluid(g, leftPos + tanks[2].x(), topPos + tanks[2].y(), tanks[2].w(), tanks[2].h(),
                    fuelFluidId(ModFluids.ROCKET_FUEL), d.get(GuiLayout.C_TANK3), d.get(GuiLayout.C_TANK3_CAP));
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, GuiRenderHelper.COLOR_TITLE, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiRenderHelper.COLOR_LABEL, false);

        PackedData.View d = PackedData.view(menu.data());
        int x = GuiLayout.CONTROLLER_TEXT_X;
        int width = textWidth();
        boolean formed = d.get(GuiLayout.C_FORMED) != 0;

        g.drawString(font, Component.translatable(formed ? "gui.ad_astra_dyson.status.formed"
                        : "gui.ad_astra_dyson.status.unformed"), x, GuiLayout.CONTROLLER_LINE_STATUS_Y,
                formed ? GuiRenderHelper.COLOR_GOOD : GuiRenderHelper.COLOR_BAD, false);

        g.drawString(font, Component.translatable("gui.ad_astra_dyson.line.energy",
                        GuiRenderHelper.shortNumber(d.get(GuiLayout.C_ENERGY)),
                        GuiRenderHelper.shortNumber(d.get(GuiLayout.C_MAX_ENERGY))),
                x, GuiLayout.CONTROLLER_LINE_ENERGY_Y, GuiRenderHelper.COLOR_TEXT, false);

        if (kind == MultiblockType.Kind.LAUNCH_MATRIX) {
            Component fuelLine = Config.RING_FRAME_LAUNCH_FUEL.get() <= 0
                    ? Component.translatable("gui.ad_astra_dyson.launch.fuel_disabled")
                    : Component.translatable("gui.ad_astra_dyson.launch.fuel_line",
                    GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3)), GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3_CAP)));
            g.drawString(font, fuelLine, x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y, GuiRenderHelper.COLOR_TEXT, false);
        } else if (kind == MultiblockType.Kind.LAUNCH_PAD) {
            int maxProgress = d.get(GuiLayout.C_MAX_PROGRESS);
            if (maxProgress > 1) {
                g.drawString(font, Component.translatable("gui.ad_astra_dyson.launch_pad.countdown",
                        d.get(GuiLayout.C_PROGRESS), maxProgress), x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y,
                        GuiRenderHelper.COLOR_TEXT, false);
            } else {
                int status = d.get(GuiLayout.C_AUX5);
                int color = status == 1 ? GuiRenderHelper.COLOR_GOOD
                        : (status == 0 || status == 2 ? GuiRenderHelper.COLOR_DIM : GuiRenderHelper.COLOR_WARN);
                // The side info panel shows the full status; the panel line is clipped to its width.
                g.drawString(font, font.plainSubstrByWidth(launchPadStatusLine(status, d).getString(), width),
                        x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y, color, false);
            }
        } else if (kind == MultiblockType.Kind.LASER_RECEIVER || kind == MultiblockType.Kind.ADVANCED_LASER_RECEIVER) {
            int efficiency = d.get(GuiLayout.C_AUX1);
            if (efficiency <= 0) {
                g.drawString(font, Component.translatable("gui.ad_astra_dyson.line.idle"), x,
                        GuiLayout.CONTROLLER_LINE_PROGRESS_Y, GuiRenderHelper.COLOR_DIM, false);
            } else {
                // Multiply in long: 200,000,000 * 100 overflows int and would show a negative rate.
                long capByEfficiency = (long) ControllerBlockEntity.receiverMaxOutput(kind) * efficiency / 100L;
                int rate = (int) Math.min(capByEfficiency, d.get(GuiLayout.C_AUX2));
                g.drawString(font, Component.translatable("gui.ad_astra_dyson.laser.generating",
                        GuiRenderHelper.exact(rate)), x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y,
                        GuiRenderHelper.COLOR_GOOD, false);
            }
        } else if (kind == MultiblockType.Kind.STATION_RECEIVER) {
            int fuel = d.get(GuiLayout.C_TANK3);
            g.drawString(font, Component.translatable("gui.ad_astra_dyson.station.fuel_line",
                            GuiRenderHelper.exact(fuel), GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3_CAP))),
                    x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y,
                    fuel > 0 ? GuiRenderHelper.COLOR_TEXT : GuiRenderHelper.COLOR_DIM, false);
        } else if (kind == MultiblockType.Kind.FUEL_TOWER && minecraft != null && minecraft.level != null
                && SolarStation.isSolarStation(minecraft.level)) {
            // The fuel tower cannot run in the solar station: too hot to produce.
            g.drawString(font, Component.translatable("gui.ad_astra_dyson.fuel_tower.too_hot"), x,
                    GuiLayout.CONTROLLER_LINE_PROGRESS_Y, GuiRenderHelper.COLOR_WARN, false);
        } else if (kind != MultiblockType.Kind.TURNTABLE) {
            int maxProgress = d.get(GuiLayout.C_MAX_PROGRESS);
            Component progressLine = maxProgress > 1
                    ? Component.translatable("gui.ad_astra_dyson.line.progress", d.get(GuiLayout.C_PROGRESS), maxProgress)
                    : Component.translatable("gui.ad_astra_dyson.line.idle");
            g.drawString(font, progressLine, x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y,
                    maxProgress > 1 ? GuiRenderHelper.COLOR_TEXT : GuiRenderHelper.COLOR_DIM, false);
        }

        int y = kind == MultiblockType.Kind.TURNTABLE ? 41 : GuiLayout.CONTROLLER_LINE_EXTRA_Y;
        Component reason = ClientPayloadHandler.controllerStatus(menu.pos());
        if (!formed && kind != MultiblockType.Kind.TURNTABLE) {
            if (!reason.getString().isEmpty()) {
                g.drawString(font, font.plainSubstrByWidth(reason.getString(), width), x, y,
                        GuiRenderHelper.COLOR_WARN, false);
            }
            return;
        }
        if (supportsChannel()) {
            // The channel row (edit box + apply button) sits here; the payload/rocket details moved
            // to the payload slot tooltip so they stay visible without crowding the row.
            g.drawString(font, Component.translatable("gui.ad_astra_dyson.channel.label"),
                    GuiLayout.CONTROLLER_CHANNEL_LABEL_X, GuiLayout.CONTROLLER_CHANNEL_LABEL_Y,
                    GuiRenderHelper.COLOR_LABEL, false);
            return;
        }
        switch (kind) {
            case LASER_RECEIVER, ADVANCED_LASER_RECEIVER -> g.drawString(font,
                    Component.translatable("gui.ad_astra_dyson.laser.line",
                            d.get(GuiLayout.C_AUX1), d.get(GuiLayout.C_AUX2)), x, y, GuiRenderHelper.COLOR_GOOD, false);
            case LAUNCH_MATRIX -> {
                if (minecraft != null && minecraft.level != null && !SolarStation.isSolarStation(minecraft.level)) {
                    // The launch matrix only fires at the sun from the solar station dimension.
                    g.drawString(font, Component.translatable("gui.ad_astra_dyson.launch_matrix.wrong_dimension"),
                            x, y, GuiRenderHelper.COLOR_WARN, false);
                    break;
                }
                int ring = d.get(GuiLayout.C_AUX1);
                Component line = ring >= DysonRingData.STAGES
                        ? Component.translatable("gui.ad_astra_dyson.ring.complete", d.get(GuiLayout.C_AUX6))
                        : Component.translatable("gui.ad_astra_dyson.ring.line", ring + 1, DysonRingData.STAGES,
                        d.get(GuiLayout.C_AUX2), d.get(GuiLayout.C_AUX3),
                        d.get(GuiLayout.C_AUX4), d.get(GuiLayout.C_AUX5));
                g.drawString(font, line, x, y, ring >= DysonRingData.STAGES
                        ? GuiRenderHelper.COLOR_GOOD : GuiRenderHelper.COLOR_TEXT, false);
            }
            case FUEL_TOWER -> g.drawString(font, Component.translatable("gui.ad_astra_dyson.fuel_tower.hint"),
                    x, y, GuiRenderHelper.COLOR_DIM, false);
            case TURNTABLE -> g.drawString(font, Component.translatable("gui.ad_astra_dyson.turntable.line",
                    Component.translatable("gui.ad_astra_dyson.turntable.side." + d.get(GuiLayout.C_AUX1)),
                    Component.translatable("gui.ad_astra_dyson.turntable.side." + d.get(GuiLayout.C_AUX2))),
                    x, y, GuiRenderHelper.COLOR_DIM, false);
            default -> {
            }
        }
    }

    /** Status line of the launch pad GUI when no countdown is running. */
    private static Component launchPadStatusLine(int status, PackedData.View d) {
        return switch (status) {
            case 1 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.ready");
            case 2 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.no_cargo");
            case 3 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.wrong_dimension");
            case 4 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.no_station");
            case 5 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.no_fuel",
                    GuiRenderHelper.shortNumber(d.get(GuiLayout.C_AUX2)),
                    GuiRenderHelper.shortNumber(d.get(GuiLayout.C_AUX4)));
            case 6 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.no_receiver");
            case 7 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.no_receiver_channel",
                    d.get(GuiLayout.C_CHANNEL));
            case 8 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.receiver_fuel_full");
            case 9 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.wait_payload_full");
            case 10 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.wait_fuel_full");
            case 11 -> Component.translatable("gui.ad_astra_dyson.launch_pad.status.wait_both_full");
            default -> Component.translatable("gui.ad_astra_dyson.line.idle");
        };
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
                        ControllerBlockEntity.launchModeKey(d.get(GuiLayout.C_LAUNCH_MODE))));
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
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.ad_astra_dyson.info_panel.channel", d.get(GuiLayout.C_CHANNEL)));
        if (kind == MultiblockType.Kind.LAUNCH_PAD) {
            lines.add(Component.translatable(ControllerBlockEntity.launchModeFullKey(d.get(GuiLayout.C_LAUNCH_MODE))));
            int maxProgress = d.get(GuiLayout.C_MAX_PROGRESS);
            if (maxProgress > 1) {
                lines.add(Component.translatable("gui.ad_astra_dyson.launch_pad.countdown",
                        d.get(GuiLayout.C_PROGRESS), maxProgress));
            } else {
                lines.add(launchPadStatusLine(d.get(GuiLayout.C_AUX5), d));
            }
            if (d.get(GuiLayout.C_AUX1) == 0) {
                lines.add(Component.translatable("gui.ad_astra_dyson.launch_pad.empty"));
            } else {
                lines.add(Component.translatable("gui.ad_astra_dyson.launch_pad.propellant_line",
                        GuiRenderHelper.exact(d.get(GuiLayout.C_AUX2)),
                        GuiRenderHelper.exact(Config.ROCKET_FUEL_CAPACITY.get())));
                lines.add(Component.translatable("gui.ad_astra_dyson.launch_pad.cargo_fuel_line",
                        GuiRenderHelper.exact(d.get(GuiLayout.C_AUX6)),
                        GuiRenderHelper.exact(Config.ROCKET_CARGO_FUEL_CAPACITY.get())));
            }
        } else {
            lines.add(Component.translatable("gui.ad_astra_dyson.station.fuel_line",
                    GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3)),
                    GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3_CAP))));
            ItemStack payload = menu.getSlot(0).getItem();
            lines.add(Component.translatable("gui.ad_astra_dyson.station.payload_line",
                    payload.isEmpty() ? Component.translatable("gui.ad_astra_dyson.tooltip.empty")
                            : payload.getHoverName()));
        }
        return lines;
    }

    /**
     * Screen-space bounds of the side information box, or null for controllers without one. Also
     * reported to JEI as a GUI exclusion area so its ingredient panel moves aside instead of
     * overlapping the box.
     */
    @Nullable
    public Rect2i infoPanelArea() {
        if (!supportsChannel() || font == null) {
            return null;
        }
        PackedData.View d = PackedData.view(menu.data());
        int height = ControllerInfoPanel.measure(font, infoPanelLines(d));
        int panelX = leftPos + imageWidth + GuiLayout.INFO_PANEL_GAP;
        if (panelX + ControllerInfoPanel.WIDTH > this.width - 2) {
            panelX = leftPos - GuiLayout.INFO_PANEL_GAP - ControllerInfoPanel.WIDTH;
        }
        return new Rect2i(panelX, topPos, ControllerInfoPanel.WIDTH, height);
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
        PackedData.View d = PackedData.view(menu.data());
        List<Component> lines = new ArrayList<>();
        if (!menu.getSlot(0).getItem().isEmpty()) {
            lines.add(menu.getSlot(0).getItem().getHoverName());
        }
        if (kind == MultiblockType.Kind.LAUNCH_PAD) {
            int hasRocket = d.get(GuiLayout.C_AUX1);
            if (hasRocket == 0) {
                lines.add(Component.translatable("gui.ad_astra_dyson.launch_pad.empty"));
            } else {
                int cargo = d.get(GuiLayout.C_AUX3);
                Component cargoText = cargo == 0
                        ? Component.translatable("gui.ad_astra_dyson.launch_pad.cargo_empty")
                        : cargo > 0
                        ? Component.translatable("gui.ad_astra_dyson.launch_pad.cargo_frame", cargo)
                        : Component.translatable("gui.ad_astra_dyson.launch_pad.cargo_sail", -cargo);
                lines.add(Component.translatable("gui.ad_astra_dyson.launch_pad.rocket_line",
                        cargoText, GuiRenderHelper.exact(d.get(GuiLayout.C_AUX2)),
                        GuiRenderHelper.exact(Config.ROCKET_FUEL_CAPACITY.get())));
            }
            lines.add(Component.translatable("gui.ad_astra_dyson.launch_pad.cargo_fuel_line",
                    GuiRenderHelper.exact(d.get(GuiLayout.C_AUX6)),
                    GuiRenderHelper.exact(Config.ROCKET_CARGO_FUEL_CAPACITY.get())));
            lines.add(Component.translatable("gui.ad_astra_dyson.launch_pad.slot_hint"));
        } else if (kind == MultiblockType.Kind.STATION_RECEIVER) {
            lines.add(Component.translatable("gui.ad_astra_dyson.station.fuel_line",
                    GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3)),
                    GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3_CAP))));
            lines.add(Component.translatable("gui.ad_astra_dyson.payload.hint"));
        }
        return lines;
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
                if (ModList.get().isLoaded("jei") && JeiCompat.openStructureRecipes(menu.type())) {
                    return true;
                }
                return false;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void renderBarTooltips(GuiGraphics g, int mouseX, int mouseY) {
        if (!menu.getCarried().isEmpty()) {
            return;
        }
        int mx = mouseX - leftPos;
        int my = mouseY - topPos;
        PackedData.View d = PackedData.view(menu.data());
        GuiLayout.Rect energy = GuiLayout.CONTROLLER_ENERGY;
        if (energy.isInside(mx, my)) {
            GuiRenderHelper.tooltip(g, List.of(Component.translatable("gui.ad_astra_dyson.tooltip.energy",
                    GuiRenderHelper.exact(d.get(GuiLayout.C_ENERGY)),
                    GuiRenderHelper.exact(d.get(GuiLayout.C_MAX_ENERGY)))), mouseX, mouseY);
            return;
        }
        GuiLayout.Rect progress = GuiLayout.CONTROLLER_PROGRESS;
        if (progress.isInside(mx, my)) {
            if (kind == MultiblockType.Kind.LAUNCH_MATRIX || kind == MultiblockType.Kind.STATION_RECEIVER) {
                GuiRenderHelper.tooltip(g, List.of(Component.translatable("gui.ad_astra_dyson.tooltip.fluid",
                        GuiRenderHelper.fluidName(fuelFluidId(ModFluids.ROCKET_FUEL)),
                        GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3)),
                        GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3_CAP)))), mouseX, mouseY);
                return;
            }
            if (kind == MultiblockType.Kind.LAUNCH_PAD) {
                int maxProgress = d.get(GuiLayout.C_MAX_PROGRESS);
                if (maxProgress > 1) {
                    GuiRenderHelper.tooltip(g, List.of(Component.translatable("gui.ad_astra_dyson.launch_pad.countdown",
                            d.get(GuiLayout.C_PROGRESS), maxProgress)), mouseX, mouseY);
                }
                return;
            }
            List<Component> lines = new ArrayList<>(GuiRenderHelper.progressLines(
                    d.get(GuiLayout.C_PROGRESS), d.get(GuiLayout.C_MAX_PROGRESS)));
            if (!IntegrationContent.structureProcesses(menu.type()).isEmpty() && ModList.get().isLoaded("jei")) {
                lines.add(Component.translatable("gui.ad_astra_dyson.structure_recipes.hint"));
            }
            GuiRenderHelper.tooltip(g, lines, mouseX, mouseY);
            return;
        }
        if (kind == MultiblockType.Kind.FUEL_TOWER) {
            GuiLayout.Rect[] tanks = GuiLayout.CONTROLLER_FUEL_TANKS;
            ModFluids.Entry[] entries = {ModFluids.LIQUID_HYDROGEN, ModFluids.LIQUID_OXYGEN, ModFluids.ROCKET_FUEL};
            for (int i = 0; i < tanks.length; i++) {
                if (tanks[i].isInside(mx, my)) {
                    int amount = d.get(i == 0 ? GuiLayout.C_TANK1 : i == 1 ? GuiLayout.C_TANK2 : GuiLayout.C_TANK3);
                    int cap = d.get(i == 0 ? GuiLayout.C_TANK1_CAP : i == 1 ? GuiLayout.C_TANK2_CAP : GuiLayout.C_TANK3_CAP);
                    GuiRenderHelper.tooltip(g, List.of(Component.translatable("gui.ad_astra_dyson.tooltip.fluid",
                            GuiRenderHelper.fluidName(fuelFluidId(entries[i])),
                            GuiRenderHelper.exact(amount), GuiRenderHelper.exact(cap))), mouseX, mouseY);
                    return;
                }
            }
        }
        // Hovering the status block while unformed shows the complete validation reason.
        if (d.get(GuiLayout.C_FORMED) == 0) {
            Component reason = ClientPayloadHandler.controllerStatus(menu.pos());
            if (!reason.getString().isEmpty() && mx >= GuiLayout.CONTROLLER_TEXT_X
                    && mx < GuiLayout.CONTROLLER_TEXT_X + textWidth()
                    && my >= GuiLayout.CONTROLLER_LINE_STATUS_Y && my < GuiLayout.CONTROLLER_LINE_STATUS_Y + 9) {
                g.renderTooltip(font, font.split(reason, 180), mouseX, mouseY);
            }
        }
    }
}
