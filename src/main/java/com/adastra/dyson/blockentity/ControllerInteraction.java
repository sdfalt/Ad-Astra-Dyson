package com.adastra.dyson.blockentity;

import com.adastra.dyson.Config;
import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.PayloadHolder;
import com.adastra.dyson.util.PayloadModules;
import com.adastra.dyson.world.DysonRingData;
import com.adastra.dyson.world.SolarStation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Payload and launch-vehicle interaction of a controller: which module the docked vehicle can
 * still take, accepting conveyor/held payload modules (station receiver slot, launch pad rocket
 * loading, launch matrix deployment, deconstructor/payload storage) and the quick right-click
 * handling. Split out of {@link ControllerBlockEntity} to keep the block entity focused on state,
 * validation and ticking.
 */
final class ControllerInteraction {
    private ControllerInteraction() {
    }

    /**
     * True when the docked launch vehicle can take one more payload module of the given kind:
     * a single orbital frame module, or up to {@link PayloadModules#ROCKET_MAX_SAILS} solar sails
     * (never mixed).
     */
    static boolean canLoadIntoRocket(ControllerBlockEntity c, ItemStack module) {
        if (c.type().kind != MultiblockType.Kind.LAUNCH_PAD) {
            return false;
        }
        int moduleType = PayloadModules.typeOf(module);
        if (moduleType < 0) {
            return false;
        }
        ItemStack docked = c.rocket.getStackInSlot(0);
        if (docked.isEmpty() || !docked.is(ModRegistry.LAUNCH_VEHICLE.get())) {
            return false;
        }
        int cargo = docked.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
        if (moduleType == PayloadModules.FRAME) {
            return cargo == 0;
        }
        return cargo <= 0 && -cargo < PayloadModules.ROCKET_MAX_SAILS;
    }

    /** A newly loaded payload module restarts the pad countdown so all arriving modules make the flight. */
    private static void onLaunchPadCargoLoaded(ControllerBlockEntity c) {
        LaunchPadLogic.restartCountdown(c);
    }


    static ItemStack getPayload(ControllerBlockEntity c) {
        return c.payload.getStackInSlot(0);
    }

    static void setPayload(ControllerBlockEntity c, ItemStack stack) {
        c.payload.setStackInSlot(0, stack);
    }

    static boolean canAcceptPayload(ControllerBlockEntity c, ItemStack stack) {
        if (!PayloadHolder.isPayload(stack)) {
            return false;
        }
        if (c.type().kind == MultiblockType.Kind.STATION_RECEIVER) {
            return c.payload.getStackInSlot(0).isEmpty();
        }
        if (c.type().kind == MultiblockType.Kind.TURNTABLE) {
            return false;
        }
        if (c.type().kind == MultiblockType.Kind.LAUNCH_PAD) {
            // The launch pad loads conveyor payload modules straight into the docked launch vehicle.
            return c.formed && canLoadIntoRocket(c, stack);
        }
        if (c.type().kind == MultiblockType.Kind.DECONSTRUCTOR) {
            return c.payload.getStackInSlot(0).isEmpty();
        }
        if (c.type().kind == MultiblockType.Kind.LAUNCH_MATRIX) {
            if (!c.formed || !(c.getLevel() instanceof ServerLevel serverLevel)) {
                return false;
            }
            // The launch matrix is a space station structure (design table, section "空间站"): it fires
            // payloads diagonally at the sun, so it only works in the solar station dimension.
            if (!SolarStation.isSolarStation(serverLevel)) {
                return false;
            }
            return c.energy.getEnergyStored() >= ControllerBlockEntity.launchEnergyCost()
                    && c.hasLaunchFuel()
                    && DysonRingData.get(serverLevel).canAcceptPayload(stack);
        }
        return c.payload.getStackInSlot(0).isEmpty();
    }

    /** Consumes up to one payload module. Returns the remainder. */
    static ItemStack acceptPayload(ControllerBlockEntity c, ItemStack stack) {
        if (!canAcceptPayload(c, stack)) {
            return stack;
        }
        if (c.type().kind == MultiblockType.Kind.LAUNCH_PAD) {
            if (!(c.getLevel() instanceof ServerLevel)) {
                return stack;
            }
            if (!canLoadIntoRocket(c, stack)) {
                return stack;
            }
            ItemStack docked = c.rocket.getStackInSlot(0);
            int cargo = docked.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
            int moduleType = PayloadModules.typeOf(stack);
            int next = moduleType == PayloadModules.FRAME ? 1 : cargo - 1;
            docked.set(ModComponents.ROCKET_CARGO.get(), next);
            c.rocket.setStackInSlot(0, docked);
            onLaunchPadCargoLoaded(c);
            return stack.copyWithCount(stack.getCount() - 1);
        }
        if (c.type().kind == MultiblockType.Kind.LAUNCH_MATRIX) {
            if (!(c.getLevel() instanceof ServerLevel serverLevel)) {
                return stack;
            }
            int fuelCost = c.launchFuelCost();
            if (DysonRingData.get(serverLevel).acceptPayload(stack)) {
                c.energy.extractInternal(ControllerBlockEntity.launchEnergyCost(), false);
                if (fuelCost > 0 && c.fuelTank != null) {
                    c.fuelTank.drain(fuelCost, IFluidHandler.FluidAction.EXECUTE);
                }
                ControllerEffects.launchMatrixDeploy(c, serverLevel);
                c.setChanged();
                return stack.copyWithCount(stack.getCount() - 1);
            }
            return stack;
        }
        ItemStack single = stack.copyWithCount(1);
        c.payload.setStackInSlot(0, single);
        return stack.copyWithCount(stack.getCount() - 1);
    }


    /**
     * Quick right-click handling with a non-empty hand. The station receiving module accepts a
     * held payload module (it feeds the module onto the conveyor) and the launch pad accepts a
     * held launch vehicle; every other controller opens its GUI. The launch matrix and
     * deconstructor take modules only as conveyor entities.
     */
    static boolean onPlayerUseItem(ControllerBlockEntity c, ServerPlayer player, ItemStack held) {
        if (held.isEmpty() || !(c.getLevel() instanceof ServerLevel serverLevel)) {
            return false;
        }
        c.validate(serverLevel);
        if (c.type().kind == MultiblockType.Kind.STATION_RECEIVER && PayloadHolder.isPayload(held)) {
            if (c.payload.getStackInSlot(0).isEmpty()) {
                c.payload.setStackInSlot(0, held.copyWithCount(1));
                held.shrink(1);
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.station.stored"), true);
            } else {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.station.full"), true);
            }
            return true;
        }
        if (c.type().kind == MultiblockType.Kind.LAUNCH_PAD && held.is(ModRegistry.LAUNCH_VEHICLE.get())) {
            if (c.rocket.getStackInSlot(0).isEmpty()) {
                c.rocket.setStackInSlot(0, held.copyWithCount(1));
                held.shrink(1);
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.launch_pad.stored"), true);
            } else {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.launch_pad.full"), true);
            }
            return true;
        }
        if (c.type().kind == MultiblockType.Kind.LAUNCH_PAD && PayloadModules.typeOf(held) >= 0) {
            if (!c.formed) {
                return false;
            }
            if (c.rocket.getStackInSlot(0).isEmpty()) {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.launch_pad.no_rocket"), true);
                return true;
            }
            if (!canLoadIntoRocket(c, held)) {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.rocket.cargo_full"), true);
                return true;
            }
            int moduleType = PayloadModules.typeOf(held);
            ItemStack module = held.copyWithCount(1);
            if (!acceptPayload(c, module).isEmpty()) {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.rocket.cargo_full"), true);
                return true;
            }
            held.shrink(1);
            int code = c.launchPadRocket().getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
            int loaded = moduleType == PayloadModules.FRAME ? 1 : -code;
            int max = moduleType == PayloadModules.FRAME ? PayloadModules.ROCKET_MAX_FRAMES : PayloadModules.ROCKET_MAX_SAILS;
            player.displayClientMessage(Component.translatable("message.ad_astra_dyson.rocket.loaded",
                    module.getHoverName(), loaded, max), true);
            return true;
        }
        return false;
    }

}
