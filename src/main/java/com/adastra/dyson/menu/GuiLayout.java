package com.adastra.dyson.menu;

import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.multiblock.HatchKind;

/**
 * Shared geometry for the container menus and their client screens.
 *
 * <p>All coordinates are relative to the 176x166 GUI panel. Slot entries are 18x18 boxes;
 * the item origin passed to {@code Slot} is therefore {@code (x + 1, y + 1)}.</p>
 *
 * <p>The same numbers are used by {@code tools/gen_gui.py} to draw the panel textures.</p>
 *
 * <p>The {@code M_*}/{@code H_*}/{@code C_*} indices below are logical container data indices:
 * every value is transmitted as a pair of 16-bit slots via {@link PackedData} (vanilla data slots
 * are shorts), and screens read them through {@link PackedData.View}.</p>
 */
public final class GuiLayout {
    public static final int PANEL_W = 176;
    public static final int PANEL_H = 166;
    public static final int PLAYER_INV_X = 8;
    public static final int PLAYER_INV_Y = 84;
    public static final int HOTBAR_Y = 142;
    public static final int SLOT_STEP = 18;

    // ---- machine ContainerData indices ---------------------------------------------------
    public static final int M_DATA_COUNT = 11;
    public static final int M_ENERGY = 0;
    public static final int M_MAX_ENERGY = 1;
    public static final int M_PROGRESS = 2;
    public static final int M_MAX_PROGRESS = 3;
    public static final int M_TANK_A = 4;
    public static final int M_TANK_A_CAP = 5;
    public static final int M_TANK_A_FLUID = 6;
    public static final int M_TANK_B = 7;
    public static final int M_TANK_B_FLUID = 8;
    public static final int M_TANK_C = 9;
    public static final int M_TANK_C_FLUID = 10;

    // ---- hatch ContainerData indices -----------------------------------------------------
    public static final int H_DATA_COUNT = 5;
    public static final int H_ENERGY = 0;
    public static final int H_MAX_ENERGY = 1;
    public static final int H_TANK = 2;
    public static final int H_TANK_CAP = 3;
    public static final int H_FLUID = 4;

    // ---- controller ContainerData indices ------------------------------------------------
    public static final int C_DATA_COUNT = 22;
    public static final int C_ENERGY = 0;
    public static final int C_MAX_ENERGY = 1;
    public static final int C_PROGRESS = 2;
    public static final int C_MAX_PROGRESS = 3;
    public static final int C_FORMED = 4;
    public static final int C_TANK1 = 5;
    public static final int C_TANK1_CAP = 6;
    public static final int C_TANK2 = 7;
    public static final int C_TANK2_CAP = 8;
    public static final int C_TANK3 = 9;
    public static final int C_TANK3_CAP = 10;
    public static final int C_AUX1 = 11;
    public static final int C_AUX2 = 12;
    public static final int C_AUX3 = 13;
    public static final int C_AUX4 = 14;
    public static final int C_AUX5 = 15;
    public static final int C_AUX6 = 16;
    /** Cargo channel of a launch pad / station receiver (0..1000). */
    public static final int C_CHANNEL = 17;
    /** Launch condition mode of a launch pad (0 payload full, 1 fuel full, 2 both full). */
    public static final int C_LAUNCH_MODE = 18;
    /** Remaining ticks of the launch pad lift-off animation or the station receiver arrival animation. */
    public static final int C_ANIM_TICKS = 19;
    /** Payload modules delivered by a rocket and still queued for unloading (station receiver). */
    public static final int C_INBOUND_CARGO = 20;
    /** Cargo fuel (mB) delivered by a rocket and still queued for unloading (station receiver). */
    public static final int C_INBOUND_FUEL = 21;

    public record Rect(int x, int y, int w, int h) {
        public boolean isInside(int mx, int my) {
            return mx >= x && my >= y && mx < x + w && my < y + h;
        }
    }

    // ---- machine layout -------------------------------------------------------------------
    public static final Rect MACHINE_ENERGY = new Rect(12, 18, 10, 48);
    private static final Rect FRAME_CUTTER_PROGRESS = new Rect(70, 41, 24, 6);
    private static final Rect LAVA_FURNACE_PROGRESS = new Rect(62, 41, 24, 6);
    private static final Rect TRANSPOSER_PROGRESS = new Rect(74, 41, 24, 6);
    private static final Rect ELECTROLYZER_PROGRESS = new Rect(70, 41, 24, 6);
    private static final Rect CRUSHER_PROGRESS = new Rect(70, 41, 24, 6);
    private static final Rect[] NO_TANKS = new Rect[0];
    private static final Rect[] LAVA_FURNACE_TANKS = {new Rect(100, 18, 14, 48)};
    private static final Rect[] TRANSPOSER_TANKS = {new Rect(28, 18, 14, 48)};
    private static final Rect[] ELECTROLYZER_TANKS = {
            new Rect(52, 18, 12, 48), new Rect(100, 18, 12, 48), new Rect(118, 18, 12, 48)};

    public static Rect machineProgress(MachineBlock.Kind kind) {
        return switch (kind) {
            case FRAME_CUTTER -> FRAME_CUTTER_PROGRESS;
            case LAVA_FURNACE -> LAVA_FURNACE_PROGRESS;
            case FLUID_TRANSPOSER -> TRANSPOSER_PROGRESS;
            case ELECTROLYZER -> ELECTROLYZER_PROGRESS;
            case CRUSHER -> CRUSHER_PROGRESS;
        };
    }

    public static Rect[] machineTanks(MachineBlock.Kind kind) {
        return switch (kind) {
            case FRAME_CUTTER -> NO_TANKS;
            case LAVA_FURNACE -> LAVA_FURNACE_TANKS;
            case FLUID_TRANSPOSER -> TRANSPOSER_TANKS;
            case ELECTROLYZER -> ELECTROLYZER_TANKS;
            case CRUSHER -> NO_TANKS;
        };
    }

    public static int[][] machineSlots(MachineBlock.Kind kind) {
        return switch (kind) {
            case FRAME_CUTTER -> new int[][]{{48, 35}, {100, 35}};
            case LAVA_FURNACE -> new int[][]{{40, 35}};
            case FLUID_TRANSPOSER -> new int[][]{{52, 35}, {104, 35}};
            case ELECTROLYZER -> new int[][]{{28, 35}};
            case CRUSHER -> new int[][]{{48, 35}, {100, 35}};
        };
    }

    // ---- hatch layout ----------------------------------------------------------------------
    public static final Rect HATCH_ENERGY_IN = new Rect(80, 18, 16, 48);
    public static final Rect HATCH_FLUID_IN_TANK = new Rect(80, 18, 16, 48);
    public static final Rect HATCH_FLUID_OUT_TANK = new Rect(80, 18, 16, 48);

    public static Rect hatchEnergy(HatchKind kind) {
        return switch (kind) {
            case ENERGY_INPUT, ENERGY_OUTPUT -> HATCH_ENERGY_IN;
            default -> null;
        };
    }

    public static Rect hatchTank(HatchKind kind) {
        return switch (kind) {
            case FLUID_INPUT -> HATCH_FLUID_IN_TANK;
            case FLUID_OUTPUT -> HATCH_FLUID_OUT_TANK;
            default -> null;
        };
    }

    /** 27 slot boxes (3 rows of 9) for the item input/output hatches. */
    public static int[][] hatchSlots() {
        int[][] boxes = new int[27][2];
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int i = row * 9 + col;
                boxes[i][0] = PLAYER_INV_X + col * SLOT_STEP;
                boxes[i][1] = 18 + row * SLOT_STEP;
            }
        }
        return boxes;
    }

    // ---- controller layout -----------------------------------------------------------------
    public static final Rect CONTROLLER_ENERGY = new Rect(12, 18, 10, 48);
    public static final Rect CONTROLLER_PROGRESS = new Rect(28, 52, 76, 6);
    public static final Rect CONTROLLER_PAYLOAD_SLOT = new Rect(152, 20, 18, 18);
    public static final Rect[] CONTROLLER_FUEL_TANKS = {
            new Rect(118, 18, 12, 48), new Rect(134, 18, 12, 48), new Rect(150, 18, 12, 48)};

    public static final int CONTROLLER_TEXT_X = 28;
    public static final int CONTROLLER_LINE_STATUS_Y = 18;
    public static final int CONTROLLER_LINE_ENERGY_Y = 29;
    public static final int CONTROLLER_LINE_PROGRESS_Y = 40;
    public static final int CONTROLLER_LINE_EXTRA_Y = 63;
    /** Channel row of the launch pad / station receiver screens: label, edit box, apply button. */
    public static final int CONTROLLER_CHANNEL_LABEL_X = 28;
    public static final int CONTROLLER_CHANNEL_LABEL_Y = 61;
    public static final Rect CONTROLLER_CHANNEL_BOX = new Rect(50, 59, 36, 12);
    public static final Rect CONTROLLER_CHANNEL_BUTTON = new Rect(88, 59, 24, 12);
    /** Launch condition mode button of the launch pad screen (right of the channel row). */
    public static final Rect CONTROLLER_LAUNCH_MODE_BUTTON = new Rect(116, 59, 56, 12);
    /** Gap between the controller panel and the side information box. */
    public static final int INFO_PANEL_GAP = 4;
    /** Width of the side information box drawn by {@code ControllerInfoPanel} beside the controller GUI. */
    public static final int INFO_PANEL_WIDTH = 128;
    /** Inner padding and line height of the side information box. */
    public static final int INFO_PANEL_PAD = 5;
    public static final int INFO_PANEL_LINE_HEIGHT = 10;
    /** Text width available inside the side information box (minus padding and accent stripe). */
    public static final int INFO_PANEL_TEXT_WIDTH = INFO_PANEL_WIDTH - INFO_PANEL_PAD * 2 - 2;

    /** Height of the side information box for a number of already wrapped lines. */
    public static int infoPanelHeight(int wrappedLines) {
        return INFO_PANEL_PAD * 2 + Math.max(1, wrappedLines) * INFO_PANEL_LINE_HEIGHT - 1;
    }

    /**
     * Screen x of the side information box: right of the panel when it fits, otherwise left of the
     * panel, and clamped inside the screen when the window is too narrow for both sides.
     */
    public static int infoPanelX(int leftPos, int imageWidth, int screenWidth) {
        int x = leftPos + imageWidth + INFO_PANEL_GAP;
        if (x + INFO_PANEL_WIDTH > screenWidth - 2) {
            x = leftPos - INFO_PANEL_GAP - INFO_PANEL_WIDTH;
        }
        return Math.max(2, Math.min(x, Math.max(2, screenWidth - INFO_PANEL_WIDTH - 2)));
    }

    /** Screen y of the side information box, kept inside the screen on short windows. */
    public static int infoPanelY(int topPos, int height, int screenHeight) {
        return Math.max(2, Math.min(topPos, Math.max(2, screenHeight - height - 2)));
    }

    private GuiLayout() {
    }
}
