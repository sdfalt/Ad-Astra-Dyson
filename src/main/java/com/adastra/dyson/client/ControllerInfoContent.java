package com.adastra.dyson.client;

import com.adastra.dyson.Config;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.TurntableRouting;
import com.adastra.dyson.util.LaunchRules;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Text content of the launch pad / station receiver side information box, the payload slot
 * tooltip and the full-text tooltip of the status row. Extracted from {@link ControllerScreen}
 * so the screen only handles widgets, rendering order and input.
 */
final class ControllerInfoContent {
    /** Turntable world-derived status (output belts / legacy belts), re-scanned every 5 client ticks or on topology change. */
    private static long turntableWorldTick = Long.MIN_VALUE;
    private static long turntableWorldEpoch = Long.MIN_VALUE;
    private static int cachedTurntableOutputStatus = -1;
    private static boolean cachedTurntableLegacyBelts;

    private ControllerInfoContent() {
    }

    /** Side-panel lines of a maglev turntable, caching the client world scan (output / legacy belts). */
    static List<Component> turntablePanelLines(PackedData.View d, @Nullable Minecraft minecraft, BlockPos pos) {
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
                    && minecraft.level.getBlockEntity(pos) instanceof ControllerBlockEntity be
                    && be.type().kind == MultiblockType.Kind.TURNTABLE) {
                cachedTurntableOutputStatus = TurntableRouting.outputSideStatus(minecraft.level, be);
                cachedTurntableLegacyBelts = TurntableRouting.legacyBeltsOnControllerLayer(minecraft.level, be);
            }
        }
        int rotateCost = ControllerBlockEntity.rotateCost(1);
        boolean hasEnergy = d.get(GuiLayout.C_ENERGY) >= rotateCost;
        return turntableInfoLines(d, cachedTurntableOutputStatus, cachedTurntableLegacyBelts, hasEnergy, rotateCost);
    }

    /** Status line of the launch pad GUI when no countdown is running. */
    static Component launchPadStatusLine(int status, PackedData.View d) {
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

    /** Launch pad status line shown in the main panel (countdown while running, otherwise status). */
    static Component launchPadPanelLine(PackedData.View d) {
        int maxProgress = d.get(GuiLayout.C_MAX_PROGRESS);
        if (maxProgress > 1) {
            return Component.translatable("gui.ad_astra_dyson.launch_pad.countdown",
                    d.get(GuiLayout.C_PROGRESS), maxProgress);
        }
        return launchPadStatusLine(d.get(GuiLayout.C_AUX5), d);
    }

    /** Lines shown in the side information box next to the GUI. */
    static List<Component> infoPanelLines(MultiblockType.Kind kind, PackedData.View d, ItemStack payloadSlot) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.ad_astra_dyson.info_panel.channel", d.get(GuiLayout.C_CHANNEL)));
        if (kind == MultiblockType.Kind.LAUNCH_PAD) {
            lines.add(Component.translatable(LaunchRules.modeFullKey(d.get(GuiLayout.C_LAUNCH_MODE))));
            lines.add(launchPadPanelLine(d));
            if (d.get(GuiLayout.C_ANIM_TICKS) > 0) {
                lines.add(Component.translatable("gui.ad_astra_dyson.launch_pad.lifting"));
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
            int animTicks = d.get(GuiLayout.C_ANIM_TICKS);
            if (animTicks > 0) {
                lines.add(stationArrivalPhase(animTicks));
            }
            int queuedCargo = d.get(GuiLayout.C_INBOUND_CARGO);
            if (queuedCargo > 0) {
                lines.add(Component.translatable("gui.ad_astra_dyson.station.queue_cargo", queuedCargo));
            }
            int queuedFuel = d.get(GuiLayout.C_INBOUND_FUEL);
            if (queuedFuel > 0) {
                lines.add(Component.translatable("gui.ad_astra_dyson.station.queue_fuel",
                        GuiRenderHelper.exact(queuedFuel)));
            }
            lines.add(Component.translatable("gui.ad_astra_dyson.station.fuel_line",
                    GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3)),
                    GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3_CAP))));
            lines.add(Component.translatable("gui.ad_astra_dyson.station.payload_line",
                    payloadSlot.isEmpty() ? Component.translatable("gui.ad_astra_dyson.tooltip.empty")
                            : payloadSlot.getHoverName()));
        }
        return lines;
    }

    /** Current phase of the station receiver arrival animation (descent, unload dwell, return). */
    private static Component stationArrivalPhase(int arrivalTicks) {
        int elapsed = ControllerBlockEntity.ARRIVAL_ANIMATION_TICKS - arrivalTicks;
        if (elapsed < ControllerBlockEntity.ARRIVAL_DESCENT_TICKS) {
            return Component.translatable("gui.ad_astra_dyson.station.phase.descending");
        }
        if (elapsed < ControllerBlockEntity.ARRIVAL_DESCENT_TICKS + ControllerBlockEntity.ARRIVAL_LANDED_TICKS) {
            return Component.translatable("gui.ad_astra_dyson.station.phase.unloading");
        }
        return Component.translatable("gui.ad_astra_dyson.station.phase.returning");
    }

    /**
     * Side information box lines for a maglev turntable: current input/output sides, whether the
     * output side has a usable belt, a warning when old belts sit on the base layer instead of the
     * disc layer, and the turning energy cost / power state.
     */
    static List<Component> turntableInfoLines(PackedData.View d, int outputStatus, boolean legacyBelts,
                                              boolean hasEnergy, int rotateCost) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.ad_astra_dyson.turntable.line",
                Component.translatable("gui.ad_astra_dyson.turntable.side." + d.get(GuiLayout.C_AUX1)),
                Component.translatable("gui.ad_astra_dyson.turntable.side." + d.get(GuiLayout.C_AUX2))));
        if (outputStatus == 0) {
            lines.add(Component.translatable("gui.ad_astra_dyson.turntable.panel.output_ready")
                    .withStyle(style -> style.withColor(GuiRenderHelper.COLOR_GOOD)));
        } else if (outputStatus == 1) {
            lines.add(Component.translatable("gui.ad_astra_dyson.turntable.panel.output_inward")
                    .withStyle(style -> style.withColor(GuiRenderHelper.COLOR_WARN)));
        } else if (outputStatus == 2) {
            lines.add(Component.translatable("gui.ad_astra_dyson.turntable.panel.output_empty")
                    .withStyle(style -> style.withColor(GuiRenderHelper.COLOR_WARN)));
        }
        if (legacyBelts) {
            lines.add(Component.translatable("gui.ad_astra_dyson.turntable.panel.legacy_layer")
                    .withStyle(style -> style.withColor(GuiRenderHelper.COLOR_BAD)));
        }
        if (rotateCost > 0) {
            if (hasEnergy) {
                lines.add(Component.translatable("gui.ad_astra_dyson.turntable.panel.rotate_cost",
                                GuiRenderHelper.exact(rotateCost))
                        .withStyle(style -> style.withColor(GuiRenderHelper.COLOR_DIM)));
            } else {
                lines.add(Component.translatable("gui.ad_astra_dyson.turntable.panel.no_energy",
                                GuiRenderHelper.exact(rotateCost))
                        .withStyle(style -> style.withColor(GuiRenderHelper.COLOR_WARN)));
            }
        }
        return lines;
    }

    /** Payload slot details: launch vehicle cargo / fuel on the pad, or the payload slot hint. */
    static List<Component> payloadSlotTooltip(MultiblockType.Kind kind, PackedData.View d, ItemStack slotItem) {
        List<Component> lines = new ArrayList<>();
        if (!slotItem.isEmpty()) {
            lines.add(slotItem.getHoverName());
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

    /**
     * Full text of the status row when it may be clipped in the main panel (launch pad status /
     * countdown, fuel tower too hot), or null when there is nothing to expand.
     */
    @Nullable
    static Component statusRowTooltip(MultiblockType.Kind kind, PackedData.View d, boolean solarStation) {
        if (kind == MultiblockType.Kind.LAUNCH_PAD) {
            return launchPadPanelLine(d);
        }
        if (kind == MultiblockType.Kind.FUEL_TOWER && solarStation) {
            return Component.translatable("gui.ad_astra_dyson.fuel_tower.too_hot");
        }
        return null;
    }
}
