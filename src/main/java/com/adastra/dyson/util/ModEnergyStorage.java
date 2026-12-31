package com.adastra.dyson.util;

import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Energy storage with separate internal and external access rules.
 * External access is what cables / capabilities see; internal access is used by the owning block entity.
 */
public class ModEnergyStorage implements IEnergyStorage {
    protected int energy;
    protected final int capacity;
    protected int maxReceive;
    protected int maxExtract;
    private boolean externalReceive = true;
    private boolean externalExtract = false;
    private Runnable listener;

    public ModEnergyStorage(int capacity, int maxReceive, int maxExtract) {
        this.capacity = capacity;
        this.maxReceive = maxReceive;
        this.maxExtract = maxExtract;
    }

    public ModEnergyStorage external(boolean receive, boolean extract) {
        this.externalReceive = receive;
        this.externalExtract = extract;
        return this;
    }

    public ModEnergyStorage onChange(Runnable listener) {
        this.listener = listener;
        return this;
    }

    public void setMaxTransfer(int maxReceive, int maxExtract) {
        this.maxReceive = maxReceive;
        this.maxExtract = maxExtract;
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        if (!canReceive()) {
            return 0;
        }
        return receiveInternal(toReceive, simulate);
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        if (!canExtract()) {
            return 0;
        }
        return extractInternal(toExtract, simulate);
    }

    public int receiveInternal(int toReceive, boolean simulate) {
        int accepted = Math.min(capacity - energy, Math.min(maxReceive, Math.max(toReceive, 0)));
        if (accepted <= 0) {
            return 0;
        }
        if (!simulate) {
            energy += accepted;
            changed();
        }
        return accepted;
    }

    public int extractInternal(int toExtract, boolean simulate) {
        int extracted = Math.min(energy, Math.min(maxExtract, Math.max(toExtract, 0)));
        if (extracted <= 0) {
            return 0;
        }
        if (!simulate) {
            energy -= extracted;
            changed();
        }
        return extracted;
    }

    private void changed() {
        if (listener != null) {
            listener.run();
        }
    }

    @Override
    public int getEnergyStored() {
        return energy;
    }

    @Override
    public int getMaxEnergyStored() {
        return capacity;
    }

    public void setEnergy(int energy) {
        this.energy = Math.max(0, Math.min(capacity, energy));
    }

    public boolean isFull() {
        return energy >= capacity;
    }

    @Override
    public boolean canExtract() {
        return externalExtract;
    }

    @Override
    public boolean canReceive() {
        return externalReceive;
    }
}
