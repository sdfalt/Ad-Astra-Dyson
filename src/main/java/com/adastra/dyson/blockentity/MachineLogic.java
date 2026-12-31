package com.adastra.dyson.blockentity;

/**
 * Per-kind ticking logic of a single-block machine. The block entity owns the state and
 * capabilities; each implementation only drives the recipe progress of its machine kind.
 */
interface MachineLogic {
    void tick(MachineBlockEntity machine);
}
