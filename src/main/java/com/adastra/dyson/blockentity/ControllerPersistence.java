package com.adastra.dyson.blockentity;

import com.adastra.dyson.util.LaunchRules;
import com.adastra.dyson.world.ControllerChannels;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

/**
 * NBT persistence of a controller (energy buffer, progress, animation timers, channel / launch
 * mode, turntable sides, queued payloads and fluid tanks). Split out of
 * {@link ControllerBlockEntity} to keep the block entity focused on state, validation and ticking.
 */
final class ControllerPersistence {
    private ControllerPersistence() {
    }

    static void save(ControllerBlockEntity c, CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("Energy", c.energy.getEnergyStored());
        tag.putInt("Progress", c.progress);
        tag.putInt("MaxProgress", c.maxProgress);
        tag.putInt("ActiveModule", c.activeModule);
        tag.putBoolean("Formed", c.formed);
        tag.putInt("LiftTicks", c.liftTicks);
        tag.putInt("ArrivalTicks", c.arrivalTicks);
        tag.putBoolean("HasRocket", !c.rocket.getStackInSlot(0).isEmpty());
        tag.putInt("TurntableAngle", c.turntableAngle);
        tag.putInt("TurntableInput", c.turntableInput);
        tag.putInt("TurntableOutput", c.turntableOutput);
        tag.putInt("Channel", c.channel);
        tag.putInt("LaunchMode", c.launchMode);
        if (!c.payload.getStackInSlot(0).isEmpty()) {
            tag.put("Payload", c.payload.getStackInSlot(0).save(registries));
        }
        if (!c.rocket.getStackInSlot(0).isEmpty()) {
            tag.put("Rocket", c.rocket.getStackInSlot(0).save(registries));
        }
        if (!c.pendingOutput.isEmpty()) {
            tag.put("PendingOutput", c.pendingOutput.save(registries));
        }
        if (!c.pendingOutputs.isEmpty()) {
            ListTag list = new ListTag();
            for (ItemStack stack : c.pendingOutputs) {
                list.add(stack.save(registries));
            }
            tag.put("PendingOutputs", list);
        }
        if (!c.inboundCargo.isEmpty()) {
            ListTag list = new ListTag();
            for (ItemStack stack : c.inboundCargo) {
                list.add(stack.save(registries));
            }
            tag.put("InboundCargo", list);
        }
        if (c.inboundFuel > 0) {
            tag.putInt("InboundFuel", c.inboundFuel);
        }
        if (c.h2Tank != null) {
            tag.put("H2", c.h2Tank.writeToNBT(registries, new CompoundTag()));
            tag.put("O2", c.o2Tank.writeToNBT(registries, new CompoundTag()));
        }
        if (c.fuelTank != null) {
            tag.put("Fuel", c.fuelTank.writeToNBT(registries, new CompoundTag()));
        }
    }

    static void load(ControllerBlockEntity c, CompoundTag tag, HolderLookup.Provider registries) {
        c.suppressSync = true;
        c.energy.setEnergy(tag.getInt("Energy"));
        c.progress = tag.getInt("Progress");
        c.maxProgress = Math.max(1, tag.getInt("MaxProgress"));
        c.activeModule = tag.getInt("ActiveModule");
        c.formed = tag.getBoolean("Formed");
        c.liftTicks = Math.max(0, tag.getInt("LiftTicks"));
        c.arrivalTicks = Math.max(0, tag.getInt("ArrivalTicks"));
        c.turntableAngle = Math.floorMod(tag.getInt("TurntableAngle"), 360);
        if (tag.contains("TurntableOutput")) {
            c.turntableOutput = Math.floorMod(tag.getInt("TurntableOutput"), 4);
            c.turntableAngle = c.turntableOutput * 90;
        } else {
            c.turntableOutput = (c.turntableAngle / 90) % 4;
        }
        c.turntableInput = tag.contains("TurntableInput") ? Math.floorMod(tag.getInt("TurntableInput"), 4) : 2;
        c.channel = ControllerChannels.clamp(tag.getInt("Channel"));
        c.launchMode = LaunchRules.clampMode(tag.getInt("LaunchMode"));
        c.checkCooldown = 0;
        if (tag.contains("Payload")) {
            c.payload.setStackInSlot(0, ItemStack.parseOptional(registries, tag.getCompound("Payload")));
        }
        if (tag.contains("Rocket")) {
            c.rocket.setStackInSlot(0, ItemStack.parseOptional(registries, tag.getCompound("Rocket")));
        }
        c.pendingOutput = tag.contains("PendingOutput") ? ItemStack.parseOptional(registries, tag.getCompound("PendingOutput")) : ItemStack.EMPTY;
        c.pendingOutputs.clear();
        if (tag.contains("PendingOutputs")) {
            ListTag list = tag.getList("PendingOutputs", Tag.TAG_COMPOUND);
            for (Tag t : list) {
                c.pendingOutputs.add(ItemStack.parseOptional(registries, (CompoundTag) t));
            }
        }
        c.inboundFuel = Math.max(0, tag.getInt("InboundFuel"));
        c.inboundCargo.clear();
        if (tag.contains("InboundCargo")) {
            ListTag list = tag.getList("InboundCargo", Tag.TAG_COMPOUND);
            for (Tag t : list) {
                ItemStack stack = ItemStack.parseOptional(registries, (CompoundTag) t);
                if (!stack.isEmpty()) {
                    c.inboundCargo.add(stack);
                }
            }
        }
        if (c.h2Tank != null) {
            if (tag.contains("H2")) {
                c.h2Tank.readFromNBT(registries, tag.getCompound("H2"));
            }
            if (tag.contains("O2")) {
                c.o2Tank.readFromNBT(registries, tag.getCompound("O2"));
            }
        }
        if (c.fuelTank != null && tag.contains("Fuel")) {
            c.fuelTank.readFromNBT(registries, tag.getCompound("Fuel"));
        }
        c.syncedHasRocket = tag.getBoolean("HasRocket");
        c.suppressSync = false;
    }
}
