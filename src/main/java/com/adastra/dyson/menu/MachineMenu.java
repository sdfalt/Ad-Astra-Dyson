package com.adastra.dyson.menu;

import com.adastra.dyson.block.MachineBlock;
import com.adastra.dyson.blockentity.MachineBlockEntity;
import com.adastra.dyson.registry.ModMenus;
import com.adastra.dyson.recipe.ProcessTable;
import com.adastra.dyson.registry.ModRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/** Container menu for the five single-block machines. */
public class MachineMenu extends AbstractContainerMenu {
    private final BlockPos pos;
    private final MachineBlock.Kind kind;
    private final ContainerData data;
    private final int machineSlotCount;
    @Nullable
    private final MachineBlockEntity blockEntity;
    private final net.minecraft.world.level.Level level;

    /** Client-side constructor: reads the position and machine kind sent by the server. */
    public MachineMenu(int id, Inventory inv, RegistryFriendlyByteBuf buf) {
        this(id, inv, buf.readBlockPos(), MachineBlock.Kind.values()[buf.readVarInt()], null,
                new SimpleContainerData(PackedData.slotCount(GuiLayout.M_DATA_COUNT)));
    }

    /** Server-side constructor. */
    public MachineMenu(int id, Inventory inv, MachineBlockEntity be) {
        this(id, inv, be.getBlockPos(), be.kind(), be, be.containerData());
    }

    private MachineMenu(int id, Inventory inv, BlockPos pos, MachineBlock.Kind kind,
                        @Nullable MachineBlockEntity be, ContainerData data) {
        super(ModMenus.MACHINE.get(), id);
        this.pos = pos;
        this.kind = kind;
        this.data = data;
        this.blockEntity = be;
        this.level = inv.player.level();
        int[][] boxes = GuiLayout.machineSlots(kind);
        this.machineSlotCount = boxes.length;
        IItemHandler handler = be != null ? be.items() : new ItemStackHandler(2);
        for (int i = 0; i < boxes.length; i++) {
            final int slotIndex = i;
            final boolean output = isOutputSlot(kind, i);
            addSlot(new SlotItemHandler(handler, i, boxes[i][0] + 1, boxes[i][1] + 1) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return !output && canPlaceInInput(stack);
                }
            });
        }
        addPlayerInventory(inv);
        addDataSlots(data);
    }

    private static boolean isOutputSlot(MachineBlock.Kind kind, int index) {
        return index == 1 && (kind == MachineBlock.Kind.FRAME_CUTTER || kind == MachineBlock.Kind.FLUID_TRANSPOSER
                || kind == MachineBlock.Kind.CRUSHER);
    }

    private boolean canPlaceInInput(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        return switch (kind) {
            case FRAME_CUTTER -> stack.is(ModRegistry.SPECIAL_STEEL_BLOCK.get().asItem());
            case LAVA_FURNACE -> {
                for (ProcessTable.MeltRecipe recipe : ProcessTable.meltRecipes()) {
                    if (stack.is(recipe.input())) {
                        yield true;
                    }
                }
                yield false;
            }
            case FLUID_TRANSPOSER -> MachineBlockEntity.isTransposerInput(stack);
            case ELECTROLYZER -> stack.is(Items.ICE) || stack.is(Items.PACKED_ICE);
            case CRUSHER -> MachineBlockEntity.findCrushingRecipe(level, stack) != null;
        };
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

    public MachineBlock.Kind kind() {
        return kind;
    }

    public ContainerData data() {
        return data;
    }

    @Nullable
    public MachineBlockEntity blockEntity() {
        return blockEntity;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof MachineBlockEntity be && be.kind() == kind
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
        if (index < machineSlotCount) {
            if (!moveItemStackTo(stack, machineSlotCount, this.slots.size(), true)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, 1, false)) {
            int invStart = machineSlotCount;
            int invEnd = machineSlotCount + 27;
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
