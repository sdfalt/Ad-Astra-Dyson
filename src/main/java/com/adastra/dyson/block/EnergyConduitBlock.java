package com.adastra.dyson.block;

import com.adastra.dyson.blockentity.EnergyPipeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** A filled energy pipe that actually conducts FE (redstone, resonant or cryo-solidified). */
public class EnergyConduitBlock extends EnergyPipeBlock implements EntityBlock {
    public EnergyConduitBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new EnergyPipeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof EnergyPipeBlockEntity pipe && lvl instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                com.adastra.dyson.energy.EnergyNetwork.tick(serverLevel, pipe.getBlockPos());
            }
        };
    }
}
