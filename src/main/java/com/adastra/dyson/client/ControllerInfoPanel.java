package com.adastra.dyson.client;

import com.adastra.dyson.menu.GuiLayout;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/**
 * Small dark information box drawn beside the controller GUI (inspired by Mekanism's side
 * panels): shows the full status / fuel / channel details without crowding the 176 px panel.
 *
 * <p>Geometry (width, padding, placement) lives in {@link GuiLayout} so the self tests can cover
 * the narrow-window fallback without loading client classes.</p>
 */
final class ControllerInfoPanel {
    static final int WIDTH = GuiLayout.INFO_PANEL_WIDTH;
    private static final int PAD = GuiLayout.INFO_PANEL_PAD;
    private static final int LINE_HEIGHT = GuiLayout.INFO_PANEL_LINE_HEIGHT;
    private static final int BG = 0xD0101620;
    private static final int BORDER = 0xFF42546A;
    private static final int ACCENT = 0xFF2FC7E8;
    private static final int TEXT = 0xDCE9F7;

    /** Single-entry wrap cache: the screen rebuilds an equal line list every frame, avoid re-splitting each call. */
    private static List<Component> cachedLines;
    private static List<FormattedCharSequence> cachedWrapped;

    private ControllerInfoPanel() {
    }

    /** Total height of the box for the given lines (wrapped to the panel width). */
    static int measure(Font font, List<Component> lines) {
        return GuiLayout.infoPanelHeight(wrap(font, lines).size());
    }

    private static List<FormattedCharSequence> wrap(Font font, List<Component> lines) {
        if (cachedLines != null && cachedLines.equals(lines)) {
            return cachedWrapped;
        }
        List<FormattedCharSequence> wrapped = new ArrayList<>();
        for (Component line : lines) {
            if (line.getString().isEmpty()) {
                wrapped.add(line.getVisualOrderText());
            } else {
                wrapped.addAll(font.split(line, GuiLayout.INFO_PANEL_TEXT_WIDTH));
            }
        }
        cachedLines = List.copyOf(lines);
        cachedWrapped = wrapped;
        return wrapped;
    }

    /** Draws the box with wrapped lines at (x, y) and returns its total height. */
    static int render(GuiGraphics g, Font font, int x, int y, List<Component> lines) {
        List<FormattedCharSequence> wrapped = wrap(font, lines);
        int height = GuiLayout.infoPanelHeight(wrapped.size());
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
