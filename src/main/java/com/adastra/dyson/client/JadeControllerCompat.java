package com.adastra.dyson.client;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.block.ControllerBlock;
import com.adastra.dyson.block.EnergyPipeBlock;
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
