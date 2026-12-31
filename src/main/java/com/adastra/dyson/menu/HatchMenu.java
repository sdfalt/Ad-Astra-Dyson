package com.adastra.dyson.menu;

import com.adastra.dyson.blockentity.HatchBlockEntity;
import com.adastra.dyson.multiblock.HatchKind;
import com.adastra.dyson.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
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

/** Container menu for the seven hatch blocks (item hatches expose 27 slots, energy/fluid hatches are display-only). */
public class HatchMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final HatchKind kind;
    private final ContainerData data;
    private final int hatchSlotCount;
    @Nullable
    private final HatchBlockEntity blockEntity;

    /** Client-side constructor. */
    public HatchMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), HatchKind.values()[buf.readVarInt()], null,
                new SimpleContainerData(PackedData.slotCount(GuiLayout.H_DATA_COUNT)));
    }

    /** Server-side constructor. */
    public HatchMenu(int id, Inventory inv, HatchBlockEntity be) {
        this(id, inv, be.getBlockPos(), be.kind(), be, be.containerData());
    }

    private HatchMenu(int id, Inventory inv, BlockPos pos, HatchKind kind,
                      @Nullable HatchBlockEntity be, ContainerData data) {
        super(ModMenus.HATCH.get(), id);
        this.pos = pos;
        this.kind = kind;
        this.data = data;
        this.blockEntity = be;
        if (kind == HatchKind.ITEM_INPUT || kind == HatchKind.ITEM_OUTPUT
                || kind == HatchKind.ORBITAL_DOCKING_PORT) {
            IItemHandler handler = be != null ? be.items() : new ItemStackHandler(HatchBlockEntity.ITEM_SLOTS);
            int[][] boxes = GuiLayout.hatchSlots();
            final boolean canInsert = kind == HatchKind.ITEM_INPUT || kind == HatchKind.ORBITAL_DOCKING_PORT;
            for (int i = 0; i < boxes.length; i++) {
                addSlot(new SlotItemHandler(handler, i, boxes[i][0] + 1, boxes[i][1] + 1) {
                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        return canInsert && super.mayPlace(stack);
                    }
                });
            }
            this.hatchSlotCount = boxes.length;
        } else {
            this.hatchSlotCount = 0;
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

    public HatchKind kind() {
        return kind;
    }

    public ContainerData data() {
        return data;
    }

    @Nullable
    public HatchBlockEntity blockEntity() {
        return blockEntity;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof HatchBlockEntity be && be.kind() == kind
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (slot == null || !slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack result = stack.copy();
        if (hatchSlotCount > 0) {
            if (index < hatchSlotCount) {
                if (!moveItemStackTo(stack, hatchSlotCount, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, 0, hatchSlotCount, false)) {
                int invStart = hatchSlotCount;
                int invEnd = hatchSlotCount + 27;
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
            int invStart = 0;
            int invEnd = 27;
            int hotEnd = this.slots.size();
            if (index < invEnd) {
                if (!moveItemStackTo(stack, invEnd, hotEnd, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (!moveItemStackTo(stack, invStart, invEnd, false)) {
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
