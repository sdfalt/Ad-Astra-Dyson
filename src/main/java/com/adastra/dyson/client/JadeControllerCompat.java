package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.block.EnergyPipeBlock;
import com.adastra.dyson.blockentity.ControllerBlockEntity;
import com.adastra.dyson.util.LaunchRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.config.IPluginConfig;

/**
 * Jade (玉) tooltip additions for the energy pipes and the multiblock controllers.
 *
 * <p>Pipes show the cryo-solidified buffer (stored / capacity FE) and the network throughput;
 * controllers show whether the structure is formed, the localized validation reason while it is
 * not, and the internal FE buffer (so e.g. a laser receiver's stored power is visible without
 * opening its GUI). The values come from server data providers in {@code ProjectionJadePlugin}.</p>
 *
 * <p>Only referenced from the Jade plugin class, so it is never loaded when Jade is absent.</p>
 */
public final class JadeControllerCompat {
    private JadeControllerCompat() {
    }

    public static void register(IWailaClientRegistration registration) {
        registration.registerBlockComponent(new EnergyPipeComponent(), EnergyPipeBlock.class);
        registration.registerBlockComponent(new ControllerComponent(), ControllerBlock.class);
    }

    private static final class EnergyPipeComponent implements IBlockComponentProvider {
        private static final ResourceLocation UID = AdAstraDyson.id("energy_pipe");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (data.contains("Buffer")) {
                tooltip.add(Component.translatable("jade.ad_astra_dyson.pipe.buffer",
                        GuiRenderHelper.exact(data.getInt("Buffer")),
                        GuiRenderHelper.exact(data.getInt("BufferCap"))));
            }
            if (data.contains("Throughput")) {
                tooltip.add(Component.translatable("jade.ad_astra_dyson.pipe.throughput",
                        GuiRenderHelper.exact(data.getInt("Throughput"))));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }

    private static final class ControllerComponent implements IBlockComponentProvider {
        private static final ResourceLocation UID = AdAstraDyson.id("controller");

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains("Formed")) {
                return;
            }
            boolean formed = data.getBoolean("Formed");
            tooltip.add(Component.translatable(formed
                    ? "jade.ad_astra_dyson.controller.formed"
                    : "jade.ad_astra_dyson.controller.unformed"));
            if (data.contains("Channel")) {
                tooltip.add(Component.translatable("jade.ad_astra_dyson.controller.channel", data.getInt("Channel")));
            }
            if (data.contains("LaunchMode")) {
                tooltip.add(Component.translatable("message.ad_astra_dyson.launch_pad.mode_set",
                        Component.translatable(LaunchRules.modeLabelKey(data.getInt("LaunchMode")))));
            }
            if (data.contains("Propellant")) {
                tooltip.add(Component.translatable("gui.ad_astra_dyson.launch_pad.propellant_line",
                        GuiRenderHelper.exact(data.getInt("Propellant")),
                        GuiRenderHelper.exact(data.getInt("PropellantCap"))));
            }
            if (data.contains("CargoFuel")) {
                tooltip.add(Component.translatable("gui.ad_astra_dyson.launch_pad.cargo_fuel_line",
                        GuiRenderHelper.exact(data.getInt("CargoFuel")),
                        GuiRenderHelper.exact(data.getInt("CargoFuelCap"))));
            }
            if (data.contains("Fuel")) {
                tooltip.add(Component.translatable("gui.ad_astra_dyson.station.fuel_line",
                        GuiRenderHelper.exact(data.getInt("Fuel")),
                        GuiRenderHelper.exact(data.getInt("FuelCap"))));
            }
            if (data.contains("InboundCargo")) {
                tooltip.add(Component.translatable("jade.ad_astra_dyson.controller.inbound_cargo",
                        data.getInt("InboundCargo")));
            }
            if (data.contains("InboundFuel")) {
                tooltip.add(Component.translatable("jade.ad_astra_dyson.controller.inbound_fuel",
                        GuiRenderHelper.exact(data.getInt("InboundFuel"))));
            }
            if (data.getBoolean("TooHot")) {
                tooltip.add(Component.translatable("gui.ad_astra_dyson.fuel_tower.too_hot"));
            }
            if (data.contains("TurntableInput")) {
                tooltip.add(Component.translatable("gui.ad_astra_dyson.turntable.line",
                        Component.translatable("gui.ad_astra_dyson.turntable.side." + data.getInt("TurntableInput")),
                        Component.translatable("gui.ad_astra_dyson.turntable.side." + data.getInt("TurntableOutput"))));
                int outputStatus = data.getInt("TurntableOutputStatus");
                tooltip.add(Component.translatable(outputStatus == 0
                        ? "gui.ad_astra_dyson.turntable.panel.output_ready"
                        : outputStatus == 1
                        ? "gui.ad_astra_dyson.turntable.panel.output_inward"
                        : "gui.ad_astra_dyson.turntable.panel.output_empty"));
                if (data.getBoolean("TurntableLegacyBelts")) {
                    tooltip.add(Component.translatable("gui.ad_astra_dyson.turntable.panel.legacy_layer"));
                }
            }
            if (!formed && data.contains("Reason") && accessor.getLevel() != null) {
                RegistryOps<Tag> ops = RegistryOps.create(NbtOps.INSTANCE, accessor.getLevel().registryAccess());
                var parsed = net.minecraft.network.chat.ComponentSerialization.CODEC.parse(ops, data.get("Reason"));
                parsed.result().ifPresent(tooltip::add);
            }
            int maxEnergy = data.getInt("MaxEnergy");
            if (maxEnergy > 0) {
                tooltip.add(Component.translatable("jade.ad_astra_dyson.controller.energy",
                        GuiRenderHelper.exact(data.getInt("Energy")), GuiRenderHelper.exact(maxEnergy)));
            }
        }

        @Override
        public ResourceLocation getUid() {
            return UID;
        }
    }
}
