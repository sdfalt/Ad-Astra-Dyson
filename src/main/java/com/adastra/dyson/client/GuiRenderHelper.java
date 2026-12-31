package com.adastra.dyson.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.List;
import java.util.Optional;

/** Drawing helpers shared by the machine, hatch and controller screens. */
public final class GuiRenderHelper {
    public static final int COLOR_TITLE = 0xE8F4FF;
    public static final int COLOR_LABEL = 0x9FB4CC;
    public static final int COLOR_TEXT = 0xDCE9F7;
    public static final int COLOR_DIM = 0x8FA6BF;
    public static final int COLOR_GOOD = 0x6BE08A;
    public static final int COLOR_BAD = 0xF07A6A;
    public static final int COLOR_WARN = 0xF2C66B;

    private GuiRenderHelper() {
    }

    /** Fills the interior (1 px inset) of an energy bar frame from the bottom up. */
    public static void drawEnergy(GuiGraphics g, int x, int y, int w, int h, int energy, int max) {
        if (max <= 0 || energy <= 0) {
            return;
        }
        int innerW = w - 2;
        int innerH = h - 2;
        int fill = Math.max(1, (int) Math.round((double) Math.min(energy, max) / max * innerH));
        int top = y + 1 + innerH - fill;
        int bottom = y + 1 + innerH;
        g.fill(x + 1, top, x + 1 + innerW, bottom, 0xFF1E8FB0);
        g.fill(x + 1, top, x + 1 + innerW, top + Math.max(1, fill / 3), 0xFF4FD8F2);
        g.fill(x + 1, top, x + 2, bottom, 0x99BFF3FF);
    }

    /** Fills the interior (1 px inset) of a progress bar frame from left to right. */
    public static void drawProgress(GuiGraphics g, int x, int y, int w, int h, int progress, int max) {
        if (max <= 1 || progress <= 0) {
            return;
        }
        int innerW = w - 2;
        int innerH = h - 2;
        int fill = Math.max(1, (int) Math.round((double) Math.min(progress, max) / max * innerW));
        g.fill(x + 1, y + 1, x + 1 + fill, y + 1 + innerH, 0xFF2FC7E8);
        g.fill(x + 1, y + 1, x + 1 + fill, y + 2, 0xFFBFF3FF);
    }

    /** Fills the interior of a progress bar frame from left to right with custom colours (e.g. rocket fuel). */
    public static void drawBar(GuiGraphics g, int x, int y, int w, int h, int amount, int cap, int color, int highlight) {
        if (cap <= 0 || amount <= 0) {
            return;
        }
        int innerW = w - 2;
        int innerH = h - 2;
        int fill = Math.max(1, (int) Math.round((double) Math.min(amount, cap) / cap * innerW));
        g.fill(x + 1, y + 1, x + 1 + fill, y + 1 + innerH, color);
        g.fill(x + 1, y + 1, x + 1 + fill, y + 2, highlight);
    }

    /** Draws a fluid still texture tinted with the fluid's colour, filled from the bottom up. */
    public static void drawFluid(GuiGraphics g, int x, int y, int w, int h, int fluidId, int amount, int cap) {
        if (fluidId < 0 || amount <= 0 || cap <= 0) {
            return;
        }
        Fluid fluid = BuiltInRegistries.FLUID.byId(fluidId);
        if (fluid == null || fluid == Fluids.EMPTY) {
            return;
        }
        FluidStack stack = new FluidStack(fluid, amount);
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid);
        ResourceLocation still = ext.getStillTexture(stack);
        if (still == null) {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(still);
        int color = ext.getTintColor(stack);
        float a = ((color >>> 24) & 0xFF) / 255.0F;
        float r = ((color >> 16) & 0xFF) / 255.0F;
        float green = ((color >> 8) & 0xFF) / 255.0F;
        float b = (color & 0xFF) / 255.0F;
        int innerW = w - 2;
        int innerH = h - 2;
        int fill = Math.max(1, (int) Math.round((double) Math.min(amount, cap) / cap * innerH));
        g.setColor(r, green, b, a);
        g.blit(x + 1, y + 1 + innerH - fill, 0, innerW, fill, sprite);
        g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void tooltip(GuiGraphics g, List<Component> lines, int mouseX, int mouseY) {
        g.renderTooltip(Minecraft.getInstance().font, lines, Optional.empty(), mouseX, mouseY);
    }

    /** Exact number with thousands separators, used in hover tooltips. */
    public static String exact(int value) {
        return String.format("%,d", value);
    }

    /** Compact number for the controller text panel (e.g. 12.0k, 200k, 1.2M). */
    public static String shortNumber(int value) {
        if (value >= 1_000_000) {
            return String.format("%.1fM", value / 1_000_000.0);
        }
        if (value >= 10_000) {
            return String.format("%.0fk", value / 1_000.0);
        }
        if (value >= 1_000) {
            return String.format("%.1fk", value / 1_000.0);
        }
        return Integer.toString(value);
    }

    public static Component fluidName(int fluidId) {
        if (fluidId < 0) {
            return Component.translatable("gui.ad_astra_dyson.tooltip.empty");
        }
        Fluid fluid = BuiltInRegistries.FLUID.byId(fluidId);
        if (fluid == null || fluid == Fluids.EMPTY) {
            return Component.translatable("gui.ad_astra_dyson.tooltip.empty");
        }
        return new FluidStack(fluid, 1).getHoverName();
    }

    /** Seconds for a tick count, e.g. "1.1" (one decimal, trimmed when whole). */
    public static String seconds(int ticks) {
        if (ticks % 20 == 0) {
            return Integer.toString(ticks / 20);
        }
        return String.format("%.1f", ticks / 20.0);
    }

    /**
     * Tooltip lines for a progress bar: percentage plus remaining time (and raw ticks) while
     * working, or an idle line when the bar is not running (maxProgress <= 1).
     */
    public static List<Component> progressLines(int progress, int maxProgress) {
        if (maxProgress <= 1) {
            return List.of(Component.translatable("gui.ad_astra_dyson.tooltip.progress_idle"));
        }
        int clamped = Math.max(0, Math.min(progress, maxProgress));
        int percent = (int) Math.round(100.0 * clamped / maxProgress);
        int remaining = maxProgress - clamped;
        return List.of(
                Component.translatable("gui.ad_astra_dyson.tooltip.progress_percent", percent, clamped, maxProgress),
                Component.translatable("gui.ad_astra_dyson.tooltip.progress_eta", seconds(remaining)));
    }
}
