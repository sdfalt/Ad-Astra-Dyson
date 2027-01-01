package com.adastra.dyson.client;

import com.adastra.dyson.compat.IntegrationContent;
import com.adastra.dyson.compat.RecipeViewerCompat;
import com.adastra.dyson.menu.ControllerMenu;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModFluids;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Hover tooltips of the controller screen (energy bar, progress / countdown / fuel bar, fuel
 * tower tanks, status row and unformed validation reason). Split out of {@link ControllerScreen}
 * so the screen only handles widgets, labels and input.
 */
final class ControllerTooltips {
    private ControllerTooltips() {
    }

    private static int fuelFluidId(ModFluids.Entry entry) {
        return BuiltInRegistries.FLUID.getId(entry.source());
    }

static void render(GuiGraphics g, Font font, ControllerMenu menu, MultiblockType.Kind kind, int leftPos, int topPos, int textWidth, boolean solarStation, int mouseX, int mouseY) {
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
        if (!IntegrationContent.structureProcesses(menu.type()).isEmpty() && RecipeViewerCompat.isAvailable()) {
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
    // Hovering the status row shows the complete text when it is clipped in the panel
    // (launch pad status / countdown, fuel tower too hot).
    if (d.get(GuiLayout.C_FORMED) != 0 && mx >= GuiLayout.CONTROLLER_TEXT_X
            && mx < GuiLayout.CONTROLLER_TEXT_X + textWidth
            && my >= GuiLayout.CONTROLLER_LINE_PROGRESS_Y && my < GuiLayout.CONTROLLER_LINE_PROGRESS_Y + 9) {
        Component full = ControllerInfoContent.statusRowTooltip(kind, d, solarStation);
        if (full != null) {
            GuiRenderHelper.tooltip(g, List.of(full), mouseX, mouseY);
            return;
        }
    }
    // Hovering the status block while unformed shows the complete validation reason.
    if (d.get(GuiLayout.C_FORMED) == 0) {
        Component reason = ClientPayloadHandler.controllerStatus(menu.pos());
        if (!reason.getString().isEmpty() && mx >= GuiLayout.CONTROLLER_TEXT_X
                && mx < GuiLayout.CONTROLLER_TEXT_X + textWidth
                && my >= GuiLayout.CONTROLLER_LINE_STATUS_Y && my < GuiLayout.CONTROLLER_LINE_STATUS_Y + 9) {
            g.renderTooltip(font, font.split(reason, 180), mouseX, mouseY);
        }
    }
}
}
