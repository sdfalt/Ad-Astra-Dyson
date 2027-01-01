package com.adastra.dyson.compat;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.Config;
import com.adastra.dyson.block.EnergyConduitBlock;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.blockentity.EnergyPipeBlockEntity;
import com.adastra.dyson.client.JadeControllerCompat;
import com.adastra.dyson.client.JadeProjectionCompat;
import com.adastra.dyson.energy.EnergyNetwork;
import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.multiblock.MultiblockValidator;
import com.adastra.dyson.registry.ModComponents;
import com.adastra.dyson.util.ModEnergyStorage;
import com.adastra.dyson.world.SolarStation;
import com.adastra.dyson.world.TurntableRouting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

/**
 * Jade plugin entry point. Discovered by Jade through the {@link WailaPlugin} annotation scan;
 * never loaded when Jade is not installed. Client-only work is delegated to the {@code client}
 * helpers so this class stays safe to instantiate on a dedicated server.
 *
 * <p>Server data providers push the energy pipe buffer / throughput and the controller formed
 * state / validation reason / FE buffer to the client tooltip.</p>
 */
@WailaPlugin
public final class ProjectionJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new EnergyPipeDataProvider(), EnergyPipeBlockEntity.class);
        registration.registerBlockDataProvider(new ControllerDataProvider(), ControllerBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        JadeProjectionCompat.register(registration);
        JadeControllerCompat.register(registration);
    }

    /** Cryo pipe buffer and pipe-network throughput. */
    private static final class EnergyPipeDataProvider implements IServerDataProvider<BlockAccessor> {
        private static final ResourceLocation UID = AdAstraDyson.id("energy_pipe");

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof EnergyPipeBlockEntity pipe)) {
                return;
            }
            if (pipe.hasEnergyBuffer()) {
                data.putInt("Buffer", pipe.energy().getEnergyStored());
                data.putInt("BufferCap", pipe.energy().getMaxEnergyStored());
            }
            if (accessor.getBlock() instanceof EnergyConduitBlock conduit) {
                data.putInt("Throughput", EnergyNetwork.throughputOf(conduit));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    /** Controller formed state, localized validation reason and internal FE buffer. */
    private static final class ControllerDataProvider implements IServerDataProvider<BlockAccessor> {
        private static final ResourceLocation UID = AdAstraDyson.id("controller");

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (!(accessor.getBlockEntity() instanceof ControllerBlockEntity controller)) {
                return;
            }
            data.putBoolean("Formed", controller.isFormed());
            if (controller.supportsChannel()) {
                data.putInt("Channel", controller.channel());
            }
            MultiblockType.Kind kind = controller.type().kind;
            if (kind == MultiblockType.Kind.LAUNCH_PAD) {
                ItemStack rocket = controller.launchPadRocket();
                if (!rocket.isEmpty()) {
                    data.putInt("Propellant", rocket.getOrDefault(ModComponents.ROCKET_FUEL.get(), 0));
                    data.putInt("PropellantCap", Config.ROCKET_FUEL_CAPACITY.get());
                    data.putInt("CargoFuel", rocket.getOrDefault(ModComponents.ROCKET_CARGO_FUEL.get(), 0));
                    data.putInt("CargoFuelCap", Config.ROCKET_CARGO_FUEL_CAPACITY.get());
                }
                data.putInt("LaunchMode", controller.launchMode());
            } else if (kind == MultiblockType.Kind.STATION_RECEIVER) {
                if (controller.fuelTank() != null) {
                    data.putInt("Fuel", controller.fuelTank().getFluidAmount());
                    data.putInt("FuelCap", controller.fuelTank().getCapacity());
                }
                if (controller.inboundCargoCount() > 0) {
                    data.putInt("InboundCargo", controller.inboundCargoCount());
                }
                if (controller.inboundFuel() > 0) {
                    data.putInt("InboundFuel", controller.inboundFuel());
                }
            } else if (kind == MultiblockType.Kind.FUEL_TOWER
                    && accessor.getLevel() instanceof ServerLevel serverLevel
                    && SolarStation.isSolarStation(serverLevel)) {
                data.putBoolean("TooHot", true);
            }
            if (kind == MultiblockType.Kind.TURNTABLE && controller.isFormed()
                    && accessor.getLevel() instanceof ServerLevel turntableLevel) {
                data.putInt("TurntableInput", controller.turntableInput());
                data.putInt("TurntableOutput", controller.turntableOutput());
                data.putInt("TurntableOutputStatus", TurntableRouting.outputSideStatus(turntableLevel, controller));
                if (TurntableRouting.legacyBeltsOnControllerLayer(turntableLevel, controller)) {
                    data.putBoolean("TurntableLegacyBelts", true);
                }
            }
            ModEnergyStorage energy = controller.energy();
            data.putInt("Energy", energy.getEnergyStored());
            data.putInt("MaxEnergy", energy.getMaxEnergyStored());
            MultiblockValidator.Reason reason = controller.status();
            if (!controller.isFormed() && !reason.isEmpty()
                    && accessor.getLevel() instanceof ServerLevel serverLevel) {
                RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, serverLevel.registryAccess());
                ComponentSerialization.CODEC.encodeStart(ops, reason.toComponent()).result()
                        .ifPresent(tag -> data.put("Reason", tag));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
