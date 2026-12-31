package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.HatchMenu;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.HatchKind;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

import java.util.List;

/** Screen for the interface hatches: 27 item slots, or an energy bar / fluid gauge with hover tooltips. */
public class HatchScreen extends AbstractContainerScreen<HatchMenu> {
    private final ResourceLocation texture;

    public HatchScreen(HatchMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        this.imageWidth = GuiLayout.PANEL_W;
        this.imageHeight = GuiLayout.PANEL_H;
        this.inventoryLabelY = this.imageHeight - 94;
        this.texture = AdAstraDyson.id("textures/gui/" + textureName(menu.kind()) + ".png");
    }

    private static String textureName(HatchKind kind) {
        return switch (kind) {
            case ITEM_INPUT, ITEM_OUTPUT, ORBITAL_DOCKING_PORT -> "hatch_items";
            case ENERGY_INPUT, ENERGY_OUTPUT -> "hatch_energy";
            case FLUID_INPUT -> "hatch_fluid_in";
            case FLUID_OUTPUT -> "hatch_fluid_out";
        };
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        g.blit(texture, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        PackedData.View data = PackedData.view(menu.data());
        GuiLayout.Rect energy = GuiLayout.hatchEnergy(menu.kind());
        if (energy != null) {
            GuiRenderHelper.drawEnergy(g, leftPos + energy.x(), topPos + energy.y(), energy.w(), energy.h(),
                    data.get(GuiLayout.H_ENERGY), data.get(GuiLayout.H_MAX_ENERGY));
        }
        GuiLayout.Rect tank = GuiLayout.hatchTank(menu.kind());
        if (tank != null) {
            GuiRenderHelper.drawFluid(g, leftPos + tank.x(), topPos + tank.y(), tank.w(), tank.h(),
                    data.get(GuiLayout.H_FLUID), data.get(GuiLayout.H_TANK), data.get(GuiLayout.H_TANK_CAP));
        }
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
        GuiLayout.Rect energy = GuiLayout.hatchEnergy(menu.kind());
        if (energy != null && energy.isInside(mx, my)) {
            GuiRenderHelper.tooltip(g, List.of(Component.translatable("gui.ad_astra_dyson.tooltip.energy",
                    GuiRenderHelper.exact(data.get(GuiLayout.H_ENERGY)),
                    GuiRenderHelper.exact(data.get(GuiLayout.H_MAX_ENERGY)))), mouseX, mouseY);
            return;
        }
        GuiLayout.Rect tank = GuiLayout.hatchTank(menu.kind());
        if (tank != null && tank.isInside(mx, my)) {
            GuiRenderHelper.tooltip(g, List.of(Component.translatable("gui.ad_astra_dyson.tooltip.fluid",
                    GuiRenderHelper.fluidName(data.get(GuiLayout.H_FLUID)),
                    GuiRenderHelper.exact(data.get(GuiLayout.H_TANK)),
                    GuiRenderHelper.exact(data.get(GuiLayout.H_TANK_CAP)))), mouseX, mouseY);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
        g.drawString(font, title, titleLabelX, titleLabelY, GuiRenderHelper.COLOR_TITLE, false);
        g.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, GuiRenderHelper.COLOR_LABEL, false);
    }
}
