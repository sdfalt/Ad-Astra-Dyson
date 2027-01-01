package com.adastra.dyson.blockentity;

import com.adastra.dyson.Config;
import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.menu.ControllerMenu;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.multiblock.MultiblockValidator;
import com.adastra.dyson.network.SyncControllerStatusPayload;
import com.adastra.dyson.recipe.ProcessTable;
import com.adastra.dyson.registry.ModBlockEntities;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.ChannelRules;
import com.adastra.dyson.util.LaunchRules;
import com.adastra.dyson.util.MachineUtil;
import com.adastra.dyson.util.ModEnergyStorage;
import com.adastra.dyson.util.PayloadHolder;
import com.adastra.dyson.util.PayloadModules;
import com.adastra.dyson.world.ControllerIndex;
import com.adastra.dyson.world.DysonRingData;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.SolarStation;
import com.adastra.dyson.world.SpaceStationHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Block entity behind all eleven dedicated multiblock controllers.
 *
 * <p>This class owns the shared controller state: structure validation and the per-server index,
 * energy buffer, payload/rocket slots, fuel tanks, persistence, GUI data and player interaction.
 * The per-kind gameplay lives in the {@link ControllerLogic} implementations
 * ({@code AssemblerLogic}, {@code FuelTowerLogic}, {@code DeconstructorLogic},
 * {@code LaserReceiverLogic}, {@code StationReceiverLogic}, {@code LaunchMatrixLogic},
 * {@code LaunchPadLogic}, {@code TurntableLogic}), and every recipe number comes from
 * {@link ProcessTable}.</p>
 */
public class ControllerBlockEntity extends BlockEntity implements PayloadHolder, MenuProvider {
    public static final int ENERGY_CAPACITY = 200_000;
    /** Internal buffer of the advanced laser receiver, big enough to pass 200,000,000 FE/t each tick. */
    public static final int ADVANCED_ENERGY_CAPACITY = 200_000_000;
    // ---- launch pad lift-off / return animation (the reusable rocket lands back on the pad) ----
    /** Ascent phase: accelerating climb away from the pad (3.5 s). */
    public static final int LIFT_ASCENT_TICKS = 70;
    /** In-flight gap between leaving the pad and starting the descent back (2.5 s). */
    public static final int LIFT_AWAY_TICKS = 50;
    /** Landing phase: decelerating descent back onto the pad (2.5 s). */
    public static final int LIFT_LANDING_TICKS = 50;
    /** Total launch pad animation length (ascent + away + landing, 8.5 s). */
    public static final int LIFT_ANIMATION_TICKS = LIFT_ASCENT_TICKS + LIFT_AWAY_TICKS + LIFT_LANDING_TICKS;
    /** Upward acceleration (blocks / s^2) of the ascent, shared by renderer and smoke trail. */
    public static final double LIFT_ACCELERATION = 16.0;

    // ---- station receiver arrival / return animation ----
    /** Descent from the sky down onto the station receiving module (2.5 s). */
    public static final int ARRIVAL_DESCENT_TICKS = 50;
    /** Dwell on the pad while the cargo is unloaded (2 s). */
    public static final int ARRIVAL_LANDED_TICKS = 40;
    /** Return flight: accelerating climb away from the station (3 s). */
    public static final int ARRIVAL_ASCENT_TICKS = 60;
    /** Total station arrival animation length (descent + landed + ascent, 7.5 s). */
    public static final int ARRIVAL_ANIMATION_TICKS =
            ARRIVAL_DESCENT_TICKS + ARRIVAL_LANDED_TICKS + ARRIVAL_ASCENT_TICKS;
    /** Height above the pad where the arriving rocket starts its descent. */
    public static final double ARRIVAL_START_HEIGHT = 60.0;
    /** Inclusive range of the cargo channel shared by launch pads and station receivers. */
    public static final int CHANNEL_MIN = 0;
    public static final int CHANNEL_MAX = 1000;
    private static final int LAUNCH_ENERGY = 2_000;

    private final MultiblockType type;
    private final ControllerLogic logic;
    boolean formed;
    /** True while this controller holds a forced-chunk reference for its own chunk. */
    private boolean chunkForced;
    /** Footprint cells currently published to the {@link ControllerIndex} (null when not indexed). */
    private long[] indexedTurntableCells;
    /** Docking ports currently published to the {@link ControllerIndex}. */
    private List<BlockPos> indexedPorts = List.of();
    private MultiblockValidator.Reason status = MultiblockValidator.Reason.NONE;
    private int checkCooldown;
    int outputHintCooldown;
    private Map<HatchKind, List<BlockPos>> hatches = new EnumMap<>(HatchKind.class);

    // Internal buffer: hatches charge it through receiveInternal and recipes drain it through
    // extractInternal. External access is disabled because controllers are not energy endpoints.
    final ModEnergyStorage energy;
    final ItemStackHandler payload = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return PayloadHolder.isPayload(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };
    /** Launch vehicle docked in a launch pad (single slot, launch vehicles only). */
    final ItemStackHandler rocket = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            // The renderer draws the docked rocket from the synced "HasRocket" flag, so push the
            // block entity update whenever the vehicle is inserted, removed or replaced.
            if (!suppressSync && level != null && !level.isClientSide) {
                syncToClient();
            }
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.is(ModRegistry.LAUNCH_VEHICLE.get());
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }
    };

    int progress;
    int maxProgress = 1;
    /** Remaining ticks of the launch pad lift-off animation (0 when idle). */
    int liftTicks;
    /** Remaining ticks of the station receiver arrival animation (0 when idle). */
    int arrivalTicks;
    /** Last synced "a launch vehicle is docked in this pad" flag, used by the client renderer. */
    private boolean syncedHasRocket;
    /** True while loading saved data: suppresses block updates triggered by slot changes. */
    private boolean suppressSync;
    int activeModule = -1;
    ItemStack pendingOutput = ItemStack.EMPTY;
    final List<ItemStack> pendingOutputs = new ArrayList<>();
    /** Modules delivered by a cargo launch vehicle, waiting for the station receiver to emit them. */
    final ArrayDeque<ItemStack> inboundCargo = new ArrayDeque<>();
    /** Cargo fuel (mB) delivered by a cargo launch vehicle, waiting to be unloaded into {@link #fuelTank}. */
    int inboundFuel;
    FluidTank h2Tank;
    FluidTank o2Tank;
    FluidTank fuelTank;
    /** Turntable sides relative to controller facing: 0 = facing (back), 1 = clockwise, 2 = front (controller), 3 = counter-clockwise. */
    private int turntableInput = 2;
    private int turntableOutput = 0;
    private int turntableAngle;
    /**
     * Cargo channel (0..{@link #CHANNEL_MAX}) of a launch pad / station receiver. A launch pad only
     * delivers to a station receiver on the same channel, so several pads and receivers can coexist.
     */
    private int channel = CHANNEL_MIN;
    /** Launch condition mode of a launch pad (see {@link LaunchRules}). */
    private int launchMode = LaunchRules.DEFAULT_MODE;

    public ControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONTROLLER.get(), pos, state);
        this.type = state.getBlock() instanceof ControllerBlock controller ? controller.type() : MultiblockType.MAGLEV_TURNTABLE;
        this.logic = switch (type.kind) {
            case FRAME_ASSEMBLER -> new AssemblerLogic(ProcessTable::frameAssembler);
            case SAIL_ASSEMBLER -> new AssemblerLogic(ProcessTable::sailAssembler);
            case ASSEMBLY_TABLE -> new AssemblerLogic(ProcessTable::assemblyTable);
            case FUEL_TOWER -> new FuelTowerLogic();
            case DECONSTRUCTOR -> new DeconstructorLogic();
            case LASER_RECEIVER, ADVANCED_LASER_RECEIVER -> new LaserReceiverLogic();
            case STATION_RECEIVER -> new StationReceiverLogic();
            case LAUNCH_MATRIX -> new LaunchMatrixLogic();
            case LAUNCH_PAD -> new LaunchPadLogic();
            case TURNTABLE -> new TurntableLogic();
        };
        int capacity = type.kind == MultiblockType.Kind.ADVANCED_LASER_RECEIVER
                ? ADVANCED_ENERGY_CAPACITY : ENERGY_CAPACITY;
        this.energy = new ModEnergyStorage(capacity, capacity, capacity)
                .external(false, false)
                .onChange(this::setChanged);
        if (type.kind == MultiblockType.Kind.TURNTABLE) {
            // The turntable has a built-in FE port instead of an energy hatch.
            energy.external(true, false);
        }
        if (type.kind == MultiblockType.Kind.FUEL_TOWER) {
            h2Tank = new FluidTank(2_000, f -> f.getFluid() == ModFluids.LIQUID_HYDROGEN.source()) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
            o2Tank = new FluidTank(2_000, f -> f.getFluid() == ModFluids.LIQUID_OXYGEN.source()) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
        }
        // The fuel tower produces rocket fuel; the launch matrix and launch pad burn / dispense it;
        // the station receiver collects cargo fuel shipped by launch vehicles and outputs it.
        if (type.kind == MultiblockType.Kind.FUEL_TOWER || type.kind == MultiblockType.Kind.LAUNCH_MATRIX
                || type.kind == MultiblockType.Kind.LAUNCH_PAD || type.kind == MultiblockType.Kind.STATION_RECEIVER) {
            int tankCapacity = type.kind == MultiblockType.Kind.STATION_RECEIVER
                    ? Config.STATION_FUEL_CAPACITY.get() : 8_000;
            fuelTank = new FluidTank(tankCapacity, f -> f.getFluid() == ModFluids.ROCKET_FUEL.source()) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
        }
    }

    public MultiblockType type() {
        return type;
    }

    public boolean isFormed() {
        return formed;
    }

    public MultiblockValidator.Reason status() {
        return status;
    }

    public ModEnergyStorage energy() {
        return energy;
    }

    /** Built-in FE port: only the turntable exposes its buffer to external energy providers. */
    @Nullable
    public IEnergyStorage getEnergyHandler() {
        return type.kind == MultiblockType.Kind.TURNTABLE ? energy : null;
    }

    /** Current turntable rotation in degrees clockwise relative to the controller facing (0/90/180/270). */
    public int turntableAngle() {
        return turntableAngle;
    }

    /** True for the two controller kinds that take part in cargo launches: launch pad and station receiver. */
    public boolean supportsChannel() {
        return type.kind == MultiblockType.Kind.LAUNCH_PAD
                || type.kind == MultiblockType.Kind.STATION_RECEIVER;
    }

    /** Cargo channel of this launch pad / station receiver (0..{@link #CHANNEL_MAX}). */
    public int channel() {
        return channel;
    }

    /** Clamps a channel value to the valid 0..{@link #CHANNEL_MAX} range. */
    public static int clampChannel(int value) {
        return Math.max(CHANNEL_MIN, Math.min(CHANNEL_MAX, value));
    }

    /** Sets the cargo channel, clamped to 0..{@link #CHANNEL_MAX}; returns true when it changed. */
    public boolean setChannel(int value) {
        int clamped = clampChannel(value);
        if (!supportsChannel() || clamped == channel) {
            return false;
        }
        channel = clamped;
        setChanged();
        syncToClient();
        return true;
    }

    /**
     * Finds another formed controller of the same kind (launch pad or station receiver) in any
     * loaded dimension that already uses {@code channel}; used so one channel can only be assigned
     * once per role (one launch pad and one station receiver per channel).
     */
    @Nullable
    public static ControllerBlockEntity findChannelOwner(MinecraftServer server, MultiblockType.Kind kind,
                                                         int channel, @Nullable ControllerBlockEntity except) {
        if (kind != MultiblockType.Kind.LAUNCH_PAD && kind != MultiblockType.Kind.STATION_RECEIVER) {
            return null;
        }
        for (ControllerBlockEntity candidate : ControllerIndex.of(server).controllers(kind)) {
            if (candidate != null && candidate != except && !candidate.isRemoved() && candidate.isFormed()
                    && candidate.type.kind == kind && candidate.channel == channel) {
                return candidate;
            }
        }
        return null;
    }

    /** Launch condition mode of a launch pad (see {@link LaunchRules}). */
    public int launchMode() {
        return launchMode;
    }

    /** Cycles the launch condition mode of a launch pad and notifies the player. */
    public boolean cycleLaunchMode(ServerPlayer player) {
        if (type.kind != MultiblockType.Kind.LAUNCH_PAD) {
            return false;
        }
        launchMode = LaunchRules.nextMode(launchMode);
        setChanged();
        syncToClient();
        player.displayClientMessage(Component.translatable("message.ad_astra_dyson.launch_pad.mode_set",
                Component.translatable(launchModeKey(launchMode))), true);
        return true;
    }

    /** Translatable short name of a launch condition mode (button label). */
    public static String launchModeKey(int mode) {
        return switch (LaunchRules.clampMode(mode)) {
            case LaunchRules.MODE_FUEL_FULL -> "gui.ad_astra_dyson.launch_pad.mode.fuel";
            case LaunchRules.MODE_BOTH_FULL -> "gui.ad_astra_dyson.launch_pad.mode.both";
            default -> "gui.ad_astra_dyson.launch_pad.mode.payload";
        };
    }

    /** Translatable full sentence of a launch condition mode (side info panel / tooltips). */
    public static String launchModeFullKey(int mode) {
        return switch (LaunchRules.clampMode(mode)) {
            case LaunchRules.MODE_FUEL_FULL -> "gui.ad_astra_dyson.launch_pad.mode.full.fuel";
            case LaunchRules.MODE_BOTH_FULL -> "gui.ad_astra_dyson.launch_pad.mode.full.both";
            default -> "gui.ad_astra_dyson.launch_pad.mode.full.payload";
        };
    }

    /** Pulls {@code fluid} from this controller's fluid input hatches into {@code target}. */
    void pullFluidFromInputs(Fluid fluid, FluidTank target) {
        if (level == null || target == null || target.getSpace() <= 0) {
            return;
        }
        for (HatchBlockEntity hatch : hatchesOf(HatchKind.FLUID_INPUT)) {
            if (target.getSpace() <= 0) {
                break;
            }
            FluidTank source = hatch.tank();
            if (source.isEmpty() || source.getFluid().getFluid() != fluid) {
                continue;
            }
            int space = target.getSpace();
            FluidStack drained = source.drain(new FluidStack(fluid, space), IFluidHandler.FluidAction.EXECUTE);
            if (!drained.isEmpty()) {
                target.fill(drained, IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    /**
     * Pushes fluid from {@code tank} into this controller's fluid output hatches, then into
     * adjacent fluid handlers when the hatches are full.
     */
    void pushFluidToOutputs(ServerLevel level, FluidTank tank) {
        if (tank == null || tank.getFluidAmount() <= 0) {
            return;
        }
        int before = tank.getFluidAmount();
        FluidStack push = tank.getFluid().copy();
        for (HatchBlockEntity hatch : hatchesOf(HatchKind.FLUID_OUTPUT)) {
            if (push.isEmpty()) {
                break;
            }
            int accepted = hatch.tank().fill(push, IFluidHandler.FluidAction.EXECUTE);
            push.shrink(accepted);
        }
        if (!push.isEmpty()) {
            FluidStack left = MachineUtil.pushFluidToNeighbors(level, worldPosition, push);
            push.shrink(push.getAmount() - left.getAmount());
        }
        int moved = before - push.getAmount();
        if (moved > 0) {
            tank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
            setChanged();
        }
    }

    /** Side the payload enters the turntable from, relative to the controller facing (0 = front/facing direction, 1 = right, 2 = back/controller side, 3 = left). */
    public int turntableInput() {
        return turntableInput;
    }

    /** Side the payload leaves the turntable toward, relative to the controller facing (0 = front/facing direction, 1 = right, 2 = back/controller side, 3 = left). */
    public int turntableOutput() {
        return turntableOutput;
    }

    /** Positions of this structure's orbital docking ports (the 3x3 / 3x1 conveyor connection). */
    public List<BlockPos> portPositions() {
        return hatches.getOrDefault(HatchKind.ORBITAL_DOCKING_PORT, List.of());
    }

    /** Centre of the 7x7 turntable footprint (same y as the controller), three blocks in front of it. */
    public BlockPos turntableCenter() {
        Direction facing = getBlockState().getValue(ControllerBlock.FACING);
        return worldPosition.offset(facing.getStepX() * 3, 0, facing.getStepZ() * 3);
    }

    /** Centre of the 5x5 launch pad footprint (same y as the controller), two blocks in front of it. */
    public BlockPos launchPadCenter() {
        Direction facing = getBlockState().getValue(ControllerBlock.FACING);
        return worldPosition.offset(facing.getStepX() * 2, 0, facing.getStepZ() * 2);
    }

    /** Centre of the 7x7 station receiving module footprint (same y as the controller), three blocks in front. */
    public BlockPos stationCenter() {
        Direction facing = getBlockState().getValue(ControllerBlock.FACING);
        return worldPosition.offset(facing.getStepX() * 3, 0, facing.getStepZ() * 3);
    }

    /** Remaining ticks of the launch pad lift-off animation; 0 when no rocket is lifting off. */
    public int liftTicks() {
        return liftTicks;
    }

    /** Remaining ticks of the station receiver arrival animation; 0 when no rocket is arriving. */
    public int arrivalTicks() {
        return arrivalTicks;
    }

    /**
     * True when a launch vehicle is docked in this launch pad, as last synced to the client.
     * The client-side renderer uses this to draw the parked rocket; the actual vehicle item stays
     * server-side in the {@code rocket} slot.
     */
    public boolean hasDockedRocket() {
        return syncedHasRocket;
    }

    /**
     * True when a launch vehicle is physically parked on the pad (docked, structure formed and no
     * lift-off / landing animation running). Used for the rocket collision box; checks the real
     * slot on the server and the synced flag on the client so both sides agree.
     */
    public boolean hasParkedRocket() {
        if (type.kind != MultiblockType.Kind.LAUNCH_PAD || !formed || liftTicks > 0) {
            return false;
        }
        if (level != null && level.isClientSide) {
            return syncedHasRocket;
        }
        return !rocket.getStackInSlot(0).isEmpty();
    }

    /** Height (blocks) the rocket has risen during the launch pad ascent after {@code elapsedTicks}. */
    public static double liftRise(double elapsedTicks) {
        double seconds = elapsedTicks / 20.0;
        return 0.5 * LIFT_ACCELERATION * seconds * seconds;
    }

    /** Height of the rocket above the pad during the landing phase ({@code landingElapsed} in ticks). */
    public static double liftLandingRise(double landingElapsed) {
        double u = Math.min(1.0, Math.max(0.0, landingElapsed / LIFT_LANDING_TICKS));
        return liftRise(LIFT_ASCENT_TICKS) * (1.0 - u) * (1.0 - u);
    }

    /** Height of the rocket above the station receiver pad during the arrival animation. */
    public static double arrivalRise(double elapsedTicks) {
        if (elapsedTicks < ARRIVAL_DESCENT_TICKS) {
            double u = Math.max(0.0, elapsedTicks / ARRIVAL_DESCENT_TICKS);
            return ARRIVAL_START_HEIGHT * (1.0 - u) * (1.0 - u);
        }
        double afterLanding = elapsedTicks - ARRIVAL_DESCENT_TICKS - ARRIVAL_LANDED_TICKS;
        if (afterLanding <= 0.0) {
            return 0.0;
        }
        double seconds = afterLanding / 20.0;
        return 0.5 * LIFT_ACCELERATION * seconds * seconds;
    }

    /** Formed turntable whose 7x7x1 footprint contains the given cell, or null. */
    @Nullable
    public static ControllerBlockEntity turntableContaining(Level level, BlockPos cell) {
        ControllerBlockEntity candidate = ControllerIndex.of(level).turntableAt(level.dimension(), cell);
        if (candidate == null || candidate.isRemoved() || !candidate.isFormed() || candidate.level != level) {
            return null;
        }
        return candidate;
    }

    /** Controller owning an orbital docking port at the given position, or null. */
    @Nullable
    public static ControllerBlockEntity portOwner(Level level, BlockPos portPos) {
        ControllerBlockEntity owner = ControllerIndex.of(level).portOwner(level.dimension(), portPos);
        if (owner != null && (owner.isRemoved() || !owner.isFormed() || owner.level != level)) {
            return null;
        }
        return owner;
    }

    /** The 49 footprint cells of a formed turntable (7x7 at the controller's Y). */
    private long[] turntableCells() {
        BlockPos center = turntableCenter();
        long[] cells = new long[49];
        int i = 0;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                cells[i++] = new BlockPos(center.getX() + dx, center.getY(), center.getZ() + dz).asLong();
            }
        }
        return cells;
    }

    /** Publishes this controller's formed state to the per-server index, pruning it when unformed/removed. */
    private void updateIndex() {
        if (level == null || level.isClientSide) {
            return;
        }
        ControllerIndex index = ControllerIndex.of(level);
        ResourceKey<Level> dimension = level.dimension();
        boolean active = formed && !isRemoved();

        long[] cells = active && type.kind == MultiblockType.Kind.TURNTABLE ? turntableCells() : null;
        if (!Arrays.equals(cells, indexedTurntableCells)) {
            if (indexedTurntableCells != null) {
                index.removeTurntableCells(dimension, indexedTurntableCells, this);
            }
            if (cells != null) {
                index.putTurntableCells(dimension, cells, this);
            }
            indexedTurntableCells = cells;
            PayloadRouting.invalidateRoutes();
        }

        List<BlockPos> ports = active ? portPositions() : List.of();
        if (!ports.equals(indexedPorts)) {
            index.setPorts(dimension, this, ports);
            indexedPorts = ports.isEmpty() ? List.of() : List.copyOf(ports);
            PayloadRouting.invalidateRoutes();
        }

        if (active && type.kind == MultiblockType.Kind.STATION_RECEIVER) {
            index.putStationReceiver(dimension, this);
        } else {
            index.removeStationReceiver(dimension, worldPosition);
        }
        if (active && type.kind == MultiblockType.Kind.LAUNCH_PAD) {
            index.putLaunchPad(dimension, this);
        } else {
            index.removeLaunchPad(dimension, worldPosition);
        }
    }

    /** Removes this controller from every index (called when the block entity is removed). */
    private void removeIndex() {
        if (level == null) {
            return;
        }
        ControllerIndex index = ControllerIndex.of(level);
        ResourceKey<Level> dimension = level.dimension();
        if (indexedTurntableCells != null) {
            index.removeTurntableCells(dimension, indexedTurntableCells, this);
            indexedTurntableCells = null;
        }
        if (!indexedPorts.isEmpty()) {
            index.setPorts(dimension, this, List.of());
            indexedPorts = List.of();
        }
        index.removeStationReceiver(dimension, worldPosition);
        index.removeLaunchPad(dimension, worldPosition);
        PayloadRouting.invalidateRoutes();
    }

    /** Drops the per-server controller indexes when the server stops. */
    public static void clearIndexes(MinecraftServer server) {
        ControllerIndex.discard(server);
    }

    /**
     * Keeps the chunk of a formed launch pad / station receiver force-loaded (entity-ticking) so
     * the cross-dimension cargo launch keeps working while no player is nearby. Reference counted
     * per chunk (in {@link ControllerIndex}) because several controllers can share a chunk.
     */
    private void updateChunkForce(ServerLevel level) {
        boolean want = formed && (type.kind == MultiblockType.Kind.LAUNCH_PAD
                || type.kind == MultiblockType.Kind.STATION_RECEIVER);
        if (want == chunkForced) {
            return;
        }
        ControllerIndex index = ControllerIndex.of(level);
        if (want) {
            chunkForced = true;
            index.acquireForcedChunk(level, worldPosition);
        } else {
            chunkForced = false;
            index.releaseForcedChunk(level, worldPosition);
        }
    }

    /**
     * First formed space station receiver in the given level listening on {@code channel}, or null
     * when none is built on that channel.
     */
    @Nullable
    public static ControllerBlockEntity findStationReceiver(ServerLevel station, int channel) {
        for (ControllerBlockEntity candidate : ControllerIndex.of(station).stationReceivers(station.dimension())) {
            if (candidate != null && !candidate.isRemoved() && candidate.isFormed()
                    && candidate.type.kind == MultiblockType.Kind.STATION_RECEIVER
                    && candidate.level == station && candidate.channel == channel) {
                return candidate;
            }
        }
        return null;
    }

    /** True when the given level has at least one formed space station receiver on any channel. */
    public static boolean hasStationReceiver(ServerLevel station) {
        for (ControllerBlockEntity candidate : ControllerIndex.of(station).stationReceivers(station.dimension())) {
            if (candidate != null && !candidate.isRemoved() && candidate.isFormed()
                    && candidate.type.kind == MultiblockType.Kind.STATION_RECEIVER && candidate.level == station) {
                return true;
            }
        }
        return false;
    }

    /** Free cargo-fuel capacity of a station receiver (tank space minus fuel still queued for unloading). */
    public int fuelSpace() {
        if (fuelTank == null) {
            return 0;
        }
        return Math.max(0, fuelTank.getCapacity() - fuelTank.getFluidAmount() - inboundFuel);
    }

    /** Queues cargo fuel (mB) delivered by a cargo launch vehicle; it unloads into the tank on touchdown. */
    public void enqueueRocketFuel(int amount) {
        if (amount <= 0 || type.kind != MultiblockType.Kind.STATION_RECEIVER) {
            return;
        }
        inboundFuel += amount;
        if (arrivalTicks <= 0) {
            arrivalTicks = ARRIVAL_ANIMATION_TICKS;
            syncToClient();
        }
        setChanged();
    }

    /** Queues payload modules delivered by a cargo launch vehicle; the station receiver emits them onto the belt. */
    public void enqueueRocketCargo(int payloadType, int count) {
        ItemStack template = PayloadModules.stackFor(payloadType);
        for (int i = 0; i < count; i++) {
            inboundCargo.add(template.copyWithCount(1));
        }
        // Start the arrival animation (descent, unload dwell, return flight) on the receiving module.
        if (arrivalTicks <= 0) {
            arrivalTicks = ARRIVAL_ANIMATION_TICKS;
            syncToClient();
        }
        setChanged();
    }

    @Override
    public void setRemoved() {
        removeIndex();
        super.setRemoved();
    }

    /**
     * Only the station receiving module and the launch pad expose a one-slot item handler: the
     * station receiver's payload feed slot and the launch pad's launch vehicle slot. The launch
     * matrix and deconstructor are fed exclusively by physical payload entities on the conveyor,
     * so they expose no item handler at all.
     */
    @Nullable
    public IItemHandler getPayloadHandler() {
        if (type.kind == MultiblockType.Kind.STATION_RECEIVER) {
            return payload;
        }
        if (type.kind == MultiblockType.Kind.LAUNCH_PAD) {
            return rocket;
        }
        return null;
    }

    /** Launch vehicle currently docked in a launch pad (empty stack for other controllers). */
    public ItemStack launchPadRocket() {
        return type.kind == MultiblockType.Kind.LAUNCH_PAD ? rocket.getStackInSlot(0) : ItemStack.EMPTY;
    }

    /**
     * True when the docked launch vehicle can take one more payload module of the given kind:
     * a single orbital frame module, or up to {@link PayloadModules#ROCKET_MAX_SAILS} solar sails
     * (never mixed).
     */
    public boolean canLoadIntoRocket(ItemStack module) {
        if (type.kind != MultiblockType.Kind.LAUNCH_PAD) {
            return false;
        }
        int moduleType = PayloadModules.typeOf(module);
        if (moduleType < 0) {
            return false;
        }
        ItemStack docked = rocket.getStackInSlot(0);
        if (docked.isEmpty() || !docked.is(ModRegistry.LAUNCH_VEHICLE.get())) {
            return false;
        }
        int cargo = docked.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
        if (moduleType == PayloadModules.FRAME) {
            return cargo == 0;
        }
        return cargo <= 0 && -cargo < PayloadModules.ROCKET_MAX_SAILS;
    }

    /** A newly loaded payload module restarts the pad countdown so all arriving modules make the flight. */
    private void onLaunchPadCargoLoaded() {
        LaunchPadLogic.restartCountdown(this);
    }

    // ---- payload ---------------------------------------------------------------------
    @Override
    public ItemStack getPayload() {
        return payload.getStackInSlot(0);
    }

    @Override
    public void setPayload(ItemStack stack) {
        payload.setStackInSlot(0, stack);
    }

    @Override
    public boolean canAcceptPayload(ItemStack stack) {
        if (!PayloadHolder.isPayload(stack)) {
            return false;
        }
        if (type.kind == MultiblockType.Kind.STATION_RECEIVER) {
            return payload.getStackInSlot(0).isEmpty();
        }
        if (type.kind == MultiblockType.Kind.TURNTABLE) {
            return false;
        }
        if (type.kind == MultiblockType.Kind.LAUNCH_PAD) {
            // The launch pad loads conveyor payload modules straight into the docked launch vehicle.
            return formed && canLoadIntoRocket(stack);
        }
        if (type.kind == MultiblockType.Kind.DECONSTRUCTOR) {
            return payload.getStackInSlot(0).isEmpty();
        }
        if (type.kind == MultiblockType.Kind.LAUNCH_MATRIX) {
            if (!formed || !(level instanceof ServerLevel serverLevel)) {
                return false;
            }
            // The launch matrix is a space station structure (design table, section "空间站"): it fires
            // payloads diagonally at the sun, so it only works in the solar station dimension.
            if (!SolarStation.isSolarStation(serverLevel)) {
                return false;
            }
            return energy.getEnergyStored() >= LAUNCH_ENERGY
                    && hasLaunchFuel()
                    && DysonRingData.get(serverLevel).canAcceptPayload(stack);
        }
        return payload.getStackInSlot(0).isEmpty();
    }

    /** Consumes up to one payload module. Returns the remainder. */
    public ItemStack acceptPayload(ItemStack stack) {
        if (!canAcceptPayload(stack)) {
            return stack;
        }
        if (type.kind == MultiblockType.Kind.LAUNCH_PAD) {
            if (!(level instanceof ServerLevel)) {
                return stack;
            }
            if (!canLoadIntoRocket(stack)) {
                return stack;
            }
            ItemStack docked = rocket.getStackInSlot(0);
            int cargo = docked.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
            int moduleType = PayloadModules.typeOf(stack);
            int next = moduleType == PayloadModules.FRAME ? 1 : cargo - 1;
            docked.set(ModComponents.ROCKET_CARGO.get(), next);
            rocket.setStackInSlot(0, docked);
            onLaunchPadCargoLoaded();
            return stack.copyWithCount(stack.getCount() - 1);
        }
        if (type.kind == MultiblockType.Kind.LAUNCH_MATRIX) {
            if (!(level instanceof ServerLevel serverLevel)) {
                return stack;
            }
            int fuelCost = launchFuelCost();
            if (DysonRingData.get(serverLevel).acceptPayload(stack)) {
                energy.extractInternal(LAUNCH_ENERGY, false);
                if (fuelCost > 0 && fuelTank != null) {
                    fuelTank.drain(fuelCost, IFluidHandler.FluidAction.EXECUTE);
                }
                ControllerEffects.launchMatrixDeploy(this, serverLevel);
                setChanged();
                return stack.copyWithCount(stack.getCount() - 1);
            }
            return stack;
        }
        ItemStack single = stack.copyWithCount(1);
        payload.setStackInSlot(0, single);
        return stack.copyWithCount(stack.getCount() - 1);
    }

    /** FE cost of one launch matrix deployment. */
    public static int launchEnergyCost() {
        return LAUNCH_ENERGY;
    }

    /** Rocket fuel (mB) burned per payload module launched; 0 disables the fuel requirement. */
    public int launchFuelCost() {
        return Math.max(0, Config.RING_FRAME_LAUNCH_FUEL.get());
    }

    /** True when the launch matrix has enough rocket fuel for the next launch (or fuel cost is disabled). */
    public boolean hasLaunchFuel() {
        int cost = launchFuelCost();
        return cost <= 0 || (fuelTank != null && fuelTank.getFluidAmount() >= cost);
    }

    /** Rocket fuel tank of the fuel tower / launch matrix (null for other controllers). */
    @Nullable
    public FluidTank fuelTank() {
        return fuelTank;
    }

    // ---- structure validation -----------------------------------------------------------
    private void validate(ServerLevel level) {
        Direction facing = getBlockState().getValue(ControllerBlock.FACING);
        MultiblockValidator.Match match = MultiblockValidator.validate(level, worldPosition, facing, type);
        boolean wasFormed = formed;
        boolean changed = match.formed != formed || !match.reason.equals(status);
        formed = match.formed;
        status = match.reason;
        hatches = match.hatches;
        updateIndex();
        updateChunkForce(level);
        // Channel allocation: every time the structure is newly built or rebuilt (and whenever a
        // loaded/older save has a duplicate channel), start from 0 and pick the lowest channel that
        // is not occupied by another formed controller of the same kind.
        if (formed && supportsChannel()) {
            boolean conflict = findChannelOwner(level.getServer(), type.kind, channel, this) != null;
            if (!wasFormed || conflict) {
                int free = ChannelRules.firstFree(CHANNEL_MAX,
                        value -> findChannelOwner(level.getServer(), type.kind, value, this) != null);
                if (free >= CHANNEL_MIN && free != channel) {
                    channel = free;
                    changed = true;
                }
            }
        }
        if (changed) {
            PayloadRouting.invalidateRoutes();
            setChanged();
            syncToClient();
            if (!status.isEmpty() || formed) {
                SyncControllerStatusPayload payload = new SyncControllerStatusPayload(worldPosition, status.toComponent());
                for (ServerPlayer player : level.players()) {
                    if (player.distanceToSqr(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ()) <= 64.0 * 64.0) {
                        PacketDistributor.sendToPlayer(player, payload);
                    }
                }
            }
        }
    }

    /** Pushes the turntable angle, formed flag and lift-off timer to clients for the renderers. */
    void syncToClient() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("TurntableAngle", turntableAngle);
        tag.putInt("TurntableInput", turntableInput);
        tag.putInt("TurntableOutput", turntableOutput);
        tag.putInt("Channel", channel);
        tag.putInt("LaunchMode", launchMode);
        tag.putBoolean("Formed", formed);
        tag.putInt("LiftTicks", liftTicks);
        tag.putInt("ArrivalTicks", arrivalTicks);
        tag.putBoolean("HasRocket", !rocket.getStackInSlot(0).isEmpty());
        tag.putInt("Channel", channel);
        tag.putInt("LaunchMode", launchMode);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    List<HatchBlockEntity> hatchesOf(HatchKind kind) {
        List<HatchBlockEntity> result = new ArrayList<>();
        if (level == null) {
            return result;
        }
        for (BlockPos pos : hatches.getOrDefault(kind, List.of())) {
            if (level.getBlockEntity(pos) instanceof HatchBlockEntity hatch) {
                result.add(hatch);
            }
        }
        return result;
    }

    void pullEnergy() {
        int room = energy.getMaxEnergyStored() - energy.getEnergyStored();
        if (room <= 0) {
            return;
        }
        for (HatchBlockEntity hatch : hatchesOf(HatchKind.ENERGY_INPUT)) {
            if (room <= 0) {
                return;
            }
            int available = hatch.energy().extractInternal(room, true);
            if (available > 0) {
                int extracted = hatch.energy().extractInternal(available, false);
                room -= energy.receiveInternal(extracted, false);
            }
        }
    }

    // ---- item helpers -------------------------------------------------------------------
    boolean hasInputs(List<ItemStack> required) {
        List<ItemStack> copies = new ArrayList<>();
        for (HatchBlockEntity hatch : hatchesOf(HatchKind.ITEM_INPUT)) {
            ItemStackHandler handler = hatch.items();
            for (int i = 0; i < handler.getSlots(); i++) {
                copies.add(handler.getStackInSlot(i).copy());
            }
        }
        for (ItemStack req : required) {
            int need = req.getCount();
            for (ItemStack copy : copies) {
                if (need <= 0) {
                    break;
                }
                if (!copy.isEmpty() && copy.is(req.getItem())) {
                    int take = Math.min(need, copy.getCount());
                    copy.shrink(take);
                    need -= take;
                }
            }
            if (need > 0) {
                return false;
            }
        }
        return true;
    }

    void takeInputs(List<ItemStack> required) {
        for (ItemStack req : required) {
            int need = req.getCount();
            for (HatchBlockEntity hatch : hatchesOf(HatchKind.ITEM_INPUT)) {
                ItemStackHandler handler = hatch.items();
                for (int i = 0; i < handler.getSlots() && need > 0; i++) {
                    ItemStack slot = handler.getStackInSlot(i);
                    if (!slot.isEmpty() && slot.is(req.getItem())) {
                        int take = Math.min(need, slot.getCount());
                        handler.extractItem(i, take, false);
                        need -= take;
                    }
                }
                if (need <= 0) {
                    break;
                }
            }
        }
    }

    ItemStack pushToOutputHatches(ItemStack stack) {
        if (stack.isEmpty()) {
            return stack;
        }
        for (HatchBlockEntity hatch : hatchesOf(HatchKind.ITEM_OUTPUT)) {
            stack = ItemHandlerHelper.insertItem(hatch.items(), stack, false);
            if (stack.isEmpty()) {
                break;
            }
        }
        return stack;
    }

    // ---- ticking ------------------------------------------------------------------------
    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) {
            return;
        }
        if (--checkCooldown <= 0) {
            checkCooldown = 20;
            validate(serverLevel);
        }
        logic.tick(this, serverLevel);
    }

    /** FE/t cap of a laser receiver of the given kind, before efficiency is applied. */
    public static int receiverMaxOutput(MultiblockType.Kind kind) {
        return kind == MultiblockType.Kind.ADVANCED_LASER_RECEIVER
                ? Config.ADVANCED_LASER_RECEIVER_MAX_OUTPUT.get()
                : Config.LASER_RECEIVER_MAX_OUTPUT.get();
    }

    /** FE cost of rotating the turntable disc by the given number of 90-degree steps. */
    public static int rotateCost(int steps) {
        return Math.max(0, steps) * Config.TURNTABLE_ROTATE_ENERGY.get();
    }

    /** Records the side a payload actually entered from (adopted automatically when a centred belt feeds the disc). */
    public void setTurntableInputSide(int side) {
        int next = Math.floorMod(side, 4);
        if (type.kind != MultiblockType.Kind.TURNTABLE || !formed || next == turntableInput) {
            return;
        }
        turntableInput = next;
        PayloadRouting.invalidateRoutes();
        setChanged();
        syncToClient();
    }

    /** Cycles the side payloads enter the turntable from (no energy cost). */
    public boolean cycleTurntableInput(ServerPlayer player) {
        if (type.kind != MultiblockType.Kind.TURNTABLE || !formed) {
            return false;
        }
        turntableInput = (turntableInput + 1) % 4;
        setChanged();
        player.displayClientMessage(Component.translatable("message.ad_astra_dyson.turntable.input_set",
                Component.translatable("gui.ad_astra_dyson.turntable.side." + turntableInput)), true);
        return true;
    }

    /** Cycles the side payloads leave toward; the disc turns to that side and consumes FE per 90 degrees. */
    public boolean cycleTurntableOutput(ServerPlayer player) {
        if (!(level instanceof ServerLevel serverLevel) || type.kind != MultiblockType.Kind.TURNTABLE || !formed) {
            return false;
        }
        int next = (turntableOutput + 1) % 4;
        int steps = (next - turntableOutput + 4) % 4;
        int cost = rotateCost(steps);
        if (cost > 0 && energy.extractInternal(cost, true) < cost) {
            player.displayClientMessage(Component.translatable("message.ad_astra_dyson.turntable.no_energy", cost), true);
            return false;
        }
        if (cost > 0) {
            energy.extractInternal(cost, false);
        }
        turntableOutput = next;
        turntableAngle = turntableOutput * 90;
        PayloadRouting.invalidateRoutes();
        setChanged();
        syncToClient();
        ControllerEffects.turntableTurn(this, serverLevel);
        player.displayClientMessage(Component.translatable("message.ad_astra_dyson.turntable.output_set",
                Component.translatable("gui.ad_astra_dyson.turntable.side." + turntableOutput)), true);
        // Warn right away when the newly selected output side cannot carry payloads away: either a
        // belt whose arrows point into the disc (it is an input) or no belt at all.
        int status = PayloadRouting.outputSideStatus(serverLevel, this);
        if (status == 1) {
            player.displayClientMessage(Component.translatable("message.ad_astra_dyson.turntable.output_inward",
                    Component.translatable("gui.ad_astra_dyson.turntable.side." + turntableOutput)), true);
        } else if (status == 2) {
            player.displayClientMessage(Component.translatable("message.ad_astra_dyson.turntable.output_empty",
                    Component.translatable("gui.ad_astra_dyson.turntable.side." + turntableOutput)), true);
        }
        return true;
    }

    // ---- player interaction ---------------------------------------------------------------
    /**
     * Quick right-click handling with a non-empty hand. The station receiving module accepts a
     * held payload module (it feeds the module onto the conveyor) and the launch pad accepts a
     * held launch vehicle; every other controller opens its GUI. The launch matrix and
     * deconstructor take modules only as conveyor entities.
     */
    public boolean onPlayerUseItem(ServerPlayer player, ItemStack held) {
        if (held.isEmpty() || !(level instanceof ServerLevel serverLevel)) {
            return false;
        }
        validate(serverLevel);
        if (type.kind == MultiblockType.Kind.STATION_RECEIVER && PayloadHolder.isPayload(held)) {
            if (payload.getStackInSlot(0).isEmpty()) {
                payload.setStackInSlot(0, held.copyWithCount(1));
                held.shrink(1);
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.station.stored"), true);
            } else {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.station.full"), true);
            }
            return true;
        }
        if (type.kind == MultiblockType.Kind.LAUNCH_PAD && held.is(ModRegistry.LAUNCH_VEHICLE.get())) {
            if (rocket.getStackInSlot(0).isEmpty()) {
                rocket.setStackInSlot(0, held.copyWithCount(1));
                held.shrink(1);
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.launch_pad.stored"), true);
            } else {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.launch_pad.full"), true);
            }
            return true;
        }
        if (type.kind == MultiblockType.Kind.LAUNCH_PAD && PayloadModules.typeOf(held) >= 0) {
            if (!formed) {
                return false;
            }
            if (rocket.getStackInSlot(0).isEmpty()) {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.launch_pad.no_rocket"), true);
                return true;
            }
            if (!canLoadIntoRocket(held)) {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.rocket.cargo_full"), true);
                return true;
            }
            int moduleType = PayloadModules.typeOf(held);
            ItemStack module = held.copyWithCount(1);
            if (!acceptPayload(module).isEmpty()) {
                player.displayClientMessage(Component.translatable("message.ad_astra_dyson.rocket.cargo_full"), true);
                return true;
            }
            held.shrink(1);
            int code = launchPadRocket().getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
            int loaded = moduleType == PayloadModules.FRAME ? 1 : -code;
            int max = moduleType == PayloadModules.FRAME ? PayloadModules.ROCKET_MAX_FRAMES : PayloadModules.ROCKET_MAX_SAILS;
            player.displayClientMessage(Component.translatable("message.ad_astra_dyson.rocket.loaded",
                    module.getHoverName(), loaded, max), true);
            return true;
        }
        return false;
    }

    /** Validates the structure, pushes the current reason to the player and opens the GUI. */
    public void openMenu(ServerPlayer player) {
        if (level instanceof ServerLevel serverLevel) {
            validate(serverLevel);
            PacketDistributor.sendToPlayer(player, new SyncControllerStatusPayload(worldPosition, status.toComponent()));
        }
        player.openMenu(this);
    }

    // ---- menu ------------------------------------------------------------------------------
    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new ControllerMenu(id, inventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(worldPosition);
        buf.writeVarInt(type.ordinal());
    }

    /**
     * Live view of the controller state for the open GUI. Values are 32-bit and go through
     * {@link PackedData#pack} because vanilla data slots only carry 16 bits (the 200,000 /
     * 200,000,000 FE buffers and the 2,100,000,000 FE/t ring total would otherwise arrive
     * truncated on the client).
     */
    public ContainerData containerData() {
        return PackedData.pack(new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case GuiLayout.C_ENERGY -> energy.getEnergyStored();
                    case GuiLayout.C_MAX_ENERGY -> energy.getMaxEnergyStored();
                    case GuiLayout.C_PROGRESS -> progress;
                    case GuiLayout.C_MAX_PROGRESS -> maxProgress;
                    case GuiLayout.C_FORMED -> formed ? 1 : 0;
                    case GuiLayout.C_TANK1 -> h2Tank == null ? 0 : h2Tank.getFluidAmount();
                    case GuiLayout.C_TANK1_CAP -> h2Tank == null ? 0 : h2Tank.getCapacity();
                    case GuiLayout.C_TANK2 -> o2Tank == null ? 0 : o2Tank.getFluidAmount();
                    case GuiLayout.C_TANK2_CAP -> o2Tank == null ? 0 : o2Tank.getCapacity();
                    case GuiLayout.C_TANK3 -> fuelTank == null ? 0 : fuelTank.getFluidAmount();
                    case GuiLayout.C_TANK3_CAP -> fuelTank == null ? 0 : fuelTank.getCapacity();
                    case GuiLayout.C_AUX1 -> aux(1);
                    case GuiLayout.C_AUX2 -> aux(2);
                    case GuiLayout.C_AUX3 -> aux(3);
                    case GuiLayout.C_AUX4 -> aux(4);
                    case GuiLayout.C_AUX5 -> aux(5);
                    case GuiLayout.C_AUX6 -> aux(6);
                    case GuiLayout.C_CHANNEL -> channel;
                    case GuiLayout.C_LAUNCH_MODE -> launchMode;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return GuiLayout.C_DATA_COUNT;
            }
        });
    }

    /** Kind-specific numbers shown in the GUI: laser efficiency/ring progress, or ring stage details. */
    private int aux(int n) {
        if (!(level instanceof ServerLevel serverLevel)) {
            return 0;
        }
        if (type.kind == MultiblockType.Kind.LASER_RECEIVER
                || type.kind == MultiblockType.Kind.ADVANCED_LASER_RECEIVER) {
            return switch (n) {
                case 1 -> Math.round(DysonRingData.receiverEfficiency(serverLevel, worldPosition, type.height) * 100.0F);
                case 2 -> DysonRingData.get(serverLevel).totalGeneration();
                default -> 0;
            };
        }
        if (type.kind == MultiblockType.Kind.LAUNCH_MATRIX) {
            DysonRingData data = DysonRingData.get(serverLevel);
            int ring = data.currentRing();
            int last = DysonRingData.STAGES - 1;
            return switch (n) {
                case 1 -> ring;
                case 2 -> ring >= DysonRingData.STAGES ? DysonRingData.FRAMES[last] : data.framesPlaced(ring);
                case 3 -> ring >= DysonRingData.STAGES ? DysonRingData.FRAMES[last] : DysonRingData.FRAMES[ring];
                case 4 -> ring >= DysonRingData.STAGES ? DysonRingData.SAILS[last] : data.sailsPlaced(ring);
                case 5 -> ring >= DysonRingData.STAGES ? DysonRingData.SAILS[last] : DysonRingData.SAILS[ring];
                case 6 -> data.totalGeneration();
                default -> 0;
            };
        }
        if (type.kind == MultiblockType.Kind.TURNTABLE) {
            return switch (n) {
                case 1 -> turntableInput;
                case 2 -> turntableOutput;
                case 3 -> turntableAngle;
                default -> 0;
            };
        }
        if (type.kind == MultiblockType.Kind.LAUNCH_PAD) {
            ItemStack stack = rocket.getStackInSlot(0);
            int cargo = stack.isEmpty() ? 0 : stack.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
            return switch (n) {
                case 1 -> stack.isEmpty() ? 0 : 1;
                case 2 -> stack.isEmpty() ? 0 : stack.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0);
                case 3 -> cargo;
                case 4 -> cargo == 0 ? 0 : SpaceStationHelper.cargoFuelCost(cargo);
                case 5 -> LaunchPadLogic.status(serverLevel, stack, channel, launchMode);
                case 6 -> stack.isEmpty() ? 0 : stack.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
                default -> 0;
            };
        }
        return 0;
    }

    public void onControllerRemoved() {
        if (level != null && !level.isClientSide && !rocket.getStackInSlot(0).isEmpty()) {
            // Return the docked launch vehicle when the launch pad controller is broken.
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                    worldPosition.getZ() + 0.5, rocket.getStackInSlot(0).copy());
            rocket.setStackInSlot(0, ItemStack.EMPTY);
        }
        formed = false;
        hatches = new EnumMap<>(HatchKind.class);
        removeIndex();
        if (level instanceof ServerLevel serverLevel) {
            updateChunkForce(serverLevel);
        }
    }

    // ---- persistence ------------------------------------------------------------------------
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putInt("Progress", progress);
        tag.putInt("MaxProgress", maxProgress);
        tag.putInt("ActiveModule", activeModule);
        tag.putBoolean("Formed", formed);
        tag.putInt("LiftTicks", liftTicks);
        tag.putInt("ArrivalTicks", arrivalTicks);
        tag.putBoolean("HasRocket", !rocket.getStackInSlot(0).isEmpty());
        tag.putInt("TurntableAngle", turntableAngle);
        tag.putInt("TurntableInput", turntableInput);
        tag.putInt("TurntableOutput", turntableOutput);
        tag.putInt("Channel", channel);
        tag.putInt("LaunchMode", launchMode);
        if (!payload.getStackInSlot(0).isEmpty()) {
            tag.put("Payload", payload.getStackInSlot(0).save(registries));
        }
        if (!rocket.getStackInSlot(0).isEmpty()) {
            tag.put("Rocket", rocket.getStackInSlot(0).save(registries));
        }
        if (!pendingOutput.isEmpty()) {
            tag.put("PendingOutput", pendingOutput.save(registries));
        }
        if (!pendingOutputs.isEmpty()) {
            ListTag list = new ListTag();
            for (ItemStack stack : pendingOutputs) {
                list.add(stack.save(registries));
            }
            tag.put("PendingOutputs", list);
        }
        if (!inboundCargo.isEmpty()) {
            ListTag list = new ListTag();
            for (ItemStack stack : inboundCargo) {
                list.add(stack.save(registries));
            }
            tag.put("InboundCargo", list);
        }
        if (inboundFuel > 0) {
            tag.putInt("InboundFuel", inboundFuel);
        }
        if (h2Tank != null) {
            tag.put("H2", h2Tank.writeToNBT(registries, new CompoundTag()));
            tag.put("O2", o2Tank.writeToNBT(registries, new CompoundTag()));
        }
        if (fuelTank != null) {
            tag.put("Fuel", fuelTank.writeToNBT(registries, new CompoundTag()));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        suppressSync = true;
        energy.setEnergy(tag.getInt("Energy"));
        progress = tag.getInt("Progress");
        maxProgress = Math.max(1, tag.getInt("MaxProgress"));
        activeModule = tag.getInt("ActiveModule");
        formed = tag.getBoolean("Formed");
        liftTicks = Math.max(0, tag.getInt("LiftTicks"));
        arrivalTicks = Math.max(0, tag.getInt("ArrivalTicks"));
        turntableAngle = Math.floorMod(tag.getInt("TurntableAngle"), 360);
        if (tag.contains("TurntableOutput")) {
            turntableOutput = Math.floorMod(tag.getInt("TurntableOutput"), 4);
            turntableAngle = turntableOutput * 90;
        } else {
            turntableOutput = (turntableAngle / 90) % 4;
        }
        turntableInput = tag.contains("TurntableInput") ? Math.floorMod(tag.getInt("TurntableInput"), 4) : 2;
        channel = clampChannel(tag.getInt("Channel"));
        launchMode = LaunchRules.clampMode(tag.getInt("LaunchMode"));
        checkCooldown = 0;
        if (tag.contains("Payload")) {
            payload.setStackInSlot(0, ItemStack.parseOptional(registries, tag.getCompound("Payload")));
        }
        if (tag.contains("Rocket")) {
            rocket.setStackInSlot(0, ItemStack.parseOptional(registries, tag.getCompound("Rocket")));
        }
        pendingOutput = tag.contains("PendingOutput") ? ItemStack.parseOptional(registries, tag.getCompound("PendingOutput")) : ItemStack.EMPTY;
        pendingOutputs.clear();
        if (tag.contains("PendingOutputs")) {
            ListTag list = tag.getList("PendingOutputs", Tag.TAG_COMPOUND);
            for (Tag t : list) {
                pendingOutputs.add(ItemStack.parseOptional(registries, (CompoundTag) t));
            }
        }
        inboundFuel = Math.max(0, tag.getInt("InboundFuel"));
        inboundCargo.clear();
        if (tag.contains("InboundCargo")) {
            ListTag list = tag.getList("InboundCargo", Tag.TAG_COMPOUND);
            for (Tag t : list) {
                ItemStack stack = ItemStack.parseOptional(registries, (CompoundTag) t);
                if (!stack.isEmpty()) {
                    inboundCargo.add(stack);
                }
            }
        }
        if (h2Tank != null) {
            if (tag.contains("H2")) {
                h2Tank.readFromNBT(registries, tag.getCompound("H2"));
            }
            if (tag.contains("O2")) {
                o2Tank.readFromNBT(registries, tag.getCompound("O2"));
            }
        }
        if (fuelTank != null && tag.contains("Fuel")) {
            fuelTank.readFromNBT(registries, tag.getCompound("Fuel"));
        }
        syncedHasRocket = tag.getBoolean("HasRocket");
        suppressSync = false;
    }
}
