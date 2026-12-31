package com.adastra.dyson.blockentity;

import com.adastra.dyson.block.HatchBlock;
import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.HatchMenu;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.registry.ModBlockEntities;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.util.ModEnergyStorage;
import com.adastra.dyson.util.RestrictedItemHandler;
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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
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

/** Block entity behind all seven interface / hatch blocks. */
public class HatchBlockEntity extends BlockEntity implements MenuProvider {
    public static final int ITEM_SLOTS = 27;
    public static final int ENERGY_CAPACITY = 200_000;
    /**
     * Energy output hatches buffer up to 200,000,000 FE so a single advanced laser receiver can push
     * its full 200,000,000 FE/t through the hatch into the pipe network in one tick.
     */
    public static final int ENERGY_OUTPUT_CAPACITY = 200_000_000;
    public static final int TANK_CAPACITY = 16_000;

    private ItemStackHandler items;
    private ModEnergyStorage energy;
    private FluidTank tank;
    private IItemHandler exposedItems;
    private boolean itemsInit;
    private boolean energyInit;
    private boolean tankInit;

    public HatchBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.HATCH.get(), pos, state);
    }

    public HatchKind kind() {
        return getBlockState().getBlock() instanceof HatchBlock hatch ? hatch.kind() : HatchKind.ITEM_INPUT;
    }

    private void initItems() {
        if (!itemsInit) {
            itemsInit = true;
            items = new ItemStackHandler(ITEM_SLOTS) {
                @Override
                protected void onContentsChanged(int slot) {
                    setChanged();
                }
            };
            boolean input = kind() == HatchKind.ITEM_INPUT || kind() == HatchKind.ITEM_OUTPUT
                    || kind() == HatchKind.ORBITAL_DOCKING_PORT;
            exposedItems = input
                    ? new RestrictedItemHandler(items,
                            kind() != HatchKind.ITEM_OUTPUT,
                            kind() != HatchKind.ITEM_INPUT)
                    : null;
        }
    }

    private void initEnergy() {
        if (!energyInit) {
            energyInit = true;
            boolean output = kind() == HatchKind.ENERGY_OUTPUT;
            int capacity = output ? ENERGY_OUTPUT_CAPACITY : ENERGY_CAPACITY;
            energy = new ModEnergyStorage(capacity, capacity, capacity)
                    .external(true, output)
                    .onChange(this::setChanged);
        }
    }

    /** Energy buffer size for this hatch kind (used before the storage is lazily created). */
    public int energyCapacity() {
        return kind() == HatchKind.ENERGY_OUTPUT ? ENERGY_OUTPUT_CAPACITY : ENERGY_CAPACITY;
    }

    private void initTank() {
        if (!tankInit) {
            tankInit = true;
            tank = new FluidTank(TANK_CAPACITY) {
                @Override
                protected void onContentsChanged() {
                    setChanged();
                }
            };
        }
    }

    public ItemStackHandler items() {
        initItems();
        return items;
    }

    public ModEnergyStorage energy() {
        initEnergy();
        return energy;
    }

    public FluidTank tank() {
        initTank();
        return tank;
    }

    @Nullable
    public IItemHandler getItemHandler() {
        initItems();
        return exposedItems;
    }

    @Nullable
    public IEnergyStorage getEnergyHandler() {
        HatchKind k = kind();
        if (k == HatchKind.ENERGY_INPUT || k == HatchKind.ENERGY_OUTPUT) {
            initEnergy();
            return energy;
        }
        return null;
    }

    @Nullable
    public IFluidHandler getFluidHandler() {
        HatchKind k = kind();
        if (k == HatchKind.FLUID_INPUT) {
            initTank();
            return new IFluidHandler() {
                @Override
                public int getTanks() {
                    return 1;
                }

                @Override
                public FluidStack getFluidInTank(int t) {
                    return tank.getFluid();
                }

                @Override
                public int getTankCapacity(int t) {
                    return tank.getCapacity();
                }

                @Override
                public boolean isFluidValid(int t, FluidStack stack) {
                    return true;
                }

                @Override
                public int fill(FluidStack resource, FluidAction action) {
                    return tank.fill(resource, action);
                }

                @Override
                public FluidStack drain(FluidStack resource, FluidAction action) {
                    return FluidStack.EMPTY;
                }

                @Override
                public FluidStack drain(int maxDrain, FluidAction action) {
                    return FluidStack.EMPTY;
                }
            };
        }
        if (k == HatchKind.FLUID_OUTPUT) {
            initTank();
            return new IFluidHandler() {
                @Override
                public int getTanks() {
                    return 1;
                }

                @Override
                public FluidStack getFluidInTank(int t) {
                    return tank.getFluid();
                }

                @Override
                public int getTankCapacity(int t) {
                    return tank.getCapacity();
                }

                @Override
                public boolean isFluidValid(int t, FluidStack stack) {
                    return false;
                }

                @Override
                public int fill(FluidStack resource, FluidAction action) {
                    return 0;
                }

                @Override
                public FluidStack drain(FluidStack resource, FluidAction action) {
                    return tank.drain(resource, action);
                }

                @Override
                public FluidStack drain(int maxDrain, FluidAction action) {
                    return tank.drain(maxDrain, action);
                }
            };
        }
        return null;
    }

    /**
     * Quick interaction when right-clicking with a non-empty hand. Returns {@code false} for
     * anything that is not a successful quick item/fluid transfer so the block opens the GUI instead.
     */
    public boolean onPlayerUse(ServerPlayer player, ItemStack held, InteractionHand hand) {
        HatchKind k = kind();
        if (held.isEmpty()) {
            return false;
        }
        switch (k) {
            case ITEM_INPUT, ITEM_OUTPUT, ORBITAL_DOCKING_PORT -> {
                int before = held.getCount();
                ItemStack remainder = ItemHandlerHelper.insertItem(items(), held, false);
                player.setItemInHand(hand, remainder);
                if (remainder.getCount() != before) {
                    player.displayClientMessage(Component.translatable("message.ad_astra_dyson.hatch.inserted"), true);
                    return true;
                }
                return false;
            }
            case FLUID_INPUT, FLUID_OUTPUT -> {
                return FluidUtil.interactWithFluidHandler(player, hand, getFluidHandler());
            }
            default -> {
                return false;
            }
        }
    }

    /** Used by the energy/fluid input hatch: accepts a bucket or container and returns true when something moved. */
    public boolean tryFillFromPlayer(ServerPlayer player, ItemStack held, InteractionHand hand) {
        if (held.is(Items.BUCKET)) {
            return FluidUtil.interactWithFluidHandler(player, hand, getFluidHandler());
        }
        return false;
    }

    // ---- menu ----------------------------------------------------------------------------
    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new HatchMenu(id, inventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buf) {
        buf.writeBlockPos(worldPosition);
        buf.writeVarInt(kind().ordinal());
    }

    /**
     * Live view of the hatch state for the open menu. Values are 32-bit and go through
     * {@link PackedData#pack} because vanilla data slots only carry 16 bits (the 200,000 FE input
     * hatch and 200,000,000 FE output hatch would otherwise arrive truncated on the client).
     */
    public ContainerData containerData() {
        return PackedData.pack(new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case GuiLayout.H_ENERGY -> energyInit ? energy.getEnergyStored() : 0;
                    case GuiLayout.H_MAX_ENERGY -> energyInit ? energy.getMaxEnergyStored() : energyCapacity();
                    case GuiLayout.H_TANK -> tankInit ? tank.getFluidAmount() : 0;
                    case GuiLayout.H_TANK_CAP -> tankInit ? tank.getCapacity() : TANK_CAPACITY;
                    case GuiLayout.H_FLUID -> tankInit && !tank.isEmpty()
                            ? BuiltInRegistries.FLUID.getId(tank.getFluid().getFluid()) : -1;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return GuiLayout.H_DATA_COUNT;
            }
        });
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (itemsInit) {
            tag.put("Items", items.serializeNBT(registries));
        }
        if (energyInit) {
            tag.putInt("Energy", energy.getEnergyStored());
        }
        if (tankInit) {
            tag.put("Tank", tank.writeToNBT(registries, new CompoundTag()));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("Items")) {
            items().deserializeNBT(registries, tag.getCompound("Items"));
        }
        if (tag.contains("Energy")) {
            energy().setEnergy(tag.getInt("Energy"));
        }
        if (tag.contains("Tank")) {
            tank().readFromNBT(registries, tag.getCompound("Tank"));
        }
    }
}
