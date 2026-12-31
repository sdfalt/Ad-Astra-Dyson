package com.adastra.dyson.registry;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.menu.ControllerMenu;
import com.adastra.dyson.menu.HatchMenu;
import com.adastra.dyson.menu.MachineMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Menu types for the machine, hatch and controller screens. */
public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, AdAstraDyson.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<MachineMenu>> MACHINE =
            MENUS.register("machine", () -> IMenuTypeExtension.create(MachineMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<HatchMenu>> HATCH =
            MENUS.register("hatch", () -> IMenuTypeExtension.create(HatchMenu::new));

    public static final DeferredHolder<MenuType<?>, MenuType<ControllerMenu>> CONTROLLER =
            MENUS.register("controller", () -> IMenuTypeExtension.create(ControllerMenu::new));

    private ModMenus() {
    }

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
