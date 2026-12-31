package com.example.campusdeco;

import com.example.campusdeco.registry.ModBlocks;
import com.example.campusdeco.registry.ModCreativeTabs;
import com.example.campusdeco.registry.ModItems;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/**
 * Campus Deco - decorative blocks for rebuilding a real campus in Minecraft.
 *
 * <p>Entry point. Every registry (blocks / items / creative tabs) is created in its own
 * class and registered here on the mod event bus.</p>
 */
@Mod(CampusDeco.MOD_ID)
public class CampusDeco {

    /** Mod id, also used as the resource namespace (assets/campusdeco, data/campusdeco). */
    public static final String MOD_ID = "campusdeco";

    public CampusDeco(IEventBus modEventBus, ModContainer modContainer) {
        ModBlocks.BLOCKS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModCreativeTabs.TABS.register(modEventBus);
    }
}
