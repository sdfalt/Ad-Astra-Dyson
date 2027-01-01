package com.adastra.dyson.blockentity;

import com.adastra.dyson.menu.GuiLayout;
import com.adastra.dyson.menu.PackedData;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.world.DysonRingData;
import com.adastra.dyson.world.SpaceStationHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * Live container data of a controller for its open GUI. Values are 32-bit and go through
 * {@link PackedData#pack} because vanilla data slots only carry 16 bits (the 200,000 /
 * 200,000,000 FE buffers and the 2,100,000,000 FE/t ring total would otherwise arrive truncated
 * on the client).
 *
 * <p>Extracted from {@link ControllerBlockEntity} so the block entity stays focused on state,
 * structure validation and ticking; the per-kind branches live here.</p>
 */
final class ControllerGuiData {
    private ControllerGuiData() {
    }

    static ContainerData containerData(ControllerBlockEntity controller) {
        return PackedData.pack(new ContainerData() {
            @Override
            public int get(int index) {
                return switch (index) {
                    case GuiLayout.C_ENERGY -> controller.energy.getEnergyStored();
                    case GuiLayout.C_MAX_ENERGY -> controller.energy.getMaxEnergyStored();
                    case GuiLayout.C_PROGRESS -> controller.progress;
                    case GuiLayout.C_MAX_PROGRESS -> controller.maxProgress;
                    case GuiLayout.C_FORMED -> controller.formed ? 1 : 0;
                    case GuiLayout.C_TANK1 -> controller.h2Tank == null ? 0 : controller.h2Tank.getFluidAmount();
                    case GuiLayout.C_TANK1_CAP -> controller.h2Tank == null ? 0 : controller.h2Tank.getCapacity();
                    case GuiLayout.C_TANK2 -> controller.o2Tank == null ? 0 : controller.o2Tank.getFluidAmount();
                    case GuiLayout.C_TANK2_CAP -> controller.o2Tank == null ? 0 : controller.o2Tank.getCapacity();
                    case GuiLayout.C_TANK3 -> controller.fuelTank == null ? 0 : controller.fuelTank.getFluidAmount();
                    case GuiLayout.C_TANK3_CAP -> controller.fuelTank == null ? 0 : controller.fuelTank.getCapacity();
                    case GuiLayout.C_AUX1 -> aux(controller, 1);
                    case GuiLayout.C_AUX2 -> aux(controller, 2);
                    case GuiLayout.C_AUX3 -> aux(controller, 3);
                    case GuiLayout.C_AUX4 -> aux(controller, 4);
                    case GuiLayout.C_AUX5 -> aux(controller, 5);
                    case GuiLayout.C_AUX6 -> aux(controller, 6);
                    case GuiLayout.C_CHANNEL -> controller.channel();
                    case GuiLayout.C_LAUNCH_MODE -> controller.launchMode();
                    case GuiLayout.C_ANIM_TICKS -> switch (controller.type().kind) {
                        case LAUNCH_PAD -> controller.liftTicks;
                        case STATION_RECEIVER -> controller.arrivalTicks;
                        default -> 0;
                    };
                    case GuiLayout.C_INBOUND_CARGO -> controller.inboundCargo.size();
                    case GuiLayout.C_INBOUND_FUEL -> controller.inboundFuel;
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
    private static int aux(ControllerBlockEntity controller, int n) {
        if (!(controller.getLevel() instanceof ServerLevel serverLevel)) {
            return 0;
        }
        MultiblockType.Kind kind = controller.type().kind;
        if (kind == MultiblockType.Kind.LASER_RECEIVER
                || kind == MultiblockType.Kind.ADVANCED_LASER_RECEIVER) {
            return switch (n) {
                case 1 -> Math.round(DysonRingData.receiverEfficiency(serverLevel, controller.getBlockPos(),
                        controller.type().height) * 100.0F);
                case 2 -> DysonRingData.get(serverLevel).totalGeneration();
                default -> 0;
            };
        }
        if (kind == MultiblockType.Kind.LAUNCH_MATRIX) {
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
        if (kind == MultiblockType.Kind.TURNTABLE) {
            return switch (n) {
                case 1 -> controller.turntableInput();
                case 2 -> controller.turntableOutput();
                case 3 -> controller.turntableAngle();
                default -> 0;
            };
        }
        if (kind == MultiblockType.Kind.LAUNCH_PAD) {
            ItemStack stack = controller.rocket.getStackInSlot(0);
            int cargo = stack.isEmpty() ? 0 : stack.getOrDefault(ModComponents.ROCKET_CARGO.get(), 0);
            return switch (n) {
                case 1 -> stack.isEmpty() ? 0 : 1;
                case 2 -> stack.isEmpty() ? 0 : stack.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0);
                case 3 -> cargo;
                case 4 -> cargo == 0 ? 0 : SpaceStationHelper.cargoFuelCost(cargo);
                case 5 -> LaunchPadLogic.status(serverLevel, stack, controller.channel(), controller.launchMode());
                case 6 -> stack.isEmpty() ? 0 : stack.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0);
                default -> 0;
            };
        }
        return 0;
    }
}
