package com.adastra.dyson.blockentity;

import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.TurntableRouting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Turntable input/output side control (adopting the entry side, cycling sides, rotating the disc
 * with FE cost and warning when the chosen output side has no usable belt). Split out of
 * {@link ControllerBlockEntity}.
 */
final class ControllerTurntableControl {
        private ControllerTurntableControl() {
        }

    /** Records the side a payload actually entered from (adopted automatically when a centred belt feeds the disc). */
    static void setInputSide(ControllerBlockEntity c, int side) {
        int next = Math.floorMod(side, 4);
        if (c.type().kind != MultiblockType.Kind.TURNTABLE || !c.formed || next == c.turntableInput) {
        return;
        }
        c.turntableInput = next;
        PayloadRouting.invalidateRoutes(c.getLevel());
        c.setChanged();
        c.syncToClient();
}

    /** Cycles the side payloads enter the turntable from (no energy cost). */
    static boolean cycleInput(ControllerBlockEntity c, ServerPlayer player) {
        if (c.type().kind != MultiblockType.Kind.TURNTABLE || !c.formed) {
        return false;
        }
        c.turntableInput = (c.turntableInput + 1) % 4;
        c.setChanged();
        player.displayClientMessage(Component.translatable("message.ad_astra_dyson.turntable.input_set",
            Component.translatable("gui.ad_astra_dyson.turntable.side." + c.turntableInput)), true);
        return true;
}

    /** Cycles the side payloads leave toward; the disc turns to that side and consumes FE per 90 degrees. */
    static boolean cycleOutput(ControllerBlockEntity c, ServerPlayer player) {
        if (!(c.getLevel() instanceof ServerLevel serverLevel) || c.type().kind != MultiblockType.Kind.TURNTABLE || !c.formed) {
        return false;
        }
        int next = (c.turntableOutput + 1) % 4;
        int steps = (next - c.turntableOutput + 4) % 4;
        int cost = ControllerBlockEntity.rotateCost(steps);
        if (cost > 0 && c.energy.extractInternal(cost, true) < cost) {
        player.displayClientMessage(Component.translatable("message.ad_astra_dyson.turntable.no_energy", cost), true);
        return false;
        }
        if (cost > 0) {
        c.energy.extractInternal(cost, false);
        }
        c.turntableOutput = next;
        c.turntableAngle = c.turntableOutput * 90;
        PayloadRouting.invalidateRoutes(c.getLevel());
        c.setChanged();
        c.syncToClient();
        ControllerEffects.turntableTurn(c, serverLevel);
        player.displayClientMessage(Component.translatable("message.ad_astra_dyson.turntable.output_set",
            Component.translatable("gui.ad_astra_dyson.turntable.side." + c.turntableOutput)), true);
    // Warn right away when the newly selected output side cannot carry payloads away: either a
    // belt whose arrows point into the disc (it is an input) or no belt at all.
        int status = TurntableRouting.outputSideStatus(serverLevel, c);
        if (status == 1) {
        player.displayClientMessage(Component.translatable("message.ad_astra_dyson.turntable.output_inward",
                Component.translatable("gui.ad_astra_dyson.turntable.side." + c.turntableOutput)), true);
        } else if (status == 2) {
        player.displayClientMessage(Component.translatable("message.ad_astra_dyson.turntable.output_empty",
                Component.translatable("gui.ad_astra_dyson.turntable.side." + c.turntableOutput)), true);
        }
        return true;
}

    // ---- player interaction ---------------------------------------------------------------
}
