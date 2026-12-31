package com.example.campusdeco.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The inverted wedge that sits in the notch above the lower step of
 * {@link TieredStepsBlock}.
 *
 * <p>Like a slab it can be placed in the bottom or top half, and two of them
 * can be stacked into the same block ({@link SlabType#DOUBLE}).</p>
 *
 * <p>The {@code half} variant only occupies the back half of the block.</p>
 */
public class TieredStepsChamferBlock extends Block {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<SlabType> TYPE = BlockStateProperties.SLAB_TYPE;

    private final VoxelShape[][] shapes = new VoxelShape[4][3];

    public TieredStepsChamferBlock(Properties properties, double z1, double z2) {
        super(properties);
        registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.EAST)
                .setValue(TYPE, SlabType.BOTTOM));

        // Bounding box of the wedge in model space (east facing): x 0..8, y 4..8.
        double[] base = {0.0, 0.25, z1, 0.5, 0.5, z2};

        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int i = facing.get2DDataValue();
            VoxelShape bottom = TieredStepsBlock.rotateBox(base, facing);
            VoxelShape top = bottom.move(0.0, 0.5, 0.0);
            this.shapes[i][SlabType.BOTTOM.ordinal()] = bottom;
            this.shapes[i][SlabType.TOP.ordinal()] = top;
            this.shapes[i][SlabType.DOUBLE.ordinal()] = Shapes.or(bottom, top);
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TYPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState existing = context.getLevel().getBlockState(context.getClickedPos());
        if (existing.is(this)) {
            return existing.setValue(TYPE, SlabType.DOUBLE);
        }
        Direction face = context.getClickedFace();
        boolean upperHalf = face == Direction.DOWN
                || (face != Direction.UP
                    && context.getClickLocation().y - context.getClickedPos().getY() > 0.5);
        // The chamfer's flat side faces the block that was clicked, the slope points away from it.
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection();
        return defaultBlockState()
                .setValue(FACING, facing)
                .setValue(TYPE, upperHalf ? SlabType.TOP : SlabType.BOTTOM);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        ItemStack stack = context.getItemInHand();
        if (!stack.is(asItem())) {
            return false;
        }
        if (state.getValue(TYPE) == SlabType.DOUBLE) {
            return false;
        }
        if (context.replacingClickedOnBlock()) {
            boolean upper = context.getClickLocation().y - context.getClickedPos().getY() > 0.5;
            Direction face = context.getClickedFace();
            if (state.getValue(TYPE) == SlabType.BOTTOM) {
                return face == Direction.UP || (upper && face.getAxis().isHorizontal());
            }
            return face == Direction.DOWN || (!upper && face.getAxis().isHorizontal());
        }
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes[state.getValue(FACING).get2DDataValue()][state.getValue(TYPE).ordinal()];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
