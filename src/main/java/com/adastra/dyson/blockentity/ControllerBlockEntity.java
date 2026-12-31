package com.adastra.dyson.blockentity;

import com.adastra.dyson.Config;
import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.block.HeavyRailBlock;
import com.adastra.dyson.menu.ControllerMenu;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.multiblock.MultiblockValidator;
import com.adastra.dyson.registry.ModBlockEntities;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.network.SyncControllerStatusPayload;
import com.adastra.dyson.util.MachineUtil;
import com.adastra.dyson.util.ModEnergyStorage;
import com.adastra.dyson.util.PayloadHolder;
import com.adastra.dyson.util.PayloadModules;
import com.adastra.dyson.world.DysonRingData;
import com.adastra.dyson.world.PayloadRouting;
import com.adastra.dyson.world.SolarStation;
import com.adastra.dyson.world.SpaceStationHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Block entity behind all ten dedicated multiblock controllers. */
public class ControllerBlockEntity extends BlockEntity implements PayloadHolder, MenuProvider {
    public static final int ENERGY_CAPACITY = 200_000;
    /** Internal buffer of the advanced laser receiver, big enough to pass 200,000,000 FE/t each tick. */
    public static final int ADVANCED_ENERGY_CAPACITY = 200_000_000;
    private static final int FUEL_TOWER_ENERGY_PER_TICK = 50;
    private static final int FUEL_TOWER_TICKS = 200;
    private static final int LAUNCH_ENERGY = 2_000;
    /** FE consumed by the launch pad per launch. */
    private static final int LAUNCH_PAD_ENERGY = 2_000;
    /** Countdown length of the launch pad in ticks (5 seconds). */
    private static final int LAUNCH_PAD_TICKS = 100;
    /** Formed turntables indexed by dimension for fast footprint lookups during payload routing. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, ControllerBlockEntity>> TURNTABLES = new java.util.HashMap<>();
    /** Orbital docking ports indexed by dimension so conveyor routing can find the owning controller. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, ControllerBlockEntity>> PORTS = new java.util.HashMap<>();
    /** Formed space station receivers indexed by dimension so cargo launch vehicles can deliver to them. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, ControllerBlockEntity>> STATION_RECEIVERS = new java.util.HashMap<>();
    /**
     * Chunk force-load reference counts per dimension/chunk for formed launch pads and station
     * receivers. They must keep ticking while the player is in another dimension (overworld pad
     * launching while the player stands on the station, station receiver accepting cargo while the
     * player is in the overworld), so their chunks are force-loaded while formed.
     */
    private static final Map<ResourceKey<Level>, Map<Long, Integer>> FORCED_CHUNKS = new java.util.HashMap<>();

    private final MultiblockType type;
    private boolean formed;
    /** True while this controller holds a forced-chunk reference for its own chunk. */
    private boolean chunkForced;
    private MultiblockValidator.Reason status = MultiblockValidator.Reason.NONE;
    private int checkCooldown;
    private int outputHintCooldown;
    private Map<HatchKind, List<BlockPos>> hatches = new EnumMap<>(HatchKind.class);

    // Internal buffer: hatches charge it through receiveInternal and recipes drain it through
    // extractInternal. External access is disabled because controllers are not energy endpoints.
    private final ModEnergyStorage energy;
    private final ItemStackHandler payload = new ItemStackHandler(1) {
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
    private final ItemStackHandler rocket = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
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

    private int progress;
    private int maxProgress = 1;
    private int activeModule = -1;
    private ItemStack pendingOutput = ItemStack.EMPTY;
    private final List<ItemStack> pendingOutputs = new ArrayList<>();
    /** Modules delivered by a cargo launch vehicle, waiting for the station receiver to emit them. */
    private final java.util.ArrayDeque<ItemStack> inboundCargo = new java.util.ArrayDeque<>();
    private FluidTank h2Tank;
    private FluidTank o2Tank;
    private FluidTank fuelTank;
    /** Turntable sides relative to controller facing: 0 = facing (back), 1 = clockwise, 2 = front (controller), 3 = counter-clockwise. */
    private int turntableInput = 2;
    private int turntableOutput = 0;
    private int turntableAngle;

    public ControllerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONTROLLER.get(), pos, state);
        this.type = state.getBlock() instanceof ControllerBlock controller ? controller.type() : MultiblockType.MAGLEV_TURNTABLE;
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
        // The fuel tower produces rocket fuel; the launch matrix and launch pad burn / dispense it.
        if (type.kind == MultiblockType.Kind.FUEL_TOWER || type.kind == MultiblockType.Kind.LAUNCH_MATRIX
                || type.kind == MultiblockType.Kind.LAUNCH_PAD) {
            fuelTank = new FluidTank(8_000, f -> f.getFluid() == ModFluids.ROCKET_FUEL.source()) {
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

    /** Formed turntable whose 7x7x1 footprint contains the given cell, or null. */
    @Nullable
    public static ControllerBlockEntity turntableContaining(Level level, BlockPos cell) {
        Map<BlockPos, ControllerBlockEntity> map = TURNTABLES.get(level.dimension());
        if (map == null || map.isEmpty()) {
            return null;
        }
        for (ControllerBlockEntity candidate : map.values()) {
            if (candidate.isRemoved() || !candidate.isFormed() || candidate.level != level) {
                continue;
            }
            BlockPos center = candidate.turntableCenter();
            int dy = cell.getY() - candidate.getBlockPos().getY();
            if (dy == 0
                    && Math.abs(cell.getX() - center.getX()) <= 3
                    && Math.abs(cell.getZ() - center.getZ()) <= 3) {
                return candidate;
            }
        }
        return null;
    }

    /** Controller owning an orbital docking port at the given position, or null. */
    @Nullable
    public static ControllerBlockEntity portOwner(Level level, BlockPos portPos) {
        Map<BlockPos, ControllerBlockEntity> map = PORTS.get(level.dimension());
        if (map == null) {
            return null;
        }
        ControllerBlockEntity owner = map.get(portPos);
        if (owner != null && (owner.isRemoved() || !owner.isFormed() || owner.level != level)) {
            return null;
        }
        return owner;
    }

    private void updateTurntableIndex() {
        if (level == null || level.isClientSide) {
            return;
        }
        Map<BlockPos, ControllerBlockEntity> map = TURNTABLES.computeIfAbsent(level.dimension(), k -> new java.util.HashMap<>());
        if (type.kind == MultiblockType.Kind.TURNTABLE && formed && !isRemoved()) {
            map.put(worldPosition, this);
        } else {
            map.remove(worldPosition);
        }
        Map<BlockPos, ControllerBlockEntity> ports = PORTS.computeIfAbsent(level.dimension(), k -> new java.util.HashMap<>());
        ports.values().removeIf(owner -> owner == this);
        if (formed && !isRemoved()) {
            for (BlockPos port : hatches.getOrDefault(HatchKind.ORBITAL_DOCKING_PORT, List.of())) {
                ports.put(port, this);
            }
        }
        Map<BlockPos, ControllerBlockEntity> receivers = STATION_RECEIVERS.computeIfAbsent(level.dimension(), k -> new java.util.HashMap<>());
        if (type.kind == MultiblockType.Kind.STATION_RECEIVER && formed && !isRemoved()) {
            receivers.put(worldPosition, this);
        } else {
            receivers.remove(worldPosition);
        }
    }

    private void removeTurntableIndex() {
        if (level == null) {
            return;
        }
        Map<BlockPos, ControllerBlockEntity> map = TURNTABLES.get(level.dimension());
        if (map != null) {
            map.remove(worldPosition, this);
        }
        Map<BlockPos, ControllerBlockEntity> ports = PORTS.get(level.dimension());
        if (ports != null) {
            ports.values().removeIf(owner -> owner == this);
        }
        Map<BlockPos, ControllerBlockEntity> receivers = STATION_RECEIVERS.get(level.dimension());
        if (receivers != null) {
            receivers.remove(worldPosition, this);
        }
    }

    /** Clears the turntable, port and station receiver indexes when the server stops. */
    public static void clearTurntableIndex() {
        TURNTABLES.clear();
        PORTS.clear();
        STATION_RECEIVERS.clear();
        FORCED_CHUNKS.clear();
    }

    /**
     * Keeps the chunk of a formed launch pad / station receiver force-loaded (entity-ticking) so
     * the cross-dimension cargo launch keeps working while no player is nearby. Reference counted
     * per chunk because several controllers can share a chunk.
     */
    private void updateChunkForce(ServerLevel level) {
        boolean want = formed && (type.kind == MultiblockType.Kind.LAUNCH_PAD
                || type.kind == MultiblockType.Kind.STATION_RECEIVER);
        if (want == chunkForced) {
            return;
        }
        long chunkKey = ChunkPos.asLong(worldPosition);
        Map<Long, Integer> counts = FORCED_CHUNKS.computeIfAbsent(level.dimension(), k -> new java.util.HashMap<>());
        int chunkX = worldPosition.getX() >> 4;
        int chunkZ = worldPosition.getZ() >> 4;
        if (want) {
            chunkForced = true;
            int next = counts.getOrDefault(chunkKey, 0) + 1;
            counts.put(chunkKey, next);
            if (next == 1) {
                level.setChunkForced(chunkX, chunkZ, true);
            }
        } else {
            chunkForced = false;
            int next = counts.getOrDefault(chunkKey, 0) - 1;
            if (next <= 0) {
                counts.remove(chunkKey);
                level.setChunkForced(chunkX, chunkZ, false);
            } else {
                counts.put(chunkKey, next);
            }
        }
    }

    /** First formed space station receiver in the given level, or null when none is built. */
    @Nullable
    public static ControllerBlockEntity findStationReceiver(ServerLevel station) {
        Map<BlockPos, ControllerBlockEntity> map = STATION_RECEIVERS.get(station.dimension());
        if (map == null || map.isEmpty()) {
            return null;
        }
        for (ControllerBlockEntity candidate : map.values()) {
            if (candidate != null && !candidate.isRemoved() && candidate.isFormed()
                    && candidate.type.kind == MultiblockType.Kind.STATION_RECEIVER && candidate.level == station) {
                return candidate;
            }
        }
        return null;
    }

    /** Queues payload modules delivered by a cargo launch vehicle; the station receiver emits them onto the belt. */
    public void enqueueRocketCargo(int payloadType, int count) {
        ItemStack template = PayloadModules.stackFor(payloadType);
        for (int i = 0; i < count; i++) {
            inboundCargo.add(template.copyWithCount(1));
        }
        setChanged();
    }

    @Override
    public void setRemoved() {
        removeTurntableIndex();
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
        if (progress > 0) {
            progress = 1;
            maxProgress = LAUNCH_PAD_TICKS;
        }
        setChanged();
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
        boolean changed = match.formed != formed || !match.reason.equals(status);
        formed = match.formed;
        status = match.reason;
        hatches = match.hatches;
        updateTurntableIndex();
        updateChunkForce(level);
        if (changed) {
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

    /** Pushes the turntable angle and formed flag to clients for the rotating disc renderer. */
    private void syncToClient() {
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
        tag.putBoolean("Formed", formed);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    private List<HatchBlockEntity> hatchesOf(HatchKind kind) {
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

    private void pullEnergy() {
        int room = energy.getMaxEnergyStored() - energy.getEnergyStored();
        if (room <= 0) {
            return;
        }
        for (HatchKind kind : List.of(HatchKind.ENERGY_INPUT)) {
            for (HatchBlockEntity hatch : hatchesOf(kind)) {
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
    }

    // ---- item helpers -------------------------------------------------------------------
    private boolean hasInputs(List<ItemStack> required) {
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

    private void takeInputs(List<ItemStack> required) {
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

    private ItemStack pushToOutputHatches(ItemStack stack) {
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
        switch (type.kind) {
            case FRAME_ASSEMBLER -> tickAssembler(serverLevel,
                    List.of(new ItemStack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 32),
                            new ItemStack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 6)),
                    new ItemStack(ModRegistry.ORBITAL_FRAME_MODULE.get()), 200, 25);
            case SAIL_ASSEMBLER -> tickAssembler(serverLevel,
                    List.of(new ItemStack(ModRegistry.LIGHTWEIGHT_SAIL_FRAME.get(), 4),
                            new ItemStack(ModRegistry.SOLAR_SAIL_MEMBRANE.get(), 4),
                            new ItemStack(ModRegistry.SAIL_ENERGY_CORE.get(), 1)),
                    new ItemStack(ModRegistry.SOLAR_SAIL_MODULE.get()), 150, 20);
            case ASSEMBLY_TABLE -> tickAssembler(serverLevel,
                    List.of(new ItemStack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 6),
                            new ItemStack(ModRegistry.HARDENED_GLASS.get(), 4),
                            new ItemStack(ModRegistry.ELECTRUM_INGOT.get(), 4),
                            new ItemStack(ModRegistry.ENDER_INGOT.get(), 2),
                            new ItemStack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 2),
                            new ItemStack(ModRegistry.ROCKET_CONTROL_CORE_ASSEMBLY_STATION.get(), 1)),
                    makeRocket(), 400, 50);
            case FUEL_TOWER -> tickFuelTower(serverLevel);
            case DECONSTRUCTOR -> tickDeconstructor(serverLevel);
            case LASER_RECEIVER -> tickLaserReceiver(serverLevel);
            case ADVANCED_LASER_RECEIVER -> tickLaserReceiver(serverLevel);
            case STATION_RECEIVER -> tickStationReceiver(serverLevel);
            case LAUNCH_MATRIX -> tickLaunchMatrix(serverLevel);
            case LAUNCH_PAD -> tickLaunchPad(serverLevel);
            case TURNTABLE -> tickTurntable(serverLevel);
        }
    }

    private ItemStack makeRocket() {
        ItemStack rocket = new ItemStack(ModRegistry.LAUNCH_VEHICLE.get());
        rocket.set(ModComponents.ROCKET_FUEL.get(), Config.ROCKET_FUEL_CAPACITY.get());
        return rocket;
    }

    private void tickAssembler(ServerLevel level, List<ItemStack> inputs, ItemStack output, int ticks, int energyPerTick) {
        if (!formed) {
            return;
        }
        pullEnergy();
        if (!pendingOutput.isEmpty()) {
            pendingOutput = pushAssemblerOutput(level, pendingOutput);
            if (!pendingOutput.isEmpty()) {
                if (--outputHintCooldown <= 0) {
                    outputHintCooldown = 40;
                    hintOutputBlocked(level);
                }
                return;
            }
            outputHintCooldown = 0;
        }
        if (progress > 0) {
            if (energy.extractInternal(energyPerTick, true) < energyPerTick) {
                return;
            }
            energy.extractInternal(energyPerTick, false);
            progress++;
            if (progress >= maxProgress) {
                progress = 0;
                maxProgress = 1;
                pendingOutput = output.copy();
                pendingOutput = pushAssemblerOutput(level, pendingOutput);
            }
            setChanged();
            return;
        }
        if (!hasInputs(inputs)) {
            return;
        }
        if (energy.extractInternal(energyPerTick, true) < energyPerTick) {
            return;
        }
        takeInputs(inputs);
        energy.extractInternal(energyPerTick, false);
        progress = 1;
        maxProgress = ticks;
        setChanged();
    }

    /**
     * Payload modules leave ONLY as physical entities through the orbital docking port onto an
     * adjacent conveyor node; they are never emitted as items. If no free conveyor node touches a
     * port the stack stays pending and is retried next tick. Non-payload outputs (the launch
     * vehicle from the assembly table) go to the item output hatches.
     */
    private ItemStack pushAssemblerOutput(ServerLevel level, ItemStack stack) {
        if (stack.isEmpty()) {
            return stack;
        }
        if (PayloadHolder.isPayload(stack)) {
            if (PayloadRouting.spawnAtPort(level, this, stack.copyWithCount(1)) != null) {
                return stack.copyWithCount(stack.getCount() - 1);
            }
            return stack;
        }
        return pushToOutputHatches(stack);
    }

    /**
     * Tells nearby players why a finished payload module cannot leave: the orbital docking port is
     * not touching a free belt node or a free turntable rim cell.
     */
    private void hintOutputBlocked(ServerLevel level) {
        Component hint = Component.translatable("message.ad_astra_dyson.assembler.output_blocked");
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                    worldPosition.getZ() + 0.5) <= 32.0 * 32.0) {
                player.displayClientMessage(hint, true);
            }
        }
    }

    private void tickFuelTower(ServerLevel level) {
        if (!formed) {
            return;
        }
        pullEnergy();
        // 1. push fuel to output hatches / neighbours
        if (fuelTank.getFluidAmount() > 0) {
            int before = fuelTank.getFluidAmount();
            FluidStack push = fuelTank.getFluid().copy();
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
                fuelTank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
            }
        }
        // 2. pull hydrogen / oxygen from fluid input hatches
        for (HatchBlockEntity hatch : hatchesOf(HatchKind.FLUID_INPUT)) {
            FluidTank source = hatch.tank();
            if (source.isEmpty()) {
                continue;
            }
            Fluid fluid = source.getFluid().getFluid();
            if (fluid == ModFluids.LIQUID_HYDROGEN.source()) {
                int space = h2Tank.getSpace();
                if (space > 0) {
                    FluidStack drained = source.drain(new FluidStack(fluid, space), IFluidHandler.FluidAction.EXECUTE);
                    if (!drained.isEmpty()) {
                        h2Tank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    }
                }
            } else if (fluid == ModFluids.LIQUID_OXYGEN.source()) {
                int space = o2Tank.getSpace();
                if (space > 0) {
                    FluidStack drained = source.drain(new FluidStack(fluid, space), IFluidHandler.FluidAction.EXECUTE);
                    if (!drained.isEmpty()) {
                        o2Tank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    }
                }
            }
        }
        // 3. recipe: 1000 mB H2 + 1000 mB O2 + 1 desh powder -> 2000 mB fuel, 200 ticks, 50 FE/t
        if (progress > 0) {
            if (energy.extractInternal(FUEL_TOWER_ENERGY_PER_TICK, true) < FUEL_TOWER_ENERGY_PER_TICK) {
                return;
            }
            energy.extractInternal(FUEL_TOWER_ENERGY_PER_TICK, false);
            progress++;
            if (progress >= maxProgress) {
                progress = 0;
                maxProgress = 1;
                fuelTank.fill(new FluidStack(ModFluids.ROCKET_FUEL.source(), 2_000), IFluidHandler.FluidAction.EXECUTE);
            }
            setChanged();
            return;
        }
        List<ItemStack> catalyst = List.of(new ItemStack(ModRegistry.DESH_POWDER.get(), 1));
        if (h2Tank.getFluidAmount() < 1_000 || o2Tank.getFluidAmount() < 1_000 || fuelTank.getSpace() < 2_000) {
            return;
        }
        if (!hasInputs(catalyst)) {
            return;
        }
        if (energy.extractInternal(FUEL_TOWER_ENERGY_PER_TICK, true) < FUEL_TOWER_ENERGY_PER_TICK) {
            return;
        }
        h2Tank.drain(1_000, IFluidHandler.FluidAction.EXECUTE);
        o2Tank.drain(1_000, IFluidHandler.FluidAction.EXECUTE);
        takeInputs(catalyst);
        energy.extractInternal(FUEL_TOWER_ENERGY_PER_TICK, false);
        progress = 1;
        maxProgress = FUEL_TOWER_TICKS;
        setChanged();
    }

    private void tickDeconstructor(ServerLevel level) {
        if (!formed) {
            return;
        }
        pullEnergy();
        if (!pendingOutputs.isEmpty()) {
            pushPendingOutputs();
            if (!pendingOutputs.isEmpty()) {
                return;
            }
        }
        if (progress > 0) {
            if (energy.extractInternal(20, true) < 20) {
                return;
            }
            energy.extractInternal(20, false);
            progress++;
            if (progress >= maxProgress) {
                progress = 0;
                maxProgress = 1;
                if (activeModule == 0) {
                    pendingOutputs.add(new ItemStack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 24));
                    pendingOutputs.add(new ItemStack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 4));
                } else if (activeModule == 1) {
                    pendingOutputs.add(new ItemStack(ModRegistry.LIGHTWEIGHT_SAIL_FRAME.get(), 2));
                    pendingOutputs.add(new ItemStack(ModRegistry.SOLAR_SAIL_MEMBRANE.get(), 2));
                }
                activeModule = -1;
                pushPendingOutputs();
            }
            setChanged();
            return;
        }
        if (energy.extractInternal(20, true) < 20) {
            return;
        }
        // Modules only enter the deconstructor as physical entities delivered by the conveyor
        // (stored into payload[0] by acceptPayload); there is no item-slot / item-hatch input.
        if (!payload.getStackInSlot(0).isEmpty()) {
            ItemStack fromPort = payload.extractItem(0, 1, false);
            int module = PayloadModules.typeOf(fromPort);
            if (module >= 0) {
                energy.extractInternal(20, false);
                activeModule = module;
                progress = 1;
                maxProgress = 100;
                setChanged();
                return;
            }
            payload.insertItem(0, fromPort, false);
        }
    }

    private void pushPendingOutputs() {
        for (int i = pendingOutputs.size() - 1; i >= 0; i--) {
            ItemStack remaining = pushToOutputHatches(pendingOutputs.get(i));
            if (remaining.isEmpty()) {
                pendingOutputs.remove(i);
            } else {
                pendingOutputs.set(i, remaining);
            }
        }
    }

    /**
     * Laser receiver: draws its share of the Dyson rings' shared FE/t budget into the internal
     * buffer (so the GUI energy bar reflects stored power) and pushes it to the energy output
     * hatch and any accepting neighbour. When the buffer is full no budget is requested, so idle
     * receivers never waste ring output.
     */
    /** FE/t cap of a laser receiver of the given kind, before efficiency is applied. */
    public static int receiverMaxOutput(MultiblockType.Kind kind) {
        return kind == MultiblockType.Kind.ADVANCED_LASER_RECEIVER
                ? Config.ADVANCED_LASER_RECEIVER_MAX_OUTPUT.get()
                : Config.LASER_RECEIVER_MAX_OUTPUT.get();
    }

    private int receiverMaxOutput() {
        return receiverMaxOutput(type.kind);
    }

    private void tickLaserReceiver(ServerLevel level) {
        if (!formed) {
            return;
        }
        float efficiency = DysonRingData.receiverEfficiency(level, worldPosition, type.height);
        if (efficiency <= 0.0F) {
            return;
        }
        int cap = (int) Math.floor(receiverMaxOutput() * efficiency);
        int room = energy.getMaxEnergyStored() - energy.getEnergyStored();
        if (room > 0) {
            int granted = DysonRingData.get(level).requestPower(level, Math.min(cap, room));
            if (granted > 0) {
                energy.receiveInternal(granted, false);
            }
        }
        int stored = energy.getEnergyStored();
        if (stored <= 0) {
            return;
        }
        int remaining = stored;
        for (HatchBlockEntity hatch : hatchesOf(HatchKind.ENERGY_OUTPUT)) {
            if (remaining <= 0) {
                break;
            }
            int moved = hatch.energy().receiveInternal(remaining, false);
            if (moved > 0) {
                energy.extractInternal(moved, false);
                remaining -= moved;
            }
        }
        for (Direction dir : Direction.values()) {
            if (remaining <= 0) {
                break;
            }
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK,
                    worldPosition.relative(dir), dir.getOpposite());
            if (target != null && target.canReceive()) {
                int moved = target.receiveEnergy(remaining, false);
                if (moved > 0) {
                    energy.extractInternal(moved, false);
                    remaining -= moved;
                }
            }
        }
    }

    private void tickStationReceiver(ServerLevel level) {
        if (!formed) {
            return;
        }
        pullEnergy();
        if (payload.getStackInSlot(0).isEmpty() && !inboundCargo.isEmpty()) {
            payload.setStackInSlot(0, inboundCargo.poll());
            setChanged();
        }
        if (payload.getStackInSlot(0).isEmpty()) {
            for (HatchBlockEntity hatch : hatchesOf(HatchKind.ITEM_INPUT)) {
                ItemStackHandler handler = hatch.items();
                for (int i = 0; i < handler.getSlots(); i++) {
                    ItemStack slot = handler.getStackInSlot(i);
                    if (PayloadHolder.isPayload(slot)) {
                        payload.setStackInSlot(0, handler.extractItem(i, 1, false));
                        break;
                    }
                }
                if (!payload.getStackInSlot(0).isEmpty()) {
                    break;
                }
            }
        }
        ItemStack stack = payload.getStackInSlot(0);
        if (stack.isEmpty()) {
            return;
        }
        if (!portPositions().isEmpty()) {
            if (PayloadRouting.spawnAtPort(level, this, stack.copyWithCount(1)) != null) {
                payload.setStackInSlot(0, stack.copyWithCount(stack.getCount() - 1));
                setChanged();
            }
            return;
        }
        for (Direction dir : Direction.values()) {
            BlockPos next = worldPosition.relative(dir);
            if (level.getBlockState(next).getBlock() instanceof HeavyRailBlock
                    && !PayloadRouting.isNodeOccupied(level, next)) {
                if (PayloadRouting.spawnOnNode(level, next, stack.copy()) != null) {
                    payload.setStackInSlot(0, ItemStack.EMPTY);
                    setChanged();
                    break;
                }
            }
        }
    }

    /**
     * The launch matrix is fed only by physical payload entities on the conveyor: the routing
     * calls {@link #acceptPayload(ItemStack)}, which pays the FE and rocket fuel and deploys the
     * module straight into the Dyson ring. This tick keeps the internal energy buffer topped up
     * from energy hatches and pulls rocket fuel from fluid input hatches.
     */
    private void tickLaunchMatrix(ServerLevel level) {
        if (!formed) {
            return;
        }
        pullEnergy();
        if (fuelTank != null && fuelTank.getSpace() > 0) {
            for (HatchBlockEntity hatch : hatchesOf(HatchKind.FLUID_INPUT)) {
                FluidTank source = hatch.tank();
                if (source.isEmpty() || source.getFluid().getFluid() != ModFluids.ROCKET_FUEL.source()) {
                    continue;
                }
                int space = fuelTank.getSpace();
                if (space <= 0) {
                    break;
                }
                FluidStack drained = source.drain(new FluidStack(source.getFluid().getFluid(), space),
                        IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty()) {
                    fuelTank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
    }

    /**
     * The launch pad loads and launches the docked launch vehicle. It pulls rocket fuel from the
     * fluid input hatch into its own tank and tops up the docked vehicle, accepts a vehicle from
     * the item input hatch (or a right-click / the GUI slot), loads payload modules delivered by
     * the conveyor through the back 3x3 orbital docking port (or module items from the item input
     * hatch / a right-click) straight into the vehicle, and once the vehicle carries cargo with
     * enough fuel it counts down and delivers the cargo to the space station receiving module.
     */
    private void tickLaunchPad(ServerLevel level) {
        if (!formed) {
            if (progress != 0 || maxProgress != 1) {
                progress = 0;
                maxProgress = 1;
                setChanged();
            }
            return;
        }
        pullEnergy();
        // 1. rocket fuel from the fluid input hatch into the pad tank.
        if (fuelTank != null && fuelTank.getSpace() > 0) {
            for (HatchBlockEntity hatch : hatchesOf(HatchKind.FLUID_INPUT)) {
                FluidTank source = hatch.tank();
                if (source.isEmpty() || source.getFluid().getFluid() != ModFluids.ROCKET_FUEL.source()) {
                    continue;
                }
                int space = fuelTank.getSpace();
                if (space <= 0) {
                    break;
                }
                FluidStack drained = source.drain(new FluidStack(source.getFluid().getFluid(), space),
                        IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty()) {
                    fuelTank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }
        // 2. take a launch vehicle from the item input hatch when the pad is empty.
        if (rocket.getStackInSlot(0).isEmpty()) {
            for (HatchBlockEntity hatch : hatchesOf(HatchKind.ITEM_INPUT)) {
                ItemStackHandler handler = hatch.items();
                for (int i = 0; i < handler.getSlots(); i++) {
                    ItemStack slot = handler.getStackInSlot(i);
                    if (slot.is(ModRegistry.LAUNCH_VEHICLE.get())) {
                        rocket.setStackInSlot(0, handler.extractItem(i, 1, false));
                        break;
                    }
                }
                if (!rocket.getStackInSlot(0).isEmpty()) {
                    break;
                }
            }
        }
        // 2b. load payload module items from the item input hatch into the docked vehicle.
        if (!rocket.getStackInSlot(0).isEmpty()) {
            for (HatchBlockEntity hatch : hatchesOf(HatchKind.ITEM_INPUT)) {
                ItemStackHandler handler = hatch.items();
                for (int i = 0; i < handler.getSlots(); i++) {
                    ItemStack slot = handler.getStackInSlot(i);
                    if (!canLoadIntoRocket(slot)) {
                        continue;
                    }
                    ItemStack taken = handler.extractItem(i, 1, false);
                    if (!taken.isEmpty()) {
                        ItemStack leftover = acceptPayload(taken);
                        if (!leftover.isEmpty()) {
                            // The vehicle stopped accepting (should not happen after the check above);
                            // return the module to the hatch instead of voiding it.
                            ItemStack back = handler.insertItem(i, leftover, false);
                            if (!back.isEmpty()) {
                                Containers.dropItemStack(level, worldPosition.getX() + 0.5,
                                        worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5, back);
                            }
                        }
                    }
                }
            }
        }
        // 3. refuel the docked launch vehicle from the pad tank.
        ItemStack stack = rocket.getStackInSlot(0);
        if (!stack.isEmpty() && fuelTank != null && fuelTank.getFluidAmount() > 0) {
            int capacity = Config.ROCKET_FUEL_CAPACITY.get();
            int fuel = stack.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0);
            if (fuel < capacity) {
                int transfer = Math.min(capacity - fuel, fuelTank.getFluidAmount());
                if (transfer > 0) {
                    fuelTank.drain(transfer, IFluidHandler.FluidAction.EXECUTE);
                    stack.set(ModComponents.ROCKET_FUEL.get(), fuel + transfer);
                    rocket.setStackInSlot(0, stack);
                }
            }
        }
        // 4. countdown: abort if the vehicle or its cargo disappears, otherwise launch at the end.
        if (progress > 0) {
            if (stack.isEmpty() || stack.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0) == 0) {
                progress = 0;
                maxProgress = 1;
                setChanged();
                return;
            }
            progress++;
            if (progress < maxProgress) {
                setChanged();
                return;
            }
            progress = 0;
            maxProgress = 1;
            if (energy.getEnergyStored() >= LAUNCH_PAD_ENERGY
                    && SpaceStationHelper.check(level, stack) == SpaceStationHelper.LaunchResult.OK) {
                int cargoCode = stack.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
                if (SpaceStationHelper.launch(level, stack) == SpaceStationHelper.LaunchResult.OK) {
                    energy.extractInternal(LAUNCH_PAD_ENERGY, false);
                    rocket.setStackInSlot(0, stack);
                    playLaunchEffects(level);
                    Component message = SpaceStationHelper.launchedMessage(cargoCode);
                    for (ServerPlayer player : level.players()) {
                        if (player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5,
                                worldPosition.getZ() + 0.5) <= 48.0 * 48.0) {
                            player.displayClientMessage(message, true);
                        }
                    }
                }
            }
            setChanged();
            return;
        }
        // 5. start the countdown once the docked vehicle is loaded and everything is ready.
        if (stack.isEmpty() || energy.getEnergyStored() < LAUNCH_PAD_ENERGY
                || SpaceStationHelper.check(level, stack) != SpaceStationHelper.LaunchResult.OK) {
            return;
        }
        progress = 1;
        maxProgress = LAUNCH_PAD_TICKS;
        setChanged();
    }

    /** Smoke, flame and firework particles plus a rocket launch sound when the pad lifts off. */
    private void playLaunchEffects(ServerLevel level) {
        double x = worldPosition.getX() + 0.5;
        double y = worldPosition.getY() + 1.0;
        double z = worldPosition.getZ() + 0.5;
        level.playSound(null, x, y, z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 2.0F, 0.7F);
        for (int i = 0; i < 20; i++) {
            double ox = (level.random.nextDouble() - 0.5) * 2.4;
            double oz = (level.random.nextDouble() - 0.5) * 2.4;
            double oy = level.random.nextDouble() * 3.0;
            level.sendParticles(ParticleTypes.LARGE_SMOKE, x + ox, y + oy, z + oz, 1, 0.0, 0.04, 0.0, 0.01);
            level.sendParticles(ParticleTypes.FLAME, x + ox * 0.5, y + oy * 0.5, z + oz * 0.5, 1, 0.0, 0.02, 0.0, 0.005);
        }
        level.sendParticles(ParticleTypes.FIREWORK, x, y + 2.5, z, 24, 0.5, 0.5, 0.5, 0.08);
    }

    private void tickTurntable(ServerLevel level) {
        if (!formed) {
            return;
        }
        pullEnergy();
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
        setChanged();
        syncToClient();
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
                case 5 -> launchPadStatus(serverLevel, stack);
                default -> 0;
            };
        }
        return 0;
    }

    /**
     * Launch pad status shown in the GUI: 0 no vehicle, 1 ready, 2 no cargo, 3 wrong dimension,
     * 4 space station not loaded, 5 not enough fuel, 6 no station receiving module.
     */
    private static int launchPadStatus(ServerLevel level, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        return switch (SpaceStationHelper.check(level, stack)) {
            case OK -> 1;
            case NO_CARGO -> 2;
            case WRONG_DIMENSION -> 3;
            case NO_STATION -> 4;
            case NO_FUEL -> 5;
            case NO_RECEIVER -> 6;
        };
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
        removeTurntableIndex();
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
        tag.putInt("TurntableAngle", turntableAngle);
        tag.putInt("TurntableInput", turntableInput);
        tag.putInt("TurntableOutput", turntableOutput);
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
        energy.setEnergy(tag.getInt("Energy"));
        progress = tag.getInt("Progress");
        maxProgress = Math.max(1, tag.getInt("MaxProgress"));
        activeModule = tag.getInt("ActiveModule");
        formed = tag.getBoolean("Formed");
        turntableAngle = Math.floorMod(tag.getInt("TurntableAngle"), 360);
        if (tag.contains("TurntableOutput")) {
            turntableOutput = Math.floorMod(tag.getInt("TurntableOutput"), 4);
            turntableAngle = turntableOutput * 90;
        } else {
            turntableOutput = (turntableAngle / 90) % 4;
        }
        turntableInput = tag.contains("TurntableInput") ? Math.floorMod(tag.getInt("TurntableInput"), 4) : 2;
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
    }
}
