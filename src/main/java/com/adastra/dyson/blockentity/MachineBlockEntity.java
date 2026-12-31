package com.adastra.dyson.blockentity;

import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.MachineMenu;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.recipe.CrushingRecipe;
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
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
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

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Block entity for the five single-block machines:
 * frame cutting machine, lava furnace (melter), fluid transposer (filler) and electrolyzer.
 */
public class MachineBlockEntity extends BlockEntity implements MenuProvider {
    public static final int ENERGY_CAPACITY = 50_000;
    public static final int ENERGY_RECEIVE = 2_000;

    // ---- recipe tables -------------------------------------------------------------
    public record MeltRecipe(Item input, Supplier<Fluid> fluid, int amount, int ticks, int energyPerTick) {
    }

    public record FillRecipe(Predicate<ItemStack> input, Predicate<FluidStack> fluid, int amount,
                             Supplier<Item> output, int ticks, int energyPerTick) {
    }

    private static List<MeltRecipe> meltRecipes;

    public static List<MeltRecipe> meltRecipes() {
        if (meltRecipes == null) {
            meltRecipes = List.of(
                    new MeltRecipe(Items.REDSTONE_BLOCK, () -> ModFluids.MOLTEN_REDSTONE.source(), 900, 100, 20),
                    new MeltRecipe(Items.ENDER_PEARL, () -> ModFluids.RESONANT_ENDER.source(), 250, 100, 20),
                    new MeltRecipe(ModRegistry.CRYOTHEUM_POWDER.get(), () -> ModFluids.CRYOTHEUM_SOLUTION.source(), 500, 80, 20),
                    new MeltRecipe(ModRegistry.CRYOTHEUM.get(), () -> ModFluids.SUPERCOLD_CRYOTHEUM.source(), 1000, 100, 20));
        }
        return meltRecipes;
    }

    private static List<FillRecipe> fillRecipes;

    public static List<FillRecipe> fillRecipes() {
        if (fillRecipes == null) {
            List<FillRecipe> list = new java.util.ArrayList<>();
            // Empty bucket + 1000 mB of any mod fluid -> the matching bucket.
            addBucketRecipe(list, () -> ModFluids.MOLTEN_REDSTONE);
            addBucketRecipe(list, () -> ModFluids.RESONANT_ENDER);
            addBucketRecipe(list, () -> ModFluids.CRYOTHEUM_SOLUTION);
            addBucketRecipe(list, () -> ModFluids.SUPERCOLD_CRYOTHEUM);
            addBucketRecipe(list, () -> ModFluids.LIQUID_HYDROGEN);
            addBucketRecipe(list, () -> ModFluids.LIQUID_OXYGEN);
            addBucketRecipe(list, () -> ModFluids.ROCKET_FUEL);
            // Empty pipe shells + molten fluid -> filled pipes.
            list.add(new FillRecipe(s -> s.is(ModRegistry.REDSTONE_ENERGY_PIPE_EMPTY.get().asItem()),
                    f -> f.getFluid() == ModFluids.MOLTEN_REDSTONE.source(), 200,
                    () -> ModRegistry.REDSTONE_ENERGY_PIPE.get().asItem(), 40, 10));
            list.add(new FillRecipe(s -> s.is(ModRegistry.CRYO_INFUSED_ENERGY_PIPE_EMPTY.get().asItem()),
                    f -> f.getFluid() == ModFluids.CRYOTHEUM_SOLUTION.source()
                            || f.getFluid() == ModFluids.SUPERCOLD_CRYOTHEUM.source(), 500,
                    () -> ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get().asItem(), 40, 10));
            fillRecipes = List.copyOf(list);
        }
        return fillRecipes;
    }

    private static void addBucketRecipe(List<FillRecipe> list, Supplier<ModFluids.Entry> entry) {
        list.add(new FillRecipe(s -> s.is(Items.BUCKET), f -> f.getFluid() == entry.get().source(), 1000,
                () -> entry.get().bucketItem(), 20, 10));
    }

    /** First crushing recipe (data-driven {@code ad_astra_dyson:crushing}) whose ingredient matches the stack. */
    @Nullable
    public static CrushingRecipe findCrushingRecipe(@Nullable Level level, ItemStack stack) {
        if (level == null || stack.isEmpty()) {
            return null;
        }
        for (RecipeHolder<CraftingRecipe> holder : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            if (holder.value() instanceof CrushingRecipe crushing && crushing.ingredient().test(stack)) {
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
        for (FillRecipe recipe : fillRecipes()) {
            if (recipe.input().test(stack)) {
                return true;
            }
        }
        for (ModFluids.Entry entry : ModFluids.ALL.values()) {
            if (stack.is(entry.bucketItem())) {
                return true;
            }
        }
        return false;
    }

    // ---- state ---------------------------------------------------------------------
    private final MachineBlock.Kind kind;
    private final ItemStackHandler items = new ItemStackHandler(2) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0;
        }
    };
    private final ModEnergyStorage energy = new ModEnergyStorage(ENERGY_CAPACITY, ENERGY_RECEIVE, ENERGY_RECEIVE)
            .external(true, false)
            .onChange(this::setChanged);
    private FluidTank tankA;
    private FluidTank tankB;
    private FluidTank tankC;
    private int progress;
    private int maxProgress = 1;
    private int activeMelt = -1;
    private int activeFill = -1;
    private boolean activeEmpty = false;
    private int pendingFluidAmount;
    private Fluid pendingFluid;
    private ItemStack pendingOutput = ItemStack.EMPTY;
    private ItemStack crushResult = ItemStack.EMPTY;

    public MachineBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MACHINE.get(), pos, state);
        this.kind = state.getBlock() instanceof MachineBlock machine ? machine.kind() : MachineBlock.Kind.FRAME_CUTTER;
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
        switch (kind) {
            case FRAME_CUTTER -> tickFrameCutter();
            case LAVA_FURNACE -> tickLavaFurnace();
            case FLUID_TRANSPOSER -> tickTransposer();
            case ELECTROLYZER -> tickElectrolyzer();
            case CRUSHER -> tickCrusher();
        }
    }

    private void pushOutputItems() {
        ItemStack out = items.getStackInSlot(1);
        if (!out.isEmpty()) {
            ItemStack remaining = MachineUtil.insertIntoNeighbors(level, worldPosition, out);
            if (remaining.getCount() != out.getCount()) {
                items.setStackInSlot(1, remaining);
            }
        }
    }

    private static final int FRAME_CUTTER_TICKS = 40;
    private static final int FRAME_CUTTER_ENERGY = 20;

    private void tickFrameCutter() {
        pushOutputItems();
        if (progress > 0) {
            if (energy.extractInternal(FRAME_CUTTER_ENERGY, true) < FRAME_CUTTER_ENERGY) {
                return;
            }
            if (progress + 1 >= maxProgress && !canAcceptFrameOutput()) {
                return;
            }
            energy.extractInternal(FRAME_CUTTER_ENERGY, false);
            progress++;
            if (progress >= maxProgress) {
                progress = 0;
                maxProgress = 1;
                addFrameOutput();
            }
            setChanged();
        } else {
            ItemStack in = items.getStackInSlot(0);
            if (in.is(ModRegistry.SPECIAL_STEEL_BLOCK.get().asItem()) && canAcceptFrameOutput()
                    && energy.extractInternal(FRAME_CUTTER_ENERGY, true) >= FRAME_CUTTER_ENERGY) {
                items.extractItem(0, 1, false);
                energy.extractInternal(FRAME_CUTTER_ENERGY, false);
                progress = 1;
                maxProgress = FRAME_CUTTER_TICKS;
                setChanged();
            }
        }
    }

    private boolean canAcceptFrameOutput() {
        ItemStack out = items.getStackInSlot(1);
        ItemStack result = new ItemStack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 9);
        return out.isEmpty() || (ItemStack.isSameItemSameComponents(out, result) && out.getCount() + 9 <= 64);
    }

    private void addFrameOutput() {
        ItemStack out = items.getStackInSlot(1);
        if (out.isEmpty()) {
            items.setStackInSlot(1, new ItemStack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 9));
        } else {
            out.grow(9);
            items.setStackInSlot(1, out);
        }
    }

    private static final int CRUSHER_TICKS = 40;
    private static final int CRUSHER_ENERGY = 20;

    private void tickCrusher() {
        pushOutputItems();
        if (progress > 0) {
            if (energy.extractInternal(CRUSHER_ENERGY, true) < CRUSHER_ENERGY) {
                return;
            }
            if (progress + 1 >= maxProgress && !canAcceptCrushOutput(crushResult)) {
                return;
            }
            energy.extractInternal(CRUSHER_ENERGY, false);
            progress++;
            if (progress >= maxProgress) {
                progress = 0;
                maxProgress = 1;
                addCrushOutput();
            }
            setChanged();
            return;
        }
        if (!crushResult.isEmpty()) {
            // A finished powder left over from an interrupted tick (e.g. output blocked at completion).
            if (canAcceptCrushOutput(crushResult)) {
                addCrushOutput();
                setChanged();
            }
            return;
        }
        ItemStack in = items.getStackInSlot(0);
        if (in.isEmpty()) {
            return;
        }
        CrushingRecipe recipe = findCrushingRecipe(level, in);
        if (recipe == null) {
            return;
        }
        ItemStack result = recipe.result().copy();
        if (!canAcceptCrushOutput(result)) {
            return;
        }
        if (energy.extractInternal(CRUSHER_ENERGY, true) < CRUSHER_ENERGY) {
            return;
        }
        items.extractItem(0, 1, false);
        energy.extractInternal(CRUSHER_ENERGY, false);
        crushResult = result;
        progress = 1;
        maxProgress = CRUSHER_TICKS;
        setChanged();
    }

    private boolean canAcceptCrushOutput(ItemStack result) {
        if (result.isEmpty()) {
            return false;
        }
        ItemStack out = items.getStackInSlot(1);
        return out.isEmpty() || (ItemStack.isSameItemSameComponents(out, result)
                && out.getCount() + result.getCount() <= 64);
    }

    private void addCrushOutput() {
        if (crushResult.isEmpty()) {
            return;
        }
        ItemStack out = items.getStackInSlot(1);
        if (out.isEmpty()) {
            items.setStackInSlot(1, crushResult.copy());
        } else {
            out.grow(crushResult.getCount());
            items.setStackInSlot(1, out);
        }
        crushResult = ItemStack.EMPTY;
    }

    private void tickLavaFurnace() {
        // Push produced fluid to neighbours.
        if (tankA.getFluidAmount() > 0) {
            FluidStack left = MachineUtil.pushFluidToNeighbors(level, worldPosition, tankA.getFluid().copy());
            int moved = tankA.getFluidAmount() - left.getAmount();
            if (moved > 0) {
                tankA.drain(moved, IFluidHandler.FluidAction.EXECUTE);
            }
        }
        if (progress > 0 && activeMelt >= 0) {
            MeltRecipe recipe = meltRecipes().get(activeMelt);
            if (energy.extractInternal(recipe.energyPerTick(), true) < recipe.energyPerTick()) {
                return;
            }
            energy.extractInternal(recipe.energyPerTick(), false);
            progress++;
            if (progress >= maxProgress) {
                FluidStack out = new FluidStack(recipe.fluid().get(), recipe.amount());
                int filled = tankA.fill(out, IFluidHandler.FluidAction.EXECUTE);
                if (filled < recipe.amount()) {
                    // Should not happen because room was checked when starting; keep remainder as pending.
                    pendingFluid = recipe.fluid().get();
                    pendingFluidAmount = recipe.amount() - filled;
                }
                progress = 0;
                activeMelt = -1;
                maxProgress = 1;
            }
            setChanged();
            return;
        }
        if (pendingFluid != null && pendingFluidAmount > 0) {
            int filled = tankA.fill(new FluidStack(pendingFluid, pendingFluidAmount), IFluidHandler.FluidAction.EXECUTE);
            pendingFluidAmount -= filled;
            if (pendingFluidAmount <= 0) {
                pendingFluid = null;
            }
            setChanged();
        }
        ItemStack in = items.getStackInSlot(0);
        if (in.isEmpty()) {
            return;
        }
        List<MeltRecipe> recipes = meltRecipes();
        for (int i = 0; i < recipes.size(); i++) {
            MeltRecipe recipe = recipes.get(i);
            if (!in.is(recipe.input())) {
                continue;
            }
            FluidStack out = new FluidStack(recipe.fluid().get(), recipe.amount());
            if (tankA.fill(out, IFluidHandler.FluidAction.SIMULATE) < recipe.amount()) {
                return;
            }
            if (energy.extractInternal(recipe.energyPerTick(), true) < recipe.energyPerTick()) {
                return;
            }
            items.extractItem(0, 1, false);
            energy.extractInternal(recipe.energyPerTick(), false);
            activeMelt = i;
            progress = 1;
            maxProgress = recipe.ticks();
            setChanged();
            return;
        }
    }

    private void pullFluidFromNeighbors(FluidTank tank) {
        if (tank.getFluidAmount() >= tank.getCapacity()) {
            return;
        }
        for (net.minecraft.core.Direction dir : net.minecraft.core.Direction.values()) {
            IFluidHandler other = level.getCapability(Capabilities.FluidHandler.BLOCK,
                    worldPosition.relative(dir), dir.getOpposite());
            if (other == null || other == tank) {
                continue;
            }
            FluidStack simulated = other.drain(tank.getCapacity() - tank.getFluidAmount(), IFluidHandler.FluidAction.SIMULATE);
            if (simulated.isEmpty() || !tank.isFluidValid(simulated)) {
                continue;
            }
            int accepted = tank.fill(simulated, IFluidHandler.FluidAction.SIMULATE);
            if (accepted <= 0) {
                continue;
            }
            FluidStack drained = other.drain(new FluidStack(simulated.getFluid(), accepted), IFluidHandler.FluidAction.EXECUTE);
            if (!drained.isEmpty()) {
                tank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    private void tickTransposer() {
        pushOutputItems();
        pullFluidFromNeighbors(tankA);
        if (progress > 0) {
            if (energy.extractInternal(10, true) < 10) {
                return;
            }
            if (progress + 1 >= maxProgress && !items.getStackInSlot(1).isEmpty()) {
                return;
            }
            energy.extractInternal(10, false);
            progress++;
            if (progress >= maxProgress) {
                finishTransposer();
            }
            setChanged();
            return;
        }
        ItemStack in = items.getStackInSlot(0);
        if (in.isEmpty() || !items.getStackInSlot(1).isEmpty()) {
            return;
        }
        // Filling recipes.
        List<FillRecipe> recipes = fillRecipes();
        for (int i = 0; i < recipes.size(); i++) {
            FillRecipe recipe = recipes.get(i);
            if (!recipe.input().test(in)) {
                continue;
            }
            FluidStack fluid = tankA.getFluid();
            if (fluid.getAmount() < recipe.amount() || !recipe.fluid().test(fluid)) {
                continue;
            }
            if (energy.extractInternal(recipe.energyPerTick(), true) < recipe.energyPerTick()) {
                return;
            }
            items.extractItem(0, 1, false);
            energy.extractInternal(recipe.energyPerTick(), false);
            activeFill = i;
            activeEmpty = false;
            pendingOutput = new ItemStack(recipe.output().get());
            progress = 1;
            maxProgress = recipe.ticks();
            setChanged();
            return;
        }
        // Emptying one of our buckets back into the tank.
        for (ModFluids.Entry entry : ModFluids.ALL.values()) {
            if (in.is(entry.bucketItem())) {
                FluidStack stack = new FluidStack(entry.source(), 1000);
                if (tankA.fill(stack, IFluidHandler.FluidAction.SIMULATE) < 1000) {
                    return;
                }
                items.extractItem(0, 1, false);
                activeFill = -1;
                activeEmpty = true;
                pendingFluid = entry.source();
                pendingOutput = new ItemStack(Items.BUCKET);
                progress = 1;
                maxProgress = 20;
                setChanged();
                return;
            }
        }
    }

    private void finishTransposer() {
        if (activeFill >= 0) {
            FillRecipe recipe = fillRecipes().get(activeFill);
            tankA.drain(recipe.amount(), IFluidHandler.FluidAction.EXECUTE);
            items.setStackInSlot(1, pendingOutput.copy());
        } else if (activeEmpty) {
            ModFluids.Entry entry = null;
            for (ModFluids.Entry candidate : ModFluids.ALL.values()) {
                if (pendingOutput.is(Items.BUCKET) && entry == null) {
                    // Fluid type is stored in pendingFluid for emptying.
                    if (pendingFluid != null && candidate.source() == pendingFluid) {
                        entry = candidate;
                    }
                }
            }
            if (entry != null) {
                tankA.fill(new FluidStack(entry.source(), 1000), IFluidHandler.FluidAction.EXECUTE);
            }
            items.setStackInSlot(1, new ItemStack(Items.BUCKET));
        }
        pendingOutput = ItemStack.EMPTY;
        pendingFluid = null;
        activeFill = -1;
        activeEmpty = false;
        progress = 0;
        maxProgress = 1;
        setChanged();
    }

    private void tickElectrolyzer() {
        pullFluidFromNeighbors(tankA);
        pushTank(tankB, 1000);
        pushTank(tankC, 1000);
        if (progress > 0) {
            if (energy.extractInternal(40, true) < 40) {
                return;
            }
            energy.extractInternal(40, false);
            progress++;
            if (progress >= maxProgress) {
                tankB.fill(new FluidStack(ModFluids.LIQUID_HYDROGEN.source(), 1000), IFluidHandler.FluidAction.EXECUTE);
                tankC.fill(new FluidStack(ModFluids.LIQUID_OXYGEN.source(), 1000), IFluidHandler.FluidAction.EXECUTE);
                progress = 0;
                maxProgress = 1;
            }
            setChanged();
            return;
        }
        boolean water = tankA.getFluidAmount() >= 1000 && tankA.getFluid().getFluid() == Fluids.WATER;
        ItemStack ice = items.getStackInSlot(0);
        boolean hasIce = ice.is(Items.ICE) || ice.is(Items.PACKED_ICE);
        if (!water && !hasIce) {
            return;
        }
        if (tankB.getSpace() < 1000 || tankC.getSpace() < 1000) {
            return;
        }
        if (energy.extractInternal(40, true) < 40) {
            return;
        }
        if (water) {
            tankA.drain(1000, IFluidHandler.FluidAction.EXECUTE);
        } else {
            items.extractItem(0, 1, false);
        }
        energy.extractInternal(40, false);
        progress = 1;
        maxProgress = 100;
        setChanged();
    }

    private void pushTank(FluidTank tank, int max) {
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
        for (MeltRecipe recipe : meltRecipes()) {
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
            tag.putString("PendingFluid", net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(pendingFluid).toString());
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
            pendingFluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.get(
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
