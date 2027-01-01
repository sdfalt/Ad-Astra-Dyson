package com.adastra.dyson.menu;

import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModMenus;
import com.adastra.dyson.registry.ModRegistry;
import com.adastra.dyson.util.PayloadHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Status menu for the eleven multiblock controllers. Most controllers are read-only; the station
 * receiving module exposes its payload feed slot and the launch pad exposes its launch vehicle
 * slot (launch matrix and deconstructor are fed only by conveyor entities), the turntable gets
 * buttons to choose its input and output sides, and the launch pad gets a button to cycle its
 * launch condition (payload full / fuel full / both full).
 */
public class ControllerMenu extends AbstractContainerMenu {
    public static final int BUTTON_CYCLE_INPUT = 0;
    public static final int BUTTON_CYCLE_OUTPUT = 1;
    public static final int BUTTON_CYCLE_LAUNCH_MODE = 2;

    private final BlockPos pos;
    private final MultiblockType type;
    private final ContainerData data;
    private final boolean payloadSlot;
    @Nullable
    private final ControllerBlockEntity blockEntity;

    /** Client-side constructor. */
    public ControllerMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), MultiblockType.values()[buf.readVarInt()], null,
                new SimpleContainerData(PackedData.slotCount(GuiLayout.C_DATA_COUNT)));
    }

    /** Server-side constructor. */
    public ControllerMenu(int id, Inventory inv, ControllerBlockEntity be) {
        this(id, inv, be.getBlockPos(), be.type(), be, be.containerData());
    }

    private ControllerMenu(int id, Inventory inv, BlockPos pos, MultiblockType type,
                           @Nullable ControllerBlockEntity be, ContainerData data) {
        super(ModMenus.CONTROLLER.get(), id);
        this.pos = pos;
        this.type = type;
        this.data = data;
        this.blockEntity = be;
        this.payloadSlot = type.kind == MultiblockType.Kind.STATION_RECEIVER
                || type.kind == MultiblockType.Kind.LAUNCH_PAD;
        if (payloadSlot) {
            IItemHandler handler = be != null ? be.getPayloadHandler() : null;
            if (handler == null) {
                handler = new ItemStackHandler(1);
            }
            GuiLayout.Rect r = GuiLayout.CONTROLLER_PAYLOAD_SLOT;
            addSlot(new SlotItemHandler(handler, 0, r.x() + 1, r.y() + 1) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    boolean allowed = type.kind == MultiblockType.Kind.LAUNCH_PAD
                            ? stack.is(ModRegistry.LAUNCH_VEHICLE.get())
                            : PayloadHolder.isPayload(stack);
                    return allowed && super.mayPlace(stack);
                }
            });
        }
        addPlayerInventory(inv);
        addDataSlots(data);
    }

    private void addPlayerInventory(Inventory inv) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inv, col + row * 9 + 9,
                        GuiLayout.PLAYER_INV_X + col * GuiLayout.SLOT_STEP,
                        GuiLayout.PLAYER_INV_Y + row * GuiLayout.SLOT_STEP));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inv, col, GuiLayout.PLAYER_INV_X + col * GuiLayout.SLOT_STEP, GuiLayout.HOTBAR_Y));
        }
    }

    public BlockPos pos() {
        return pos;
    }

    public MultiblockType type() {
        return type;
    }

    public ContainerData data() {
        return data;
    }

    public boolean hasPayloadSlot() {
        return payloadSlot;
    }

    @Nullable
    public ControllerBlockEntity blockEntity() {
        return blockEntity;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof ControllerBlockEntity be && be.type() == type
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (type.kind == MultiblockType.Kind.TURNTABLE
                && player instanceof ServerPlayer serverPlayer && blockEntity != null) {
            if (id == BUTTON_CYCLE_INPUT) {
                return blockEntity.cycleTurntableInput(serverPlayer);
            }
            if (id == BUTTON_CYCLE_OUTPUT) {
                return blockEntity.cycleTurntableOutput(serverPlayer);
            }
        }
        if (type.kind == MultiblockType.Kind.LAUNCH_PAD
                && player instanceof ServerPlayer serverPlayer && blockEntity != null) {
            if (id == BUTTON_CYCLE_LAUNCH_MODE) {
                return blockEntity.cycleLaunchMode(serverPlayer);
            }
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack result = stack.copy();
        if (payloadSlot) {
            if (index == 0) {
                if (!moveItemStackTo(stack, 1, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, 0, 1, false)) {
                int invStart = 1;
                int invEnd = 28;
                int hotEnd = this.slots.size();
                if (index < invEnd) {
                    if (!moveItemStackTo(stack, invEnd, hotEnd, false)) {
                        return ItemStack.EMPTY;
                    }
                } else if (!moveItemStackTo(stack, invStart, invEnd, false)) {
                    return ItemStack.EMPTY;
                }
            }
        } else {
            int invEnd = 27;
            int hotEnd = this.slots.size();
            if (index < invEnd) {
                if (!moveItemStackTo(stack, invEnd, hotEnd, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, 0, invEnd, false)) {
                return ItemStack.EMPTY;
            }
        }
        if (stack.isEmpty()) {
            slot.set(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == result.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return result;
    }
}
