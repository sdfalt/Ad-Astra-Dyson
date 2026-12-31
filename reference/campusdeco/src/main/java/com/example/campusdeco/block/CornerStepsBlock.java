package com.example.campusdeco.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Corner piece built from the user's model3.json: the diagonal band turns a
 * 90 degree corner, with the right half low (y 0..8) and the left half high
 * (y 8..16). Polished andesite step blocks, white concrete wedges.
 */
public class CornerStepsBlock extends Block {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final VoxelShape[] shapes = new VoxelShape[4];

    public CornerStepsBlock(Properties properties, boolean tile) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.EAST));

        double[][] boxes = {
                {0.5, 0.0, 0.0, 1.0, 0.5, 1.0},   // x 8..16, y 0..8
                {0.0, 0.5, 0.0, 0.5, 1.0, 1.0}    // x 0..8,  y 8..16
        };

        double[][] plateBoxes = new double[0][];
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] box : boxes) {
                shape = Shapes.or(shape, TieredStepsBlock.rotateBox(box, facing));
            }
            for (double[] box : plateBoxes) {
                shape = Shapes.or(shape, TieredStepsBlock.rotateBox(box, facing));
            }
            this.shapes[facing.get2DDataValue()] = shape;
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes[state.getValue(FACING).get2DDataValue()];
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
