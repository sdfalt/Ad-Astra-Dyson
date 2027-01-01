package com.adastra.dyson.block;

import com.adastra.dyson.blockentity.HeavyRailBlockEntity;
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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Single-block heavy-load conveyor track. One placed block is a complete 3-block-wide track
 * segment (the model extends one block to each side of the block centre and is rotated with
 * {@link #FACING}); place segments end to end along the travel direction and their belt surfaces
 * join seamlessly. Payload modules travel along connected belts to the nearest acceptor.
 */
public class HeavyRailBlock extends BaseEntityBlock {
    /** Travel direction of the belt (model, texture scroll and placement all follow this). */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Belt top surface height (4/16), matching {@code PayloadRouting.RAIL_TOP}. */
    private static final double BELT_TOP = 0.25D;
    /** Model spans three blocks across the travel direction: north/south is x -1..2, east/west is z -1..2. */
    private static final VoxelShape SHAPE_NS = Shapes.box(-1.0D, 0.0D, 0.0D, 2.0D, BELT_TOP, 1.0D);
    private static final VoxelShape SHAPE_EW = Shapes.box(0.0D, 0.0D, -1.0D, 1.0D, BELT_TOP, 2.0D);

    public HeavyRailBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // The belt runs away from the player along the horizontal look direction. The blockstate
        // rotates the model and its scrolling texture so FACING always equals the travel direction.
        Direction facing = context.getHorizontalDirection();
        if (!facing.getAxis().isHorizontal()) {
            facing = Direction.NORTH;
        }
        return this.defaultBlockState().setValue(FACING, facing);
    }

    /** Collision and outline shape match the full 3-block-wide track model for the current facing. */
    private static VoxelShape shapeFor(BlockState state) {
        Direction facing = state.getValue(FACING);
        return facing.getAxis() == Direction.Axis.X ? SHAPE_EW : SHAPE_NS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapeFor(state);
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
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos, boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        PayloadRouting.invalidateRoutes(level);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(HeavyRailBlock::new);
    }

    /** BaseEntityBlock defaults to INVISIBLE (for animated block entities); these blocks use a normal model. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeavyRailBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof HeavyRailBlockEntity rail) {
                rail.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof HeavyRailBlockEntity rail) {
            rail.onPlayerUse(serverPlayer, stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof HeavyRailBlockEntity rail) {
            rail.onPlayerUse(serverPlayer, ItemStack.EMPTY);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
