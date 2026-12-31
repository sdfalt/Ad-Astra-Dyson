package com.adastra.dyson.block;

import com.adastra.dyson.blockentity.EnergyPipeBlockEntity;
import com.adastra.dyson.energy.EnergyNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Energy pipe. Each of the six faces carries a three-valued {@link PortState}:
 *
 * <ul>
 *   <li>{@link PortState#CLOSED}: nothing attached, the face shows its closed chamfered panel.</li>
 *   <li>{@link PortState#OPEN}: an energy machine / hatch is attached (only filled conduits
 *       open, and only towards a block exposing an energy capability). The panel is removed
 *       and the dark inner socket shows.</li>
 *   <li>{@link PortState#PIPE}: another pipe is attached. The closed end cap of that face is
 *       replaced by a straight extrusion of the octagonal pipe body, so pipes join flush with
 *       no chamfer at the seam.</li>
 * </ul>
 *
 * <p>A pipe standing alone is a closed, chamfered block; pipe runs are straight and closed;
 * only machine connections open a face.</p>
 */
public class EnergyPipeBlock extends Block {
    public enum PortState implements StringRepresentable {
        CLOSED("closed"),
        OPEN("open"),
        PIPE("pipe");

        private final String name;

        PortState(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    public static final EnumProperty<PortState> NORTH = EnumProperty.create("north", PortState.class);
    public static final EnumProperty<PortState> EAST = EnumProperty.create("east", PortState.class);
    public static final EnumProperty<PortState> SOUTH = EnumProperty.create("south", PortState.class);
    public static final EnumProperty<PortState> WEST = EnumProperty.create("west", PortState.class);
    public static final EnumProperty<PortState> UP = EnumProperty.create("up", PortState.class);
    public static final EnumProperty<PortState> DOWN = EnumProperty.create("down", PortState.class);

    public EnergyPipeBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(NORTH, PortState.CLOSED)
                .setValue(EAST, PortState.CLOSED)
                .setValue(SOUTH, PortState.CLOSED)
                .setValue(WEST, PortState.CLOSED)
                .setValue(UP, PortState.CLOSED)
                .setValue(DOWN, PortState.CLOSED));
    }

    public static EnumProperty<PortState> portProperty(Direction direction) {
        return switch (direction) {
            case NORTH -> NORTH;
            case EAST -> EAST;
            case SOUTH -> SOUTH;
            case WEST -> WEST;
            case UP -> UP;
            case DOWN -> DOWN;
        };
    }

    /**
     * True when the face towards {@code direction} should be open towards a machine. Only
     * filled conduits can open, and only towards a block that actually exposes an energy
     * capability: adjacent pipes (filled or empty) and any other block do not open it.
     */
    protected boolean opensTo(BlockGetter level, BlockPos pos, Direction direction) {
        if (!(this instanceof EnergyConduitBlock)) {
            return false;
        }
        if (!(level instanceof Level realLevel)) {
            return false;
        }
        return realLevel.getCapability(Capabilities.EnergyStorage.BLOCK,
                pos.relative(direction), direction.getOpposite()) != null;
    }

    private PortState portFor(BlockGetter level, BlockPos pos, Direction direction,
                              BlockState neighborState) {
        if (neighborState.getBlock() instanceof EnergyPipeBlock) {
            return PortState.PIPE;
        }
        return opensTo(level, pos, direction) ? PortState.OPEN : PortState.CLOSED;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, EAST, SOUTH, WEST, UP, DOWN);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState();
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        for (Direction direction : Direction.values()) {
            state = state.setValue(portProperty(direction),
                    portFor(level, pos, direction, level.getBlockState(pos.relative(direction))));
        }
        return state;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction,
                                     BlockState neighborState, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        // A neighbour appeared/disappeared: the cached pipe-network topology is stale now.
        EnergyNetwork.invalidateTopology();
        return state.setValue(portProperty(direction), portFor(level, pos, direction, neighborState));
    }

    public static EnergyPipeBlockEntity pipeAt(LevelAccessor level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof EnergyPipeBlockEntity pipe ? pipe : null;
    }
}
