package com.adastra.dyson.block;

import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.world.PayloadRouting;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** One of the eleven dedicated multiblock controllers. */
public class ControllerBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Half width of the parked launch vehicle's collision box (boosters reach 18 px = 1.125 blocks). */
    private static final double ROCKET_HALF_WIDTH = 1.125;
    /** Height of the pad floor (top of the bottom layer) above the controller block position. */
    private static final double ROCKET_FLOOR_Y = 1.0;
    /** Height of the launch vehicle model: 172 px = 10.75 blocks (nozzles on the pad floor to the nose tip). */
    private static final double ROCKET_HEIGHT = 10.75;
    private final MultiblockType type;
    /** Collision shape of the controller block plus the parked rocket, cached per facing. */
    private final Map<Direction, VoxelShape> rocketShapes = new EnumMap<>(Direction.class);

    public ControllerBlock(Properties properties, MultiblockType type) {
        super(properties);
        this.type = type;
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    public MultiblockType type() {
        return type;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new ControllerBlock(properties, type));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    /** BaseEntityBlock defaults to INVISIBLE (for animated block entities); these blocks use a normal model. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ControllerBlockEntity(pos, state);
    }

    /**
     * Adds the parked launch vehicle's collision box (about 2.25 x 2.25 x 10.75 blocks, centred on
     * the 5x5 pad two blocks in front of the controller) while a vehicle is docked and not in a
     * lift-off / landing animation, so players and entities cannot walk through the rocket.
     */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (type.kind == MultiblockType.Kind.LAUNCH_PAD
                && level.getBlockEntity(pos) instanceof ControllerBlockEntity controller
                && controller.hasParkedRocket()) {
            return rocketShapes.computeIfAbsent(state.getValue(FACING), this::rocketShape);
        }
        return super.getCollisionShape(state, level, pos, context);
    }

    /** Full controller block plus the rocket box standing on the pad centre in front of it. */
    private VoxelShape rocketShape(Direction facing) {
        double cx = facing.getStepX() * 2 + 0.5;
        double cz = facing.getStepZ() * 2 + 0.5;
        VoxelShape rocket = Shapes.box(cx - ROCKET_HALF_WIDTH, ROCKET_FLOOR_Y, cz - ROCKET_HALF_WIDTH,
                cx + ROCKET_HALF_WIDTH, ROCKET_FLOOR_Y + ROCKET_HEIGHT, cz + ROCKET_HALF_WIDTH);
        return Shapes.or(Shapes.block(), rocket);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        PayloadRouting.invalidateRoutes();
    }



    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return null;
        }
        return (lvl, pos, st, be) -> {
            if (be instanceof ControllerBlockEntity controller) {
                controller.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof ControllerBlockEntity controller) {
            // Valid quick payload/rocket interaction is handled directly; any other item opens the GUI.
            if (!controller.onPlayerUseItem(serverPlayer, stack)) {
                controller.openMenu(serverPlayer);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!level.isClientSide && player instanceof ServerPlayer serverPlayer
                && level.getBlockEntity(pos) instanceof ControllerBlockEntity controller) {
            controller.openMenu(serverPlayer);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        PayloadRouting.invalidateRoutes();
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ControllerBlockEntity controller) {
            controller.onControllerRemoved();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    public static ControllerBlockEntity get(Level level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ControllerBlockEntity controller ? controller : null;
    }
}
