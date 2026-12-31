package com.adastra.dyson.blockentity;

import com.adastra.dyson.Config;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.recipe.MachineProcess;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.PayloadHolder;
import com.adastra.dyson.world.PayloadRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.function.Supplier;

/**
 * Orbital frame assembler, solar sail assembler and the advanced engineer assembly table: all
 * three consume item inputs from the item input hatches and produce one output per craft.
 *
 * <p>Payload modules leave ONLY as physical entities through the orbital docking port onto an
 * adjacent conveyor node; they are never emitted as items. If no free conveyor node touches a port
 * the stack stays pending and is retried next tick. Non-payload outputs (the launch vehicle from
 * the assembly table) go to the item output hatches.</p>
 */
final class AssemblerLogic implements ControllerLogic {
    private final Supplier<MachineProcess> process;

    AssemblerLogic(Supplier<MachineProcess> process) {
        this.process = process;
    }

    @Override
    public void tick(ControllerBlockEntity controller, ServerLevel level) {
        if (!controller.formed) {
            return;
        }
        MachineProcess recipe = process.get();
        int energyPerTick = recipe.energyPerTick();
        controller.pullEnergy();
        if (!controller.pendingOutput.isEmpty()) {
            controller.pendingOutput = pushOutput(controller, level, controller.pendingOutput);
            if (!controller.pendingOutput.isEmpty()) {
                if (--controller.outputHintCooldown <= 0) {
                    controller.outputHintCooldown = 40;
                    hintOutputBlocked(controller, level);
                }
                return;
            }
            controller.outputHintCooldown = 0;
        }
        if (controller.progress > 0) {
            if (controller.energy.extractInternal(energyPerTick, true) < energyPerTick) {
                return;
            }
            controller.energy.extractInternal(energyPerTick, false);
            controller.progress++;
            if (controller.progress >= controller.maxProgress) {
                controller.progress = 0;
                controller.maxProgress = 1;
                controller.pendingOutput = outputFor(recipe);
                controller.pendingOutput = pushOutput(controller, level, controller.pendingOutput);
                ControllerEffects.assemblerComplete(controller, level);
            }
            controller.setChanged();
            return;
        }
        if (!controller.hasInputs(recipe.itemInputs())) {
            return;
        }
        if (controller.energy.extractInternal(energyPerTick, true) < energyPerTick) {
            return;
        }
        controller.takeInputs(recipe.itemInputs());
        controller.energy.extractInternal(energyPerTick, false);
        controller.progress = 1;
        controller.maxProgress = recipe.ticks();
        controller.setChanged();
    }

    /** Fresh output stack; a launch vehicle gets its fuel tank filled. */
    private static ItemStack outputFor(MachineProcess recipe) {
        ItemStack out = recipe.itemOutputs().get(0).copy();
        if (out.is(ModRegistry.LAUNCH_VEHICLE.get())) {
            out.set(ModComponents.ROCKET_FUEL.get(), Config.ROCKET_FUEL_CAPACITY.get());
        }
        return out;
    }

    private static ItemStack pushOutput(ControllerBlockEntity controller, ServerLevel level, ItemStack stack) {
        if (stack.isEmpty()) {
            return stack;
        }
        if (PayloadHolder.isPayload(stack)) {
            if (PayloadRouting.spawnAtPort(level, controller, stack.copyWithCount(1)) != null) {
                return stack.copyWithCount(stack.getCount() - 1);
            }
            return stack;
        }
        return controller.pushToOutputHatches(stack);
    }

    /**
     * Tells nearby players why a finished payload module cannot leave: the orbital docking port is
     * not touching a free belt node or a free turntable rim cell.
     */
    private static void hintOutputBlocked(ControllerBlockEntity controller, ServerLevel level) {
        Component hint = Component.translatable("message.ad_astra_dyson.assembler.output_blocked");
        BlockPos pos = controller.getBlockPos();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 32.0 * 32.0) {
                player.displayClientMessage(hint, true);
            }
        }
    }
}
