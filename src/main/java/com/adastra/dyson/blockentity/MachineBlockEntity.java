package com.adastra.dyson.blockentity;

import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.MachineMenu;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.recipe.CrushingRecipe;
import com.adastra.dyson.recipe.ProcessTable;
import com.adastra.dyson.registry.ModBlockEntities;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.MachineUtil;
import com.adastra.dyson.util.ModEnergyStorage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * Block entity for the five single-block machines: frame cutting machine, lava furnace (melter),
 * fluid transposer (filler), electrolyzer and crusher.
 *
 * <p>This class owns the shared machine state (items, energy, tanks, progress, persistence,
 * capabilities, menu and right-click handling). Per-kind ticking lives in the {@link MachineLogic}
 * implementations ({@code FrameCutterLogic}, {@code LavaFurnaceLogic}, {@code FluidTransposerLogic},
 * {@code ElectrolyzerLogic}, {@code CrusherLogic}); every recipe number comes from
 * {@link ProcessTable}, which is also what JEI/EMI display.</p>
 */
public class MachineBlockEntity extends BlockEntity implements MenuProvider {
    public static final int ENERGY_CAPACITY = 50_000;
    public static final int ENERGY_RECEIVE = 2_000;

    /**
     * Crushing recipes of the level's recipe manager, cached per {@link RecipeManager} instance.
     * Previously the whole crafting recipe list was walked on every crusher tick and every menu
     * slot check; the cache is rebuilt automatically when the recipe manager is replaced
     * (datapack reload, or client vs. integrated-server recipe manager).
     */
    private static final Map<RecipeManager, List<CrushingRecipe>> CRUSHING_CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    public static List<CrushingRecipe> crushingRecipes(Level level) {
        RecipeManager manager = level.getRecipeManager();
        synchronized (CRUSHING_CACHE) {
            List<CrushingRecipe> cached = CRUSHING_CACHE.get(manager);
            if (cached == null) {
                List<CrushingRecipe> list = new ArrayList<>();
                for (RecipeHolder<CraftingRecipe> holder : manager.getAllRecipesFor(RecipeType.CRAFTING)) {
                    if (holder.value() instanceof CrushingRecipe crushing) {
                        list.add(crushing);
                    }
                }
                cached = List.copyOf(list);
                CRUSHING_CACHE.put(manager, cached);
            }
            return cached;
        }
    }

    /** First crushing recipe (data-driven {@code ad_astra_dyson:crushing}) whose ingredient matches the stack. */
    @Nullable
    public static CrushingRecipe findCrushingRecipe(@Nullable Level level, ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return null;
        }
        for (CrushingRecipe crushing : crushingRecipes(level)) {
            if (crushing.ingredient().test(stack)) {
                return crushing;
            }
        }
        return null;
    }

    /** True for any item the fluid transposer can accept: fill recipe inputs and its own fluid buckets. */
    public static boolean isTransposerInput(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        for (ProcessTable.FillRecipe recipe : ProcessTable.fillRecipes()) {
            if (recipe.matchesInput(stack)) {
                return true;
            }
        }
        for (var empty : ProcessTable.emptyRecipes()) {
            if (stack.is(empty.itemInputs().get(0).getItem())) {
                return true;
            }
        }
        return false;
    }

    // ---- state ---------------------------------------------------------------------
    private final MachineBlock.Kind kind;
    private final MachineLogic logic;
    final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0;
        }
    };
    final ModEnergyStorage energy = new ModEnergyStorage(ENERGY_CAPACITY, ENERGY_RECEIVE, ENERGY_RECEIVE)
            .external(true, false)
            .onChange(this::setChanged);
    FluidTank tankA;
    FluidTank tankB;
    FluidTank tankC;
    int progress;
    int maxProgress = 1;
    int activeMelt = -1;
    int activeFill = -1;
    boolean activeEmpty = false;
    int pendingFluidAmount;
    Fluid pendingFluid;
    ItemStack pendingOutput = ItemStack.EMPTY;
    ItemStack crushResult = ItemStack.EMPTY;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MACHINE.get(), pos, state);
        this.kind = state.getBlock() instanceof MachineBlock machine ? machine.kind() : MachineBlock.Kind.FRAME_CUTTER;
        this.logic = switch (kind) {
            case FRAME_CUTTER -> new FrameCutterLogic();
            case LAVA_FURNACE -> new LavaFurnaceLogic();
            case FLUID_TRANSPOSER -> new FluidTransposerLogic();
            case ELECTROLYZER -> new ElectrolyzerLogic();
            case CRUSHER -> new CrusherLogic();
        };
        initTanks();
    }

    private FluidTank makeTank(int capacity, Predicate<FluidStack> validator) {
        return new FluidTank(capacity, validator) {
            @Override
            protected void onContentsChanged() {
                setChanged();
            }
        };
    }

    private void initTanks() {
        switch (kind) {
            case LAVA_FURNACE -> tankA = makeTank(8_000, f -> true);
            case FLUID_TRANSPOSER -> tankA = makeTank(4_000, f -> true);
            case ELECTROLYZER -> {
                tankA = makeTank(4_000, f -> f.getFluid() == Fluids.WATER);
                tankB = makeTank(4_000, f -> f.getFluid() == ModFluids.LIQUID_HYDROGEN.source());
                tankC = makeTank(4_000, f -> f.getFluid() == ModFluids.LIQUID_OXYGEN.source());
            }
            default -> {
            }
        }
    }

    public MachineBlock.Kind kind() {
        return kind;
    }

    public ItemStackHandler items() {
        return items;
    }

    public ModEnergyStorage energy() {
        return energy;
    }

    @Nullable
    public FluidTank tankA() {
        return tankA;
    }

    @Nullable
    public FluidTank tankB() {
        return tankB;
    }

    @Nullable
    public FluidTank tankC() {
        return tankC;
    }

    @Nullable
    public IItemHandler getItemHandler() {
        return items;
    }

    @Nullable
    public IEnergyStorage getEnergyHandler() {
        return energy;
    }

    @Nullable
    public IFluidHandler getFluidHandler(net.minecraft.core.Direction side) {
        if (kind == MachineBlock.Kind.ELECTROLYZER) {
            // side == null (internal / right click): expose input tank first.
            return new IFluidHandler() {
                @Override
                public int getTanks() {
                    return 3;
                }

                @Override
                public FluidStack getFluidInTank(int t) {
                    return t == 0 ? tankA.getFluid() : t == 1 ? tankB.getFluid() : tankC.getFluid();
                }

                @Override
                public int getTankCapacity(int t) {
                    return switch (t) {
                        case 0 -> tankA.getCapacity();
                        case 1 -> tankB.getCapacity();
                        default -> tankC.getCapacity();
                    };
                }

                @Override
                public boolean isFluidValid(int t, FluidStack stack) {
                    return t == 0 && stack.getFluid() == Fluids.WATER;
                }

                @Override
                public int fill(FluidStack resource, FluidAction action) {
                    return resource.getFluid() == Fluids.WATER ? tankA.fill(resource, action) : 0;
                }

                @Override
                public FluidStack drain(FluidStack resource, FluidAction action) {
                    if (resource.getFluid() == ModFluids.LIQUID_HYDROGEN.source()) {
                        return tankB.drain(resource, action);
                    }
                    if (resource.getFluid() == ModFluids.LIQUID_OXYGEN.source()) {
                        return tankC.drain(resource, action);
                    }
                    return FluidStack.EMPTY;
                }

                @Override
                public FluidStack drain(int maxDrain, FluidAction action) {
                    if (!tankB.isEmpty()) {
                        return tankB.drain(maxDrain, action);
                    }
                    return tankC.drain(maxDrain, action);
                }
            };
        }
        return tankA;
    }

    // ---- ticking -------------------------------------------------------------------
    public void serverTick() {
        if (level == null || level.isClientSide) {
            return;
        }
        logic.tick(this);
    }

    /** Pushes the output slot's stack into adjacent inventories. */
    void pushOutputItems() {
        ItemStack out = items.getStackInSlot(1);
        if (!out.isEmpty()) {
            ItemStack remaining = MachineUtil.insertIntoNeighbors(level, worldPosition, out);
            if (remaining.getCount() != out.getCount()) {
                items.setStackInSlot(1, remaining);
            }
        }
    }

    /** Pulls fluid from adjacent fluid handlers into the given tank. */
    void pullFluidFromNeighbors(FluidTank tank) {
        if (tank.getFluidAmount() >= tank.getCapacity()) {
            return;
        }
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
            IFluidHandler other = level.getCapability(Capabilities.FluidHandler.BLOCK,
                    worldPosition.relative(dir), dir.getOpposite());
            if (other == null || other == tank) {
                continue;
            }
            FluidStack simulated = other.drain(tank.getCapacity() - tank.getFluidAmount(),
                    IFluidHandler.FluidAction.SIMULATE);
            if (simulated.isEmpty() || !tank.isFluidValid(simulated)) {
                continue;
            }
            int accepted = tank.fill(simulated, IFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            FluidStack drained = other.drain(new FluidStack(simulated.getFluid(), accepted),
                    IFluidHandler.FluidAction.EXECUTE);
            if (!drained.isEmpty()) {
                tank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    /** Pushes up to {@code max} mB from the tank to adjacent fluid handlers. */
    void pushTank(FluidTank tank, int max) {
        if (tank.getFluidAmount() <= 0) {
            return;
        }
        FluidStack toPush = new FluidStack(tank.getFluid().getFluid(), Math.min(max, tank.getFluidAmount()));
        FluidStack left = MachineUtil.pushFluidToNeighbors(level, worldPosition, toPush);
        int moved = toPush.getAmount() - left.getAmount();
        if (moved > 0) {
            tank.drain(moved, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    // ---- player interaction ----------------------------------------------------------
    /**
     * Quick right-click handling with a non-empty hand. Returns {@code true} when the held item
     * was consumed by a valid quick transfer (item inserted or fluid moved); returns {@code false}
     * for an invalid item so the machine opens its GUI instead.
     */
    public boolean onPlayerUse(ServerPlayer player, ItemStack held, InteractionHand hand) {
        if (held.isEmpty()) {
            return false;
        }
        return switch (kind) {
            case FRAME_CUTTER -> held.is(ModRegistry.SPECIAL_STEEL_BLOCK.get().asItem())
                    && insertHeld(player, held, hand);
            case LAVA_FURNACE -> FluidUtil.interactWithFluidHandler(player, hand, tankA)
                    || (isMeltInput(held) && insertHeld(player, held, hand));
            case FLUID_TRANSPOSER -> FluidUtil.interactWithFluidHandler(player, hand, tankA)
                    || (isTransposerInput(held) && insertHeld(player, held, hand));
            case ELECTROLYZER -> FluidUtil.interactWithFluidHandler(player, hand, tankA)
                    || (held.is(Items.BUCKET) && FluidUtil.interactWithFluidHandler(player, hand, tankB))
                    || (held.is(Items.BUCKET) && FluidUtil.interactWithFluidHandler(player, hand, tankC))
                    || ((held.is(Items.ICE) || held.is(Items.PACKED_ICE)) && insertHeld(player, held, hand));
            case CRUSHER -> findCrushingRecipe(level, held) != null && insertHeld(player, held, hand);
        };
    }

    private static boolean isMeltInput(ItemStack stack) {
        for (ProcessTable.MeltRecipe recipe : ProcessTable.meltRecipes()) {
            if (stack.is(recipe.input())) {
                return true;
            }
        }
        return false;
    }

    private boolean insertHeld(ServerPlayer player, ItemStack held, InteractionHand hand) {
        int before = held.getCount();
        ItemStack remainder = ItemHandlerHelper.insertItem(items, held, false);
        player.setItemInHand(hand, remainder);
        return remainder.getCount() != before;
    }

    // ---- menu ----------------------------------------------------------------------------
    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MachineMenu(id, inventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(worldPosition);
        buf.writeVarInt(kind.ordinal());
    }

    /**
     * Live view of the machine state, synced to the open menu by {@code ContainerData} slots.
     * Values are 32-bit and go through {@link PackedData#pack} because vanilla data slots only
     * carry 16 bits (the 50,000 FE buffer would otherwise arrive truncated on the client).
     */
    public ContainerData containerData() {
        return PackedData.pack(new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case GuiLayout.M_ENERGY -> energy.getEnergyStored();
                    case GuiLayout.M_MAX_ENERGY -> energy.getMaxEnergyStored();
                    case GuiLayout.M_PROGRESS -> progress;
                    case GuiLayout.M_MAX_PROGRESS -> maxProgress;
                    case GuiLayout.M_TANK_A -> tankA == null ? 0 : tankA.getFluidAmount();
                    case GuiLayout.M_TANK_A_CAP -> tankA == null ? 0 : tankA.getCapacity();
                    case GuiLayout.M_TANK_A_FLUID -> fluidId(tankA);
                    case GuiLayout.M_TANK_B -> tankB == null ? 0 : tankB.getFluidAmount();
                    case GuiLayout.M_TANK_B_FLUID -> fluidId(tankB);
                    case GuiLayout.M_TANK_C -> tankC == null ? 0 : tankC.getFluidAmount();
                    case GuiLayout.M_TANK_C_FLUID -> fluidId(tankC);
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return GuiLayout.M_DATA_COUNT;
            }
        });
    }

    private static int fluidId(@Nullable FluidTank tank) {
        return tank == null || tank.isEmpty() ? -1 : BuiltInRegistries.FLUID.getId(tank.getFluid().getFluid());
    }

    // ---- persistence -------------------------------------------------------------------
    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("Items", items.serializeNBT(registries));
        tag.putInt("Energy", energy.getEnergyStored());
        tag.putInt("Progress", progress);
        tag.putInt("MaxProgress", maxProgress);
        tag.putInt("ActiveMelt", activeMelt);
        tag.putInt("ActiveFill", activeFill);
        tag.putBoolean("ActiveEmpty", activeEmpty);
        tag.putInt("PendingAmount", pendingFluidAmount);
        if (pendingFluid != null) {
            tag.putString("PendingFluid", BuiltInRegistries.FLUID.getKey(pendingFluid).toString());
        }
        if (!pendingOutput.isEmpty()) {
            tag.put("PendingOutput", pendingOutput.save(registries));
        }
        if (!crushResult.isEmpty()) {
            tag.put("CrushResult", crushResult.save(registries));
        }
        saveTank(tag, "TankA", tankA, registries);
        saveTank(tag, "TankB", tankB, registries);
        saveTank(tag, "TankC", tankC, registries);
    }

    private static void saveTank(CompoundTag tag, String key, @Nullable FluidTank tank, HolderLookup.Provider registries) {
        if (tank != null) {
            tag.put(key, tank.writeToNBT(registries, new CompoundTag()));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Items")) {
            items.deserializeNBT(registries, tag.getCompound("Items"));
        }
        energy.setEnergy(tag.getInt("Energy"));
        progress = tag.getInt("Progress");
        maxProgress = Math.max(1, tag.getInt("MaxProgress"));
        activeMelt = tag.getInt("ActiveMelt");
        activeFill = tag.getInt("ActiveFill");
        activeEmpty = tag.getBoolean("ActiveEmpty");
        pendingFluidAmount = tag.getInt("PendingAmount");
        if (tag.contains("PendingFluid")) {
            pendingFluid = BuiltInRegistries.FLUID.get(
                    net.minecraft.resources.ResourceLocation.parse(tag.getString("PendingFluid")));
        }
        pendingOutput = tag.contains("PendingOutput") ? ItemStack.parseOptional(registries, tag.getCompound("PendingOutput")) : ItemStack.EMPTY;
        crushResult = tag.contains("CrushResult") ? ItemStack.parseOptional(registries, tag.getCompound("CrushResult")) : ItemStack.EMPTY;
        loadTank(tag, "TankA", tankA, registries);
        loadTank(tag, "TankB", tankB, registries);
        loadTank(tag, "TankC", tankC, registries);
    }

    private static void loadTank(CompoundTag tag, String key, @Nullable FluidTank tank, HolderLookup.Provider registries) {
        if (tank != null && tag.contains(key)) {
            tank.readFromNBT(registries, tag.getCompound(key));
        }
    }
}
