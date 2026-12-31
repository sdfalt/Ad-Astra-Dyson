package com.adastra.dyson.event;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.registry.ModBlockEntities;
import com.adastra.dyson.registry.ModFluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper;

/** Exposes item / energy / fluid capabilities of machines, hatches and controllers. */
@EventBusSubscriber(modid = AdAstraDyson.MOD_ID)
public final class ModCapabilities {
    private ModCapabilities() {
    }

    @SubscribeEvent
    public static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.MACHINE.get(),
                (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.MACHINE.get(),
                (be, side) -> be.getEnergyHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.MACHINE.get(),
                (be, side) -> be.getFluidHandler(side));

        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.HATCH.get(),
                (be, side) -> be.getItemHandler());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.HATCH.get(),
                (be, side) -> be.getEnergyHandler());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, ModBlockEntities.HATCH.get(),
                (be, side) -> be.getFluidHandler());

        // Cryo-solidified energy pipes buffer FE per segment (other pipe kinds return null here).
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.ENERGY_PIPE.get(),
                (be, side) -> be.getEnergyHandler());

        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.CONTROLLER.get(),
                (be, side) -> be.getPayloadHandler());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, ModBlockEntities.CONTROLLER.get(),
                (be, side) -> be.getEnergyHandler());

        // NeoForge only auto-registers the bucket item capability for the exact vanilla BucketItem
        // class. Our non-placeable buckets extend it, so expose the same fluid-container wrapper.
        for (ModFluids.Entry entry : ModFluids.ALL.values()) {
            event.registerItem(Capabilities.FluidHandler.ITEM,
                    (stack, ctx) -> new FluidBucketWrapper(stack), entry.bucketItem());
        }
    }
}
