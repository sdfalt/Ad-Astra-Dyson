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

import java.util.ArrayList;
import java.util.List;

/**
 * A half-depth step block with a school-style hand rail on top.
 *
 * <p>The rail is a thin 2x2 px tube that follows the stair slope 9 px above the
 * tread, carried by 2 px vertical posts that drop down onto each tread -- the same
 * proportions as the metal hand rails in the reference photo.</p>
 */
public class RailBlock extends Block {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public enum Kind {
        /** two tiered steps (treads at y4 and y8), rail y17..21 */
        TIERED(16, 17, 4, 4, 8, new int[]{0, 8, 14}),
        /** the small chamfer wedge (top at y8), flat rail at y21..23 */
        CHAMFER(8, 21, 0, 8, 8, new int[]{0, 6}),
        /** the diagonal band (treads at y12 / y16), rail y25..29 */
        DIAGONAL(16, 25, 4, 12, 16, new int[]{0, 8, 14});

        final int width;
        final int railBase;
        final int rise;
        final int treadLow;
        final int treadHigh;
        final int[] posts;

        Kind(int width, int railBase, int rise, int treadLow, int treadHigh, int[] posts) {
            this.width = width;
            this.railBase = railBase;
            this.rise = rise;
            this.treadLow = treadLow;
            this.treadHigh = treadHigh;
            this.posts = posts;
        }

        int treadAt(int x) {
            return x < 8 ? treadLow : treadHigh;
        }

        int railBottomAt(int x) {
            if (width <= 1) {
                return railBase;
            }
            return railBase + (int) Math.round((double) x * rise / (width - 1));
        }
    }

    private final VoxelShape[] shapes = new VoxelShape[4];

    public RailBlock(Properties properties, Kind kind, double z1, double z2, boolean tile) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.EAST));

        double zc = (z1 + z2) / 2.0;
        double zr1 = zc - 0.0625;
        double zr2 = zc + 0.0625;

        List<double[]> body = new ArrayList<>();
        List<double[]> pxBoxes = new ArrayList<>();
        switch (kind) {
            case TIERED -> {
                body.add(new double[]{0, 0, z1 * 16, 8, 4, z2 * 16});
                body.add(new double[]{8, 4, z1 * 16, 16, 8, z2 * 16});
                body.add(new double[]{8, 0, z1 * 16, 10, 4, z2 * 16});
                body.add(new double[]{10, 1, z1 * 16, 12, 4, z2 * 16});
                body.add(new double[]{12, 2, z1 * 16, 14, 4, z2 * 16});
                body.add(new double[]{14, 3, z1 * 16, 16, 4, z2 * 16});
            }
            case CHAMFER -> {
                body.add(new double[]{0, 4, z1 * 16, 2, 8, z2 * 16});
                body.add(new double[]{2, 5, z1 * 16, 4, 8, z2 * 16});
                body.add(new double[]{4, 6, z1 * 16, 6, 8, z2 * 16});
                body.add(new double[]{6, 7, z1 * 16, 8, 8, z2 * 16});
            }
            case DIAGONAL -> {
                body.add(new double[]{0, 4, z1 * 16, 2, 8, z2 * 16});
                body.add(new double[]{6, 7, z1 * 16, 8, 8, z2 * 16});
                body.add(new double[]{4, 6, z1 * 16, 6, 8, z2 * 16});
                body.add(new double[]{2, 5, z1 * 16, 4, 8, z2 * 16});
                body.add(new double[]{8, 8, z1 * 16, 10, 12, z2 * 16});
                body.add(new double[]{14, 11, z1 * 16, 16, 12, z2 * 16});
                body.add(new double[]{12, 10, z1 * 16, 14, 12, z2 * 16});
                body.add(new double[]{10, 9, z1 * 16, 12, 12, z2 * 16});
                body.add(new double[]{8, 12, z1 * 16, 16, 16, z2 * 16});
                body.add(new double[]{0, 8, z1 * 16, 8, 12, z2 * 16});
            }
        }

        pxBoxes.addAll(body);
        // ceramic tiles are visual only (they replace the top 1px of the treads)

        // sloped rail tube: one 1px column per x
        for (int x = 0; x < kind.width; x++) {
            int b = kind.railBottomAt(x);
            pxBoxes.add(new double[]{x, b, zr1 * 16, x + 1, b + 2, zr2 * 16});
        }
        // vertical posts
        for (int px : kind.posts) {
            int b = kind.railBottomAt(px);
            int t = kind.treadAt(px);
            pxBoxes.add(new double[]{px, t, zr1 * 16, px + 2, b, zr2 * 16});
        }

        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] box : pxBoxes) {
                double[] unit = {box[0] / 16.0, box[1] / 16.0, box[2] / 16.0,
                                 box[3] / 16.0, box[4] / 16.0, box[5] / 16.0};
                shape = Shapes.or(shape, TieredStepsBlock.rotateBox(unit, facing));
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
