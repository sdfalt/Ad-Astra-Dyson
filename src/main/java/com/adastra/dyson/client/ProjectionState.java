package com.adastra.dyson.client;

import com.adastra.dyson.multiblock.MultiblockType;
import org.jetbrains.annotations.Nullable;

/** Client-side selection shared by the projection screen, renderer and key handling. */
public final class ProjectionState {
    public enum Mode {
        PROJECT,
        PLACE
    }

    @Nullable
    private static MultiblockType selected;
    private static Mode mode = Mode.PROJECT;

    private ProjectionState() {
    }

    public static Mode mode() {
        return mode;
    }

    public static void setMode(Mode newMode) {
        mode = newMode;
    }

    @Nullable
    public static MultiblockType selected() {
        return selected;
    }

    public static void select(@Nullable MultiblockType type) {
        selected = type;
    }

    public static void clear() {
        selected = null;
    }
}
