package com.example.campusdeco.registry;

import com.example.campusdeco.CampusDeco;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Creative tab shown in the creative inventory. */
public final class ModCreativeTabs {

    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, CampusDeco.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.campusdeco"))
                    .icon(() -> new ItemStack(ModItems.TIERED_STEPS.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.TIERED_STEPS.get());
                        output.accept(ModItems.TIERED_STEPS_HALF_FRONT.get());
                        output.accept(ModItems.TIERED_STEPS_HALF.get());
                        output.accept(ModItems.TIERED_STEPS_TILE.get());
                        output.accept(ModItems.TIERED_STEPS_HALF_FRONT_TILE.get());
                        output.accept(ModItems.TIERED_STEPS_HALF_TILE.get());
                        output.accept(ModItems.TIERED_STEPS_CHAMFER.get());
                        output.accept(ModItems.TIERED_STEPS_CHAMFER_HALF_FRONT.get());
                        output.accept(ModItems.TIERED_STEPS_CHAMFER_HALF.get());
                        output.accept(ModItems.DIAGONAL_STEPS.get());
                        output.accept(ModItems.DIAGONAL_STEPS_HALF_FRONT.get());
                        output.accept(ModItems.DIAGONAL_STEPS_HALF.get());
                        output.accept(ModItems.DIAGONAL_STEPS_TILE.get());
                        output.accept(ModItems.DIAGONAL_STEPS_HALF_FRONT_TILE.get());
                        output.accept(ModItems.DIAGONAL_STEPS_HALF_TILE.get());
                        output.accept(ModItems.CORNER_STEPS.get());
                        output.accept(ModItems.CORNER_STEPS_TILE.get());
                        output.accept(ModItems.CERAMIC_WALL.get());
                        output.accept(ModItems.TIERED_STEPS_TILE_MIRRORED.get());
                        output.accept(ModItems.DIAGONAL_STEPS_TILE_MIRRORED.get());
                        output.accept(ModItems.CORNER_STEPS_TILE_MIRRORED.get());
                        output.accept(ModItems.TIERED_STEPS_RAIL_FRONT.get());
                        output.accept(ModItems.TIERED_STEPS_RAIL.get());
                        output.accept(ModItems.DIAGONAL_STEPS_RAIL_FRONT.get());
                        output.accept(ModItems.DIAGONAL_STEPS_RAIL.get());
                        output.accept(ModItems.TIERED_STEPS_RAIL_FRONT_TILE.get());
                        output.accept(ModItems.TIERED_STEPS_RAIL_TILE.get());
                        output.accept(ModItems.DIAGONAL_STEPS_RAIL_FRONT_TILE.get());
                        output.accept(ModItems.DIAGONAL_STEPS_RAIL_TILE.get());
                    })
                    .build());

    private ModCreativeTabs() {
    }
}