package itprojection;

import itprojection.common.items.CreativeStructurePlacer;
import itprojection.common.items.ProjectionTool;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(ITProjection.MODID)
public final class ITProjection {
    public static final String MODID = "itprojection";

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredItem<Item> PROJECTION_TOOL =
            ITEMS.register("projection_tool", ProjectionTool::new);
    public static final DeferredItem<Item> CREATIVE_STRUCTURE_PLACER =
            ITEMS.register("creative_structure_placer", CreativeStructurePlacer::new);

    public ITProjection(IEventBus modBus) {
        modBus.addListener(itprojection.network.ProjectionNetwork::onRegisterPayloads);
        ITEMS.register(modBus);
        TABS.register("main", () -> CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .title(Component.translatable("itemGroup.itprojection"))
                .icon(() -> new ItemStack(PROJECTION_TOOL.get()))
                .displayItems((params, output) -> {
                    output.accept(PROJECTION_TOOL.get());
                    output.accept(CREATIVE_STRUCTURE_PLACER.get());
                })
                .build());
        TABS.register(modBus);
    }
}
