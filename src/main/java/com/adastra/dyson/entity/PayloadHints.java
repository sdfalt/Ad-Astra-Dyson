package com.adastra.dyson.entity;

import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.world.DysonRingData;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.SolarStation;
import com.adastra.dyson.world.TurntableRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Action-bar hints explaining why a payload module cannot advance (wrong belt side, gap before the
 * turntable, missing output belt, wrong layer, launch matrix out of fuel/energy, ...). Split out
 * of {@link PayloadModuleEntity} so the entity only handles movement and interaction.
 */
final class PayloadHints {
    private PayloadHints() {
    }

    /** Tells nearby players why this payload cannot advance, naming the exact cause. */
    static void hintStuck(PayloadModuleEntity entity, ServerLevel level, BlockPos currentNode) {
        if (PayloadRouting.isTurntable(level, currentNode)) {
            if (level.getBlockEntity(currentNode) instanceof ControllerBlockEntity turntable
                    && TurntableRouting.outputSideStatus(level, turntable) == 1) {
                hintNearby(entity, level, "message.ad_astra_dyson.turntable.no_exit_inward");
            } else {
                hintNearby(entity, level, "message.ad_astra_dyson.turntable.no_exit");
            }
            return;
        }
        int gap = TurntableRouting.gapCellsToTurntable(level, currentNode);
        if (gap > 0) {
            hintNearby(entity, level, "message.ad_astra_dyson.turntable.belt_gap", gap);
            return;
        }
        ControllerBlockEntity ahead = TurntableRouting.turntableAhead(level, currentNode);
        if (ahead != null && !TurntableRouting.isEntryRail(ahead, currentNode)) {
            hintNearby(entity, level, "message.ad_astra_dyson.turntable.wrong_side");
            return;
        }
        if (ahead != null && PayloadRouting.isNodeOccupied(level, ahead.getBlockPos())) {
            hintNearby(entity, level, "message.ad_astra_dyson.turntable.occupied");
            return;
        }
        ControllerBlockEntity beside = TurntableRouting.turntableBeside(level, currentNode);
        if (beside != null && !TurntableRouting.railPointsInto(level, currentNode, beside)) {
            hintNearby(entity, level, "message.ad_astra_dyson.turntable.belt_away");
            return;
        }
        ControllerBlockEntity sideAny = TurntableRouting.turntableBesideAny(level, currentNode);
        if (sideAny != null) {
            if (TurntableRouting.railPointsInto(level, currentNode, sideAny)) {
                hintNearby(entity, level, "message.ad_astra_dyson.turntable.wrong_side");
            } else {
                hintNearby(entity, level, "message.ad_astra_dyson.turntable.belt_away");
            }
            return;
        }
        ControllerBlockEntity otherLayer = TurntableRouting.turntableAtDifferentY(level, currentNode);
        if (otherLayer != null) {
            hintNearby(entity, level, "message.ad_astra_dyson.turntable.y_mismatch",
                    TurntableRouting.turntableRailY(otherLayer));
            return;
        }
        ControllerBlockEntity consumer = PayloadRouting.adjacentConsumer(level, currentNode);
        if (consumer != null && consumer.isFormed() && consumer.type().kind == MultiblockType.Kind.LAUNCH_MATRIX) {
            if (!SolarStation.isSolarStation(level)) {
                hintNearby(entity, level, "message.ad_astra_dyson.launch.wrong_dimension");
                return;
            }
            if (!DysonRingData.get(level).canAcceptPayload(entity.moduleStack())) {
                hintNearby(entity, level, "message.ad_astra_dyson.launch.rejected");
                return;
            }
            if (consumer.energy().getEnergyStored() < ControllerBlockEntity.launchEnergyCost()) {
                hintNearby(entity, level, "message.ad_astra_dyson.launch.no_energy", ControllerBlockEntity.launchEnergyCost());
                return;
            }
            if (!consumer.hasLaunchFuel()) {
                int have = consumer.fuelTank() == null ? 0 : consumer.fuelTank().getFluidAmount();
                hintNearby(entity, level, "message.ad_astra_dyson.launch.no_fuel", consumer.launchFuelCost(), have);
                return;
            }
        }
        if (consumer != null && consumer.isFormed() && consumer.type().kind == MultiblockType.Kind.LAUNCH_PAD) {
            if (consumer.launchPadRocket().isEmpty()) {
                hintNearby(entity, level, "message.ad_astra_dyson.launch_pad.no_rocket");
                return;
            }
            hintNearby(entity, level, "message.ad_astra_dyson.rocket.cargo_full");
            return;
        }
        hintNearby(entity, level, "message.ad_astra_dyson.turntable.belt_end",
                currentNode.getX() + ", " + currentNode.getY() + ", " + currentNode.getZ());
    }

    static void hintNearby(PayloadModuleEntity entity, ServerLevel level, String key, Object... args) {
        Component hint = Component.translatable(key, args);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(entity.getX(), entity.getY(), entity.getZ()) <= 32.0 * 32.0) {
                player.displayClientMessage(hint, true);
            }
        }
    }

}
