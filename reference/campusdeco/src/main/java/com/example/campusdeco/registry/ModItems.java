package com.example.campusdeco.registry;

import com.example.campusdeco.CampusDeco;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** All items of the mod (block items are registered here as well). */
public final class ModItems {

    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CampusDeco.MOD_ID);

    public static final DeferredItem<BlockItem> TIERED_STEPS =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS);
    public static final DeferredItem<BlockItem> TIERED_STEPS_HALF_FRONT =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_HALF_FRONT);
    public static final DeferredItem<BlockItem> TIERED_STEPS_HALF =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_HALF);
    public static final DeferredItem<BlockItem> TIERED_STEPS_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_TILE);
    public static final DeferredItem<BlockItem> TIERED_STEPS_HALF_FRONT_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_HALF_FRONT_TILE);
    public static final DeferredItem<BlockItem> TIERED_STEPS_HALF_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_HALF_TILE);
    public static final DeferredItem<BlockItem> TIERED_STEPS_CHAMFER =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_CHAMFER);
    public static final DeferredItem<BlockItem> TIERED_STEPS_CHAMFER_HALF_FRONT =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_CHAMFER_HALF_FRONT);
    public static final DeferredItem<BlockItem> TIERED_STEPS_CHAMFER_HALF =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_CHAMFER_HALF);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS_HALF_FRONT =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS_HALF_FRONT);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS_HALF =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS_HALF);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS_TILE);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS_HALF_FRONT_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS_HALF_FRONT_TILE);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS_HALF_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS_HALF_TILE);
    public static final DeferredItem<BlockItem> CORNER_STEPS =
            ITEMS.registerSimpleBlockItem(ModBlocks.CORNER_STEPS);
    public static final DeferredItem<BlockItem> CORNER_STEPS_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.CORNER_STEPS_TILE);
    public static final DeferredItem<BlockItem> TIERED_STEPS_RAIL_FRONT =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_RAIL_FRONT);
    public static final DeferredItem<BlockItem> TIERED_STEPS_RAIL =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_RAIL);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS_RAIL_FRONT =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS_RAIL_FRONT);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS_RAIL =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS_RAIL);
    public static final DeferredItem<BlockItem> TIERED_STEPS_RAIL_FRONT_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_RAIL_FRONT_TILE);
    public static final DeferredItem<BlockItem> TIERED_STEPS_RAIL_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_RAIL_TILE);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS_RAIL_FRONT_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS_RAIL_FRONT_TILE);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS_RAIL_TILE =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS_RAIL_TILE);

    public static final DeferredItem<BlockItem> CERAMIC_WALL = ITEMS.registerSimpleBlockItem(ModBlocks.CERAMIC_WALL);
    public static final DeferredItem<BlockItem> TIERED_STEPS_TILE_MIRRORED =
            ITEMS.registerSimpleBlockItem(ModBlocks.TIERED_STEPS_TILE_MIRRORED);
    public static final DeferredItem<BlockItem> DIAGONAL_STEPS_TILE_MIRRORED =
            ITEMS.registerSimpleBlockItem(ModBlocks.DIAGONAL_STEPS_TILE_MIRRORED);
    public static final DeferredItem<BlockItem> CORNER_STEPS_TILE_MIRRORED =
            ITEMS.registerSimpleBlockItem(ModBlocks.CORNER_STEPS_TILE_MIRRORED);

    private ModItems() {
    }
}