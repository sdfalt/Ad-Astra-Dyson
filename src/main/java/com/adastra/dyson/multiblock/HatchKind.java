package com.adastra.dyson.multiblock;

/** The seven interface / hatch types from section six of the design table. */
public enum HatchKind {
    ITEM_INPUT("item_input_hatch"),
    ITEM_OUTPUT("item_output_hatch"),
    ENERGY_INPUT("energy_input_hatch"),
    ENERGY_OUTPUT("energy_output_hatch"),
    FLUID_INPUT("energy_fluid_input_hatch"),
    FLUID_OUTPUT("fluid_output_hatch"),
    /** 3x3 transition port between a structure and the heavy-load track. */
    ORBITAL_DOCKING_PORT("orbital_docking_port_module");

    public final String blockId;

    HatchKind(String blockId) {
        this.blockId = blockId;
    }

    public static HatchKind byBlockId(String id) {
        for (HatchKind kind : values()) {
            if (kind.blockId.equals(id)) {
                return kind;
            }
        }
        return null;
    }
}
