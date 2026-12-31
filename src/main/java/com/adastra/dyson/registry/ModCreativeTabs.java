package com.adastra.dyson.registry;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.Config;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, AdAstraDyson.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN =
            TABS.register("main", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + AdAstraDyson.MOD_ID + ".main"))
                    .icon(() -> new ItemStack(ModRegistry.CREATIVE_ITEMS.get(0).get()))
                    .displayItems((parameters, output) -> {
                        for (Supplier<? extends Item> item : ModRegistry.CREATIVE_ITEMS) {
                            Item value = item.get();
                            if (value == ModRegistry.LAUNCH_VEHICLE.get()) {
                                ItemStack rocket = new ItemStack(value);
                                rocket.set(ModComponents.ROCKET_FUEL.get(), Config.ROCKET_FUEL_CAPACITY.get());
                                output.accept(rocket);
                            } else {
                                output.accept(value);
                            }
                        }
                        for (Supplier<? extends Item> item : ModFluids.BUCKETS) {
                            output.accept(item.get());
                        }
                    })
                    .withTabsBefore(CreativeModeTabs.INGREDIENTS)
                    .build());

    private ModCreativeTabs() {
    }

    public static void register(IEventBus modEventBus) {
        TABS.register(modEventBus);
    }
}
