package com.adastra.dyson.blockentity;

import com.adastra.dyson.Config;
import com.adastra.dyson.registry.ModBlockEntities;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.ModEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * Block entity for filled energy conduits. All network routing lives in {@code EnergyNetwork}.
 *
 * <p>Redstone and resonant pipes stay buffer-less, but the cryo-solidified pipe carries a
 * per-segment FE buffer ({@link Config#CRYO_PIPE_BUFFER}, 100,000,000 FE by default) so it can
 * store energy while no consumer is attached and smooth out bursts. The buffer is exposed as a
 * normal energy capability, so hatches / controllers / machines can push into or pull from it
 * directly, and {@code EnergyNetwork} treats the buffers of a network as its intermediate pool.</p>
 */
public class EnergyPipeBlockEntity extends BlockEntity {
    private ModEnergyStorage energy;

    public EnergyPipeBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ENERGY_PIPE.get(), pos, state);
    }

    /** Only the cryo-solidified pipe buffers energy. */
    public boolean hasEnergyBuffer() {
        return getBlockState().getBlock() == ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get();
    }

    /** Internal buffer storage; created lazily with the configured capacity. */
    public ModEnergyStorage energy() {
        if (energy == null) {
            int capacity = Math.max(0, Config.CRYO_PIPE_BUFFER.get());
            energy = new ModEnergyStorage(capacity, capacity, capacity)
                    .external(true, true)
                    .onChange(this::setChanged);
        }
        return energy;
    }

    @Nullable
    public IEnergyStorage getEnergyHandler() {
        return hasEnergyBuffer() ? energy() : null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (energy != null && energy.getEnergyStored() > 0) {
            tag.putInt("Energy", energy.getEnergyStored());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Energy")) {
            energy().setEnergy(tag.getInt("Energy"));
        }
    }
}
