package com.adastra.dyson.blockentity;

import net.minecraft.server.level.ServerLevel;

/**
 * Per-kind ticking logic of a multiblock controller. The block entity owns the structure state,
 * energy buffer, tanks, item handlers, persistence and GUI data; each implementation drives the
 * gameplay of one controller kind and reads its recipe numbers from
 * {@link com.adastra.dyson.recipe.ProcessTable}.
 */
interface ControllerLogic {
    void tick(ControllerBlockEntity controller, ServerLevel level);
}
