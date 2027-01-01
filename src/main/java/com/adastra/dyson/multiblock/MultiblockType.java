package com.adastra.dyson.multiblock;

import java.util.List;
import java.util.Map;

/**
 * Structure definitions from the v0.21 design table.
 *
 * <p>Convention: the dedicated controller sits on the shell at the bottom-centre of the front face.
 * The box spans {@code width} blocks along the controller's right vector (centred on the controller),
 * {@code depth} blocks in front of the controller (the direction it faces) and {@code height} blocks up.
 * The design table lists sizes as W x H x D (e.g. tower 3x10x3, turntable 7x1x7), which is converted
 * to (width, depth, height) here.</p>
 */
public enum MultiblockType {
    // 5 x 5 x 7 (W x H x D): frame module is 3x3x6 and exits through the 3x3 orbital port.
    ORBITAL_FRAME_ASSEMBLER("orbital_frame_assembler_controller", 5, 7, 5,
            List.of("special_steel_frame", "hardened_glass"),
            List.of("orbital_docking_port_module"),
            List.of("electromagnetic_acceleration_rail", "cryo_infused_energy_pipe"),
            Map.of("electromagnetic_acceleration_rail", 4, "cryo_infused_energy_pipe", 4,
                    "orbital_docking_port_module", 9),
            List.of(HatchKind.ITEM_INPUT, HatchKind.ENERGY_INPUT, HatchKind.ORBITAL_DOCKING_PORT),
            Kind.FRAME_ASSEMBLER),

    SOLAR_SAIL_ASSEMBLER("solar_sail_assembler_controller", 3, 3, 3,
            List.of("special_steel_frame", "hardened_glass"),
            List.of("solar_sail_membrane", "lightweight_sail_frame"),
            List.of("sail_energy_core", "solar_sail_membrane", "lightweight_sail_frame"),
            Map.of("sail_energy_core", 1, "solar_sail_membrane", 2, "lightweight_sail_frame", 2,
                    "orbital_docking_port_module", 3),
            List.of(HatchKind.ITEM_INPUT, HatchKind.ENERGY_INPUT, HatchKind.ORBITAL_DOCKING_PORT),
            Kind.SAIL_ASSEMBLER),

    // 3 x 10 x 3 (W x H x D): vertical tower.
    ORBITAL_FUEL_SYNTHESIS_TOWER("orbital_fuel_synthesis_tower_controller", 3, 3, 10,
            List.of("tower_heat_shield", "hardened_glass", "special_steel_frame"),
            List.of(),
            List.of("high_pressure_synthesis_core", "condenser_block", "cryo_infused_energy_pipe"),
            Map.of("high_pressure_synthesis_core", 2, "condenser_block", 1, "cryo_infused_energy_pipe", 2),
            // Two fluid input hatches: one for liquid hydrogen and one for liquid oxygen.
            List.of(HatchKind.FLUID_INPUT, HatchKind.FLUID_INPUT, HatchKind.FLUID_OUTPUT,
                    HatchKind.ITEM_INPUT, HatchKind.ENERGY_INPUT),
            Kind.FUEL_TOWER),

    // 7 x 7 x 7: open-top rocket assembly bay (no roof for the rocket being built).
    ADVANCED_ENGINEER_ASSEMBLY_TABLE("advanced_engineer_assembly_station_controller", 7, 7, 7,
            List.of("special_steel_frame", "hardened_glass"),
            List.of(),
            List.of("rocket_assembly_base", "assembly_robotic_arm", "rocket_control_core_assembly_station"),
            Map.of("rocket_assembly_base", 1, "assembly_robotic_arm", 4, "rocket_control_core_assembly_station", 1),
            List.of(HatchKind.ITEM_INPUT, HatchKind.ITEM_OUTPUT, HatchKind.ENERGY_INPUT),
            Kind.ASSEMBLY_TABLE),

    // 5 x 5 x 8 (W x H x D): module lies along the depth axis.
    DYSON_MODULE_DECONSTRUCTOR("dyson_module_deconstructor_controller", 5, 8, 5,
            List.of("special_steel_frame", "hardened_glass"),
            List.of(),
            List.of("dismantling_cutting_head", "recycling_robotic_arm", "material_sorting_output"),
            Map.of("dismantling_cutting_head", 4, "recycling_robotic_arm", 2, "material_sorting_output", 2,
                    "orbital_docking_port_module", 9),
            List.of(HatchKind.ITEM_OUTPUT, HatchKind.ENERGY_INPUT,
                    HatchKind.ORBITAL_DOCKING_PORT),
            Kind.DECONSTRUCTOR),

    LASER_RECEIVER("laser_receiver_controller", 3, 3, 3,
            List.of("special_steel_frame", "hardened_glass"),
            List.of("laser_receiver_lens", "cryotheum_radiator"),
            List.of("photon_conversion_core", "cryo_infused_energy_pipe"),
            Map.of("laser_receiver_lens", 1, "cryotheum_radiator", 4, "photon_conversion_core", 1),
            List.of(HatchKind.ENERGY_OUTPUT),
            Kind.LASER_RECEIVER),

    // 7 x 7 x 7: open-top landing pad, 5x5 landing pad (25 docking pads) on the floor (no roof so rockets can land).
    SPACE_STATION_RECEIVER("space_station_receiving_module_controller", 7, 7, 7,
            List.of("special_steel_frame", "hardened_glass"),
            List.of("rocket_docking_pad"),
            List.of("rocket_docking_pad", "cargo_transfer_arm", "fuel_quick_docking_valve", "cryo_infused_energy_pipe"),
            Map.of("rocket_docking_pad", 25, "cargo_transfer_arm", 2, "fuel_quick_docking_valve", 1,
                    "orbital_docking_port_module", 9),
            // The receiving module outputs modules only through the orbital port, so no item output
            // hatch; its fluid output hatch drains cargo fuel delivered by launch vehicles.
            List.of(HatchKind.ITEM_INPUT, HatchKind.ENERGY_INPUT, HatchKind.FLUID_OUTPUT,
                    HatchKind.ORBITAL_DOCKING_PORT),
            Kind.STATION_RECEIVER),

    // 5 x 5 x 8 (W x H x D): open-top launch rail, 3x3 centre channel (9 orbital docking ports) along depth.
    LAUNCH_MATRIX("launch_matrix_controller", 5, 8, 5,
            List.of("special_steel_frame", "hardened_glass"),
            List.of("orbital_docking_port_module"),
            List.of("launch_focusing_ring", "electromagnetic_acceleration_rail", "loading_bay_lock_clamp", "cryo_infused_energy_pipe"),
            Map.of("launch_focusing_ring", 4, "electromagnetic_acceleration_rail", 4, "loading_bay_lock_clamp", 2,
                    "orbital_docking_port_module", 9),
            // The launch matrix burns rocket fuel pulled from its fluid input hatch.
            List.of(HatchKind.FLUID_INPUT, HatchKind.ENERGY_INPUT, HatchKind.ORBITAL_DOCKING_PORT),
            Kind.LAUNCH_MATRIX),

    // 5 x 5 x 5 (W x H x D): open-top rocket launch pad with integrated payload loading (no roof so
    // the rocket can lift off). The bottom layer is
    // paved with 19 rocket docking pads around the controller, the two front item hatches and the
    // bottom row of the 3x3 orbital docking port on the back face; launch support components sit on
    // the interior floor and the remaining walls/roof are casing.
    LAUNCH_PAD("launch_pad_controller", 5, 5, 5,
            List.of("special_steel_frame", "hardened_glass"),
            List.of("rocket_docking_pad"),
            List.of("cargo_transfer_arm", "fuel_quick_docking_valve", "launch_focusing_ring", "cryo_infused_energy_pipe"),
            Map.of("rocket_docking_pad", 19, "cargo_transfer_arm", 4, "fuel_quick_docking_valve", 1,
                    "launch_focusing_ring", 4, "orbital_docking_port_module", 9),
            // The launch pad keeps the vehicle in its own slot (reusable) and outputs nothing as items.
            List.of(HatchKind.ITEM_INPUT, HatchKind.ENERGY_INPUT, HatchKind.FLUID_INPUT,
                    HatchKind.ORBITAL_DOCKING_PORT),
            Kind.LAUNCH_PAD),

    // 7 x 1 x 7 (W x H x D): flat 7x7x1 conveyor turntable, built-in FE port (no hatch needed).
    // Build the base + controller one block BELOW the conveyor belts: the disc surface (and all
    // belt routing cells) sit on the layer above the controller (PayloadRouting.TURNTABLE_RAIL_OFFSET),
    // which puts the disc top flush with the belt surface instead of sticking up a full block.
    MAGLEV_TURNTABLE("maglev_turntable_core", 7, 7, 1,
            List.of("special_steel_frame", "hardened_glass"),
            List.of("electromagnetic_acceleration_rail", "cryo_infused_energy_pipe"),
            List.of("electromagnetic_acceleration_rail", "cryo_infused_energy_pipe"),
            Map.of("electromagnetic_acceleration_rail", 4, "cryo_infused_energy_pipe", 2),
            List.of(),
            Kind.TURNTABLE),

    // 5 x 5 x 5: upgraded laser receiver built from photon alloy. Four advanced lenses sit on the
    // shell, the advanced photon core and eight photon radiator arrays fill the interior; its
    // energy output hatch and internal buffer handle up to 200,000,000 FE/t.
    ADVANCED_LASER_RECEIVER("advanced_laser_receiver_controller", 5, 5, 5,
            List.of("photon_alloy_block", "hardened_glass"),
            List.of("advanced_laser_lens"),
            List.of("advanced_photon_core", "photon_radiator", "cryo_infused_energy_pipe"),
            Map.of("advanced_laser_lens", 4, "advanced_photon_core", 1, "photon_radiator", 8,
                    "cryo_infused_energy_pipe", 4),
            List.of(HatchKind.ENERGY_OUTPUT),
            Kind.ADVANCED_LASER_RECEIVER);

    public enum Kind {
        FRAME_ASSEMBLER, SAIL_ASSEMBLER, FUEL_TOWER, ASSEMBLY_TABLE, DECONSTRUCTOR,
        LASER_RECEIVER, STATION_RECEIVER, LAUNCH_MATRIX, LAUNCH_PAD, TURNTABLE,
        ADVANCED_LASER_RECEIVER
    }

    public final String controllerId;
    public final int width;
    public final int depth;
    public final int height;
    public final List<String> casing;
    public final List<String> shellExtras;
    public final List<String> interiorAllowed;
    public final Map<String, Integer> requiredCounts;
    public final List<HatchKind> requiredHatches;
    public final Kind kind;

    MultiblockType(String controllerId, int width, int depth, int height, List<String> casing,
                   List<String> shellExtras, List<String> interiorAllowed,
                   Map<String, Integer> requiredCounts, List<HatchKind> requiredHatches, Kind kind) {
        this.controllerId = controllerId;
        this.width = width;
        this.depth = depth;
        this.height = height;
        this.casing = casing;
        this.shellExtras = shellExtras;
        this.interiorAllowed = interiorAllowed;
        this.requiredCounts = requiredCounts;
        this.requiredHatches = requiredHatches;
        this.kind = kind;
    }

    public static MultiblockType byControllerId(String id) {
        for (MultiblockType type : values()) {
            if (type.controllerId.equals(id)) {
                return type;
            }
        }
        return null;
    }

    /** Required number of each hatch kind (a kind listed twice in {@link #requiredHatches} needs two). */
    public Map<HatchKind, Integer> requiredHatchCounts() {
        Map<HatchKind, Integer> counts = new java.util.EnumMap<>(HatchKind.class);
        for (HatchKind kind : requiredHatches) {
            counts.merge(kind, 1, Integer::sum);
        }
        return counts;
    }

    /** "WxDxH" formatted for messages. */
    public String sizeText() {
        return width + "x" + depth + "x" + height;
    }
}
