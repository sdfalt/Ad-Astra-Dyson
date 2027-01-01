package com.adastra.dyson.client;

import com.adastra.dyson.Config;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.menu.ControllerMenu;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.world.DysonRingData;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * Background bars/tanks and per-kind text labels of the controller screen, split out of
 * {@link ControllerScreen} so the screen only handles widgets, side panel, tooltips and input.
 */
final class ControllerPanelRenderer {
    private ControllerPanelRenderer() {
    }

    record Context(GuiGraphics g, Font font, ControllerMenu menu, MultiblockType.Kind kind, int leftPos, int topPos,
                   int textX, int textWidth, int titleX, int titleY, int invLabelX, int invLabelY,
                   Component title, Component playerInventoryTitle, boolean solarStation,
                   ResourceLocation texture, int imageWidth, int imageHeight) {
    }

    private static boolean supportsChannel(MultiblockType.Kind kind) {
        return kind == MultiblockType.Kind.LAUNCH_PAD || kind == MultiblockType.Kind.STATION_RECEIVER;
    }

    private static int fuelFluidId(ModFluids.Entry entry) {
        return BuiltInRegistries.FLUID.getId(entry.source());
    }

static void renderBg(Context ctx) {
    GuiGraphics g = ctx.g();
    g.blit(ctx.texture(), ctx.leftPos(), ctx.topPos(), 0, 0, ctx.imageWidth(), ctx.imageHeight());
    PackedData.View d = PackedData.view(ctx.menu().data());
    GuiLayout.Rect energy = GuiLayout.CONTROLLER_ENERGY;
    GuiRenderHelper.drawEnergy(g, ctx.leftPos() + energy.x(), ctx.topPos() + energy.y(), energy.w(), energy.h(),
            d.get(GuiLayout.C_ENERGY), d.get(GuiLayout.C_MAX_ENERGY));
    GuiLayout.Rect progress = GuiLayout.CONTROLLER_PROGRESS;
    if (ctx.kind() == MultiblockType.Kind.TURNTABLE) {
        // The turntable has no crafting progress; show the current output-side rotation instead.
        GuiRenderHelper.drawProgress(g, ctx.leftPos() + progress.x(), ctx.topPos() + progress.y(), progress.w(), progress.h(),
                d.get(GuiLayout.C_AUX3), 360);
    } else {
        if (ctx.kind() == MultiblockType.Kind.LAUNCH_MATRIX || ctx.kind() == MultiblockType.Kind.STATION_RECEIVER) {
            // No crafting progress: reuse the bar for the rocket fuel buffer (launch matrix) or
            // the cargo fuel tank (station receiving module).
            GuiRenderHelper.drawBar(g, ctx.leftPos() + progress.x(), ctx.topPos() + progress.y(), progress.w(), progress.h(),
                    d.get(GuiLayout.C_TANK3), d.get(GuiLayout.C_TANK3_CAP), 0xFFC25A16, 0xFFFFC070);
        } else {
            GuiRenderHelper.drawProgress(g, ctx.leftPos() + progress.x(), ctx.topPos() + progress.y(), progress.w(), progress.h(),
                    d.get(GuiLayout.C_PROGRESS), d.get(GuiLayout.C_MAX_PROGRESS));
        }
    }
    if (ctx.kind() == MultiblockType.Kind.FUEL_TOWER) {
        GuiLayout.Rect[] tanks = GuiLayout.CONTROLLER_FUEL_TANKS;
        GuiRenderHelper.drawFluid(g, ctx.leftPos() + tanks[0].x(), ctx.topPos() + tanks[0].y(), tanks[0].w(), tanks[0].h(),
                fuelFluidId(ModFluids.LIQUID_HYDROGEN), d.get(GuiLayout.C_TANK1), d.get(GuiLayout.C_TANK1_CAP));
        GuiRenderHelper.drawFluid(g, ctx.leftPos() + tanks[1].x(), ctx.topPos() + tanks[1].y(), tanks[1].w(), tanks[1].h(),
                fuelFluidId(ModFluids.LIQUID_OXYGEN), d.get(GuiLayout.C_TANK2), d.get(GuiLayout.C_TANK2_CAP));
        GuiRenderHelper.drawFluid(g, ctx.leftPos() + tanks[2].x(), ctx.topPos() + tanks[2].y(), tanks[2].w(), tanks[2].h(),
                fuelFluidId(ModFluids.ROCKET_FUEL), d.get(GuiLayout.C_TANK3), d.get(GuiLayout.C_TANK3_CAP));
    }
}

static void renderLabels(Context ctx) {
    GuiGraphics g = ctx.g();
    Font font = ctx.font();
    g.drawString(ctx.font(), ctx.title(), ctx.titleX(), ctx.titleY(), GuiRenderHelper.COLOR_TITLE, false);
    g.drawString(ctx.font(), ctx.playerInventoryTitle(), ctx.invLabelX(), ctx.invLabelY(), GuiRenderHelper.COLOR_LABEL, false);

    PackedData.View d = PackedData.view(ctx.menu().data());
    int x = ctx.textX();
    int width = ctx.textWidth();
    boolean formed = d.get(GuiLayout.C_FORMED) != 0;

    g.drawString(ctx.font(), Component.translatable(formed ? "gui.ad_astra_dyson.status.formed"
                    : "gui.ad_astra_dyson.status.unformed"), x, GuiLayout.CONTROLLER_LINE_STATUS_Y,
            formed ? GuiRenderHelper.COLOR_GOOD : GuiRenderHelper.COLOR_BAD, false);

    g.drawString(ctx.font(), Component.translatable("gui.ad_astra_dyson.line.energy",
                    GuiRenderHelper.shortNumber(d.get(GuiLayout.C_ENERGY)),
                    GuiRenderHelper.shortNumber(d.get(GuiLayout.C_MAX_ENERGY))),
            x, GuiLayout.CONTROLLER_LINE_ENERGY_Y, GuiRenderHelper.COLOR_TEXT, false);

    if (ctx.kind() == MultiblockType.Kind.LAUNCH_MATRIX) {
        Component fuelLine = Config.RING_FRAME_LAUNCH_FUEL.get() <= 0
                ? Component.translatable("gui.ad_astra_dyson.launch.fuel_disabled")
                : Component.translatable("gui.ad_astra_dyson.launch.fuel_line",
                GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3)), GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3_CAP)));
        g.drawString(ctx.font(), fuelLine, x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y, GuiRenderHelper.COLOR_TEXT, false);
    } else if (ctx.kind() == MultiblockType.Kind.LAUNCH_PAD) {
        int maxProgress = d.get(GuiLayout.C_MAX_PROGRESS);
        if (maxProgress > 1) {
            g.drawString(ctx.font(), Component.translatable("gui.ad_astra_dyson.launch_pad.countdown",
                    d.get(GuiLayout.C_PROGRESS), maxProgress), x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y,
                    GuiRenderHelper.COLOR_TEXT, false);
        } else {
            int status = d.get(GuiLayout.C_AUX5);
            int color = status == 1 ? GuiRenderHelper.COLOR_GOOD
                    : (status == 0 || status == 2 ? GuiRenderHelper.COLOR_DIM : GuiRenderHelper.COLOR_WARN);
            // The side info panel shows the full status; the panel line is clipped to its width
            // (hovering the row shows the complete text).
            g.drawString(ctx.font(), font.plainSubstrByWidth(
                            ControllerInfoContent.launchPadPanelLine(d).getString(), width),
                    x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y, color, false);
        }
    } else if (ctx.kind() == MultiblockType.Kind.LASER_RECEIVER || ctx.kind() == MultiblockType.Kind.ADVANCED_LASER_RECEIVER) {
        int efficiency = d.get(GuiLayout.C_AUX1);
        if (efficiency <= 0) {
            g.drawString(ctx.font(), Component.translatable("gui.ad_astra_dyson.line.idle"), x,
                    GuiLayout.CONTROLLER_LINE_PROGRESS_Y, GuiRenderHelper.COLOR_DIM, false);
        } else {
            // Multiply in long: 200,000,000 * 100 overflows int and would show a negative rate.
            long capByEfficiency = (long) ControllerBlockEntity.receiverMaxOutput(ctx.kind()) * efficiency / 100L;
            int rate = (int) Math.min(capByEfficiency, d.get(GuiLayout.C_AUX2));
            g.drawString(ctx.font(), Component.translatable("gui.ad_astra_dyson.laser.generating",
                    GuiRenderHelper.exact(rate)), x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y,
                    GuiRenderHelper.COLOR_GOOD, false);
        }
    } else if (ctx.kind() == MultiblockType.Kind.STATION_RECEIVER) {
        int fuel = d.get(GuiLayout.C_TANK3);
        g.drawString(ctx.font(), Component.translatable("gui.ad_astra_dyson.station.fuel_line",
                        GuiRenderHelper.exact(fuel), GuiRenderHelper.exact(d.get(GuiLayout.C_TANK3_CAP))),
                x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y,
                fuel > 0 ? GuiRenderHelper.COLOR_TEXT : GuiRenderHelper.COLOR_DIM, false);
    } else if (ctx.kind() == MultiblockType.Kind.FUEL_TOWER && ctx.solarStation()) {
        // The fuel tower cannot run in the solar station: too hot to produce.
        g.drawString(ctx.font(), Component.translatable("gui.ad_astra_dyson.fuel_tower.too_hot"), x,
                GuiLayout.CONTROLLER_LINE_PROGRESS_Y, GuiRenderHelper.COLOR_WARN, false);
    } else if (ctx.kind() != MultiblockType.Kind.TURNTABLE) {
        int maxProgress = d.get(GuiLayout.C_MAX_PROGRESS);
        Component progressLine = maxProgress > 1
                ? Component.translatable("gui.ad_astra_dyson.line.progress", d.get(GuiLayout.C_PROGRESS), maxProgress)
                : Component.translatable("gui.ad_astra_dyson.line.idle");
        g.drawString(ctx.font(), progressLine, x, GuiLayout.CONTROLLER_LINE_PROGRESS_Y,
                maxProgress > 1 ? GuiRenderHelper.COLOR_TEXT : GuiRenderHelper.COLOR_DIM, false);
    }

    int y = ctx.kind() == MultiblockType.Kind.TURNTABLE ? 41 : GuiLayout.CONTROLLER_LINE_EXTRA_Y;
    Component reason = ClientPayloadHandler.controllerStatus(ctx.menu().pos());
    if (!formed && ctx.kind() != MultiblockType.Kind.TURNTABLE) {
        if (!reason.getString().isEmpty()) {
            g.drawString(ctx.font(), font.plainSubstrByWidth(reason.getString(), width), x, y,
                    GuiRenderHelper.COLOR_WARN, false);
        }
        return;
    }
    if (supportsChannel(ctx.kind())) {
        // The channel row (edit box + apply button) sits here; the payload/rocket details moved
        // to the payload slot tooltip so they stay visible without crowding the row.
        g.drawString(ctx.font(), Component.translatable("gui.ad_astra_dyson.channel.label"),
                GuiLayout.CONTROLLER_CHANNEL_LABEL_X, GuiLayout.CONTROLLER_CHANNEL_LABEL_Y,
                GuiRenderHelper.COLOR_LABEL, false);
        return;
    }
    switch (ctx.kind()) {
        case LASER_RECEIVER, ADVANCED_LASER_RECEIVER -> g.drawString(ctx.font(),
                Component.translatable("gui.ad_astra_dyson.laser.line",
                        d.get(GuiLayout.C_AUX1), d.get(GuiLayout.C_AUX2)), x, y, GuiRenderHelper.COLOR_GOOD, false);
        case LAUNCH_MATRIX -> {
            if (!ctx.solarStation()) {
                // The launch matrix only fires at the sun from the solar station dimension.
                g.drawString(ctx.font(), Component.translatable("gui.ad_astra_dyson.launch_matrix.wrong_dimension"),
                        x, y, GuiRenderHelper.COLOR_WARN, false);
                break;
            }
            int ring = d.get(GuiLayout.C_AUX1);
            Component line = ring >= DysonRingData.STAGES
                    ? Component.translatable("gui.ad_astra_dyson.ring.complete", d.get(GuiLayout.C_AUX6))
                    : Component.translatable("gui.ad_astra_dyson.ring.line", ring + 1, DysonRingData.STAGES,
                    d.get(GuiLayout.C_AUX2), d.get(GuiLayout.C_AUX3),
                    d.get(GuiLayout.C_AUX4), d.get(GuiLayout.C_AUX5));
            g.drawString(ctx.font(), line, x, y, ring >= DysonRingData.STAGES
                    ? GuiRenderHelper.COLOR_GOOD : GuiRenderHelper.COLOR_TEXT, false);
        }
        case FUEL_TOWER -> g.drawString(ctx.font(), Component.translatable("gui.ad_astra_dyson.fuel_tower.hint"),
                x, y, GuiRenderHelper.COLOR_DIM, false);
        case TURNTABLE -> g.drawString(ctx.font(), font.plainSubstrByWidth(
                        Component.translatable("gui.ad_astra_dyson.turntable.line",
                                Component.translatable("gui.ad_astra_dyson.turntable.side." + d.get(GuiLayout.C_AUX1)),
                                Component.translatable("gui.ad_astra_dyson.turntable.side." + d.get(GuiLayout.C_AUX2)))
                                .getString(), width),
                x, y, GuiRenderHelper.COLOR_DIM, false);
        default -> {
        }
    }
}

}
