package com.adastra.dyson.block;

import com.adastra.dyson.blockentity.HatchBlockEntity;
import com.adastra.dyson.multiblock.HatchKind;
import com.mojang.serialization.MapCodec;
import com.adastra.dyson.world.PayloadRouting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/** One of the seven interface / hatch blocks used by multiblocks. */
public class HatchBlock extends BaseEntityBlock {
    private final HatchKind kind;

    public HatchBlock(Properties properties, HatchKind kind) {
        super(properties);
        this.kind = kind;
    }

    public HatchKind kind() {
        return kind;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new HatchBlock(properties, kind));
    }

    /** BaseEntityBlock defaults to INVISIBLE (for animated block entities); these blocks use a normal model. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HatchBlockEntity(pos, state);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        PayloadRouting.invalidateRoutes(level);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        PayloadRouting.invalidateRoutes(level);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, net.minecraft.world.level.block.Block block,
                                   BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        PayloadRouting.invalidateRoutes(level);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
            // Valid quick input/fluid interaction is handled directly; an invalid item opens the GUI.
            if (!hatch.onPlayerUse(serverPlayer, stack, hand)) {
                serverPlayer.openMenu(hatch);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
            serverPlayer.openMenu(hatch);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static HatchKind kindAt(Level level, BlockPos pos) {
        return level.getBlockState(pos).getBlock() instanceof HatchBlock hatch ? hatch.kind() : null;
    }

    public static HatchKind kindFor(BlockState state, Direction ignored) {
        return state.getBlock() instanceof HatchBlock hatch ? hatch.kind() : null;
    }
}
