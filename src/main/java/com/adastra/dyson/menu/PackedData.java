package com.adastra.dyson.menu;

import net.minecraft.world.inventory.ContainerData;

/**
 * Splits 32-bit container data values into two 16-bit slots.
 *
 * <p>Vanilla syncs {@link ContainerData} slots through {@code ClientboundContainerSetDataPacket},
 * whose value field is written with {@code writeShort}, so any value outside the signed 16-bit
 * range is truncated on the client (the 50,000 FE machine buffer, the 200,000 FE energy input
 * hatch, the 200,000,000 FE advanced laser receiver buffer / energy output hatch and the
 * 2,100,000,000 FE/t Dyson ring budget all exceed it). Every logical value is therefore sent as
 * a pair of slots (low 16 bits first, high 16 bits second) and reassembled on the client with
 * {@link #view(ContainerData)}.</p>
 */
public final class PackedData {
    /** Number of physical data slots used by one logical 32-bit value. */
    public static final int SLOTS_PER_VALUE = 2;

    private PackedData() {
    }

    /** Physical slot count for the given number of logical values. */
    public static int slotCount(int logicalValues) {
        return logicalValues * SLOTS_PER_VALUE;
    }

    /** Low 16 bits of a value (the packet truncates it to a short; the client masks it back). */
    public static int low(int value) {
        return value & 0xFFFF;
    }

    /** High 16 bits of a value. */
    public static int high(int value) {
        return value >> 16;
    }

    /** Reassembles a 32-bit value from its two physical slots. */
    public static int get(ContainerData data, int index) {
        return (data.get(index + 1) << 16) | (data.get(index) & 0xFFFF);
    }

    /**
     * Wraps a logical container data provider (indexed by the {@code GuiLayout} constants, values
     * up to the full 32-bit range) into the physical two-slots-per-value form that is safe to
     * register with {@code AbstractContainerMenu.addDataSlots}.
     */
    public static ContainerData pack(ContainerData logical) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                int value = logical.get(index >> 1);
                return (index & 1) == 0 ? low(value) : high(value);
            }

            @Override
            public void set(int index, int value) {
            }

            @Override
            public int getCount() {
                return slotCount(logical.getCount());
            }
        };
    }

    /** Client-side reader that presents the logical 32-bit values behind a packed menu's data. */
    public static final class View {
        private final ContainerData data;

        private View(ContainerData data) {
            this.data = data;
        }

        /** Logical value at the given {@code GuiLayout} index. */
        public int get(int index) {
            return PackedData.get(data, index * SLOTS_PER_VALUE);
        }
    }

    /** Wraps the menu's synced data so screens can read logical values with the {@code GuiLayout} indices. */
    public static View view(ContainerData data) {
        return new View(data);
    }
}
