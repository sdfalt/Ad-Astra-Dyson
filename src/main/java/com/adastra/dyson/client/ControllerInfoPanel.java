package com.adastra.dyson.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Small dark information box drawn beside the controller GUI (inspired by Mekanism's side
 * panels): shows the full status / fuel / channel details without crowding the 176 px panel.
 */
final class ControllerInfoPanel {
    static final int WIDTH = 128;
    private static final int PAD = 5;
    private static final int LINE_HEIGHT = 10;
    private static final int BG = 0xD0101620;
    private static final int BORDER = 0xFF42546A;
    private static final int ACCENT = 0xFF2FC7E8;
    private static final int TEXT = 0xDCE9F7;

    private ControllerInfoPanel() {
    }

    /** Total height of the box for the given lines (wrapped to the panel width). */
    static int measure(Font font, List<Component> lines) {
        return PAD * 2 + Math.max(1, wrap(font, lines).size()) * LINE_HEIGHT - 1;
    }

    private static List<FormattedCharSequence> wrap(Font font, List<Component> lines) {
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) {
            if (line.getString().isEmpty()) {
                wrapped.add(line.getVisualOrderText());
            } else {
                wrapped.addAll(font.split(line, WIDTH - PAD * 2 - 2));
            }
        }
        return wrapped;
    }

    /** Draws the box with wrapped lines at (x, y) and returns its total height. */
    static int render(GuiGraphics g, Font font, int x, int y, List<Component> lines) {
        List<FormattedCharSequence> wrapped = wrap(font, lines);
        int height = PAD * 2 + Math.max(1, wrapped.size()) * LINE_HEIGHT - 1;
        g.fill(x, y, x + WIDTH, y + height, BG);
        g.fill(x, y, x + WIDTH, y + 1, BORDER);
        g.fill(x, y + height - 1, x + WIDTH, y + height, BORDER);
        g.fill(x, y, x + 1, y + height, BORDER);
        g.fill(x + WIDTH - 1, y, x + WIDTH, y + height, BORDER);
        g.fill(x + 1, y + 1, x + 3, y + height - 1, ACCENT);
        int ty = y + PAD;
        for (FormattedCharSequence line : wrapped) {
            g.drawString(font, line, x + PAD + 2, ty, TEXT, false);
            ty += LINE_HEIGHT;
        }
        return height;
    }
}
