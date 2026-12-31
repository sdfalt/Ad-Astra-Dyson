package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.compat.jei.JeiCompat;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.MachineMenu;
import com.adastra.dyson.menu.PackedData;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/** Screen for the five single-block machines: energy bar, progress bar, fluid gauges and slots. */
public class MachineScreen extends AbstractContainerScreen<MachineMenu> {
    private final ResourceLocation texture;

    public MachineScreen(MachineMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = GuiLayout.PANEL_W;
        this.imageHeight = GuiLayout.PANEL_H;
        this.inventoryLabelY = this.imageHeight - 94;
        this.texture = AdAstraDyson.id("textures/gui/machine_" + menu.kind().blockId + ".png");
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        PackedData.View data = PackedData.view(menu.data());
        GuiLayout.Rect energy = GuiLayout.MACHINE_ENERGY;
        GuiRenderHelper.drawEnergy(g, leftPos + energy.x(), topPos + energy.y(), energy.w(), energy.h(),
                data.get(GuiLayout.M_ENERGY), data.get(GuiLayout.M_MAX_ENERGY));
        GuiLayout.Rect progress = GuiLayout.machineProgress(menu.kind());
        GuiRenderHelper.drawProgress(g, leftPos + progress.x(), topPos + progress.y(), progress.w(), progress.h(),
                data.get(GuiLayout.M_PROGRESS), data.get(GuiLayout.M_MAX_PROGRESS));
        GuiLayout.Rect[] tanks = GuiLayout.machineTanks(menu.kind());
        for (int i = 0; i < tanks.length; i++) {
            int amount = tankAmount(data, i);
            int cap = tankCapacity(data, i);
            int fluid = tankFluid(data, i);
            GuiRenderHelper.drawFluid(g, leftPos + tanks[i].x(), topPos + tanks[i].y(), tanks[i].w(), tanks[i].h(),
                    fluid, amount, cap);
        }
    }

    private static int tankAmount(PackedData.View data, int tank) {
        return switch (tank) {
            case 0 -> data.get(GuiLayout.M_TANK_A);
            case 1 -> data.get(GuiLayout.M_TANK_B);
            default -> data.get(GuiLayout.M_TANK_C);
        };
    }

    private static int tankCapacity(PackedData.View data, int tank) {
        return switch (tank) {
            case 0 -> data.get(GuiLayout.M_TANK_A_CAP);
            case 1, 2 -> 4_000;
            default -> 0;
        };
    }

    private static int tankFluid(PackedData.View data, int tank) {
        return switch (tank) {
            case 0 -> data.get(GuiLayout.M_TANK_A_FLUID);
            case 1 -> data.get(GuiLayout.M_TANK_B_FLUID);
            default -> data.get(GuiLayout.M_TANK_C_FLUID);
        };
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        renderBarTooltips(g, mouseX, mouseY);
        this.renderTooltip(g, mouseX, mouseY);
    }

    private void renderBarTooltips(GuiGraphics g, int mouseX, int mouseY) {
        if (!menu.getCarried().isEmpty()) {
            return;
        }
        int mx = mouseX - leftPos;
        int my = mouseY - topPos;
        PackedData.View data = PackedData.view(menu.data());
        GuiLayout.Rect energy = GuiLayout.MACHINE_ENERGY;
        if (energy.isInside(mx, my)) {
            GuiRenderHelper.tooltip(g, List.of(Component.translatable("gui.ad_astra_dyson.tooltip.energy",
                    GuiRenderHelper.exact(data.get(GuiLayout.M_ENERGY)),
                    GuiRenderHelper.exact(data.get(GuiLayout.M_MAX_ENERGY)))), mouseX, mouseY);
            return;
        }
        GuiLayout.Rect progress = GuiLayout.machineProgress(menu.kind());
        if (progress.isInside(mx, my)) {
            List<Component> lines = new ArrayList<>(GuiRenderHelper.progressLines(
                    data.get(GuiLayout.M_PROGRESS), data.get(GuiLayout.M_MAX_PROGRESS)));
            if (ModList.get().isLoaded("jei")) {
                lines.add(Component.translatable("gui.ad_astra_dyson.structure_recipes.hint"));
            }
            GuiRenderHelper.tooltip(g, lines, mouseX, mouseY);
            return;
        }
        GuiLayout.Rect[] tanks = GuiLayout.machineTanks(menu.kind());
        for (int i = 0; i < tanks.length; i++) {
            if (tanks[i].isInside(mx, my)) {
                GuiRenderHelper.tooltip(g, List.of(Component.translatable("gui.ad_astra_dyson.tooltip.fluid",
                        GuiRenderHelper.fluidName(tankFluid(data, i)),
                        GuiRenderHelper.exact(tankAmount(data, i)),
                        GuiRenderHelper.exact(tankCapacity(data, i)))), mouseX, mouseY);
                return;
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && minecraft != null) {
            GuiLayout.Rect progress = GuiLayout.machineProgress(menu.kind());
            int mx = (int) Math.floor(mouseX - leftPos);
            int my = (int) Math.floor(mouseY - topPos);
            if (mx >= progress.x() && mx < progress.x() + progress.w()
                    && my >= progress.y() - 2 && my < progress.y() + progress.h() + 2) {
                // Jump straight to JEI's recipe screen for the recipes this machine makes.
                if (ModList.get().isLoaded("jei") && JeiCompat.openMachineRecipes(menu.kind())) {
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, GuiRenderHelper.COLOR_TITLE, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiRenderHelper.COLOR_LABEL, false);
    }
}
