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
 * Two tiered steps with an inverted-triangle underside, built from the user's
 * Blockbench model.
 *
 * <p>Behaves like a slab: bottom / top half, and two of them stack into a
 * {@link SlabType#DOUBLE} block.</p>
 *
 * <p>The {@code half} variant only occupies the back half of the block
 * (z 8..16 in model space).</p>
 *
 * <p>{@code facing} is the direction the steps ascend to. Model space (facing east):</p>
 * <pre>
 *       +--------+  y=8
 *       |  step2 |
 * +-----+--------+  y=4
 * |step1|  wedge |
 * +-----+--------+  y=0
 * </pre>
 */
public class TieredStepsBlock extends Block {

    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<SlabType> TYPE = BlockStateProperties.SLAB_TYPE;

    private final VoxelShape[][] shapes = new VoxelShape[4][3];

    public TieredStepsBlock(Properties properties, double z1, double z2, boolean tile) {
        super(properties);
        registerDefaultState(this.stateDefinition.any()
                .setValue(FACING, Direction.EAST)
                .setValue(TYPE, SlabType.BOTTOM));

        double[][] baseBoxes = {
                {0.0, 0.0, z1, 0.5, 0.25, z2},   // step1: x 0..8, y 0..4
                {0.5, 0.0, z1, 1.0, 0.5, z2}     // step2: x 8..16, y 0..8
        };
        // 1px ceramic wall panel covering the whole wall side of the block
        double plateZ = wallPlateZ(z1, z2);
        // the ceramic tiles only replace the top 1px of each tread, so the outline is unchanged
        double[][] plateBoxes = new double[0][];

        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int i = facing.get2DDataValue();
            VoxelShape base = union(baseBoxes, facing);
            VoxelShape plateShape = union(plateBoxes, facing);
            for (SlabType type : SlabType.values()) {
                double offset = type == SlabType.TOP ? 0.5 : 0.0;
                VoxelShape shape = base.move(0.0, offset, 0.0);
                if (type == SlabType.DOUBLE) {
                    shape = Shapes.or(shape, base.move(0.0, 0.5, 0.0));
                }
                this.shapes[i][type.ordinal()] = Shapes.or(shape, plateShape);
            }
        }
    }

    /** The wall side is z1 for front-facing halves and z2 for back-facing halves. */
    static double wallPlateZ(double z1, double z2) {
        return z1 < 0.25 ? z1 : Math.max(0.0, z2 - 0.0625);
    }

    /** 1px ceramic plate covering the given z face of the whole block. */
    static double[][] wallPlate(double z1, double z2) {
        double z = wallPlateZ(z1, z2);
        return new double[][]{{0.0, 0.0, z, 1.0, 1.0, z + 0.0625}};
    }

    private static VoxelShape union(double[][] boxes, Direction facing) {
        VoxelShape shape = Shapes.empty();
        for (double[] box : boxes) {
            shape = Shapes.or(shape, rotateBox(box, facing));
        }
        return shape;
    }

    /** Rotates an axis aligned box clockwise around Y, once per 90 degrees. */
    static VoxelShape rotateBox(double[] box, Direction facing) {
        double x1 = box[0];
        double y1 = box[1];
        double z1 = box[2];
        double x2 = box[3];
        double y2 = box[4];
        double z2 = box[5];
        int steps = switch (facing) {
            case SOUTH -> 1;
            case WEST -> 2;
            case NORTH -> 3;
            default -> 0;
        };
        for (int i = 0; i < steps; i++) {
            double nx1 = 1.0 - z2;
            double nx2 = 1.0 - z1;
            double nz1 = x1;
            double nz2 = x2;
            x1 = nx1;
            x2 = nx2;
            z1 = nz1;
            z2 = nz2;
        }
        return Shapes.box(x1, y1, z1, x2, y2, z2);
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
        return defaultBlockState()
                .setValue(FACING, context.getHorizontalDirection())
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
