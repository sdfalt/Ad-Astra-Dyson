package com.example.campusdeco.registry;

import com.example.campusdeco.CampusDeco;
import com.example.campusdeco.block.CeramicWallBlock;
import com.example.campusdeco.block.CornerStepsBlock;
import com.example.campusdeco.block.DiagonalStepsBlock;
import com.example.campusdeco.block.RailBlock;
import com.example.campusdeco.block.TieredStepsBlock;
import com.example.campusdeco.block.TieredStepsChamferBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/** All blocks of the mod. */
public final class ModBlocks {

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CampusDeco.MOD_ID);

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of()
                .strength(1.5F, 6.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .requiresCorrectToolForDrops();
    }

    private static BlockBehaviour.Properties chamferStone() {
        return BlockBehaviour.Properties.of()
                .strength(1.0F, 4.0F)
                .sound(SoundType.STONE)
                .noOcclusion()
                .requiresCorrectToolForDrops();
    }

    // ---- tiered steps: full / front half / back half (plain + ceramic) ---
    public static final DeferredBlock<TieredStepsBlock> TIERED_STEPS = BLOCKS.registerBlock(
            "tiered_steps", properties -> new TieredStepsBlock(properties, 0.0, 1.0, false), stone());
    public static final DeferredBlock<TieredStepsBlock> TIERED_STEPS_HALF_FRONT = BLOCKS.registerBlock(
            "tiered_steps_half_front", properties -> new TieredStepsBlock(properties, 0.0, 0.5, false), stone());
    public static final DeferredBlock<TieredStepsBlock> TIERED_STEPS_HALF = BLOCKS.registerBlock(
            "tiered_steps_half", properties -> new TieredStepsBlock(properties, 0.5, 1.0, false), stone());

    public static final DeferredBlock<TieredStepsBlock> TIERED_STEPS_TILE = BLOCKS.registerBlock(
            "tiered_steps_tile", properties -> new TieredStepsBlock(properties, 0.0, 1.0, true), stone());
    public static final DeferredBlock<TieredStepsBlock> TIERED_STEPS_HALF_FRONT_TILE = BLOCKS.registerBlock(
            "tiered_steps_half_front_tile", properties -> new TieredStepsBlock(properties, 0.0, 0.5, true), stone());
    public static final DeferredBlock<TieredStepsBlock> TIERED_STEPS_HALF_TILE = BLOCKS.registerBlock(
            "tiered_steps_half_tile", properties -> new TieredStepsBlock(properties, 0.5, 1.0, true), stone());

    // ---- chamfer (no ceramic variant) ------------------------------------
    public static final DeferredBlock<TieredStepsChamferBlock> TIERED_STEPS_CHAMFER = BLOCKS.registerBlock(
            "tiered_steps_chamfer", properties -> new TieredStepsChamferBlock(properties, 0.0, 1.0),
            chamferStone());
    public static final DeferredBlock<TieredStepsChamferBlock> TIERED_STEPS_CHAMFER_HALF_FRONT =
            BLOCKS.registerBlock("tiered_steps_chamfer_half_front",
                    properties -> new TieredStepsChamferBlock(properties, 0.0, 0.5), chamferStone());
    public static final DeferredBlock<TieredStepsChamferBlock> TIERED_STEPS_CHAMFER_HALF =
            BLOCKS.registerBlock("tiered_steps_chamfer_half",
                    properties -> new TieredStepsChamferBlock(properties, 0.5, 1.0), chamferStone());

    // ---- diagonal band (plain + ceramic) ---------------------------------
    public static final DeferredBlock<DiagonalStepsBlock> DIAGONAL_STEPS = BLOCKS.registerBlock(
            "diagonal_steps", properties -> new DiagonalStepsBlock(properties, 0.0, 1.0, false), stone());
    public static final DeferredBlock<DiagonalStepsBlock> DIAGONAL_STEPS_HALF_FRONT = BLOCKS.registerBlock(
            "diagonal_steps_half_front", properties -> new DiagonalStepsBlock(properties, 0.0, 0.5, false), stone());
    public static final DeferredBlock<DiagonalStepsBlock> DIAGONAL_STEPS_HALF = BLOCKS.registerBlock(
            "diagonal_steps_half", properties -> new DiagonalStepsBlock(properties, 0.5, 1.0, false), stone());

    public static final DeferredBlock<DiagonalStepsBlock> DIAGONAL_STEPS_TILE = BLOCKS.registerBlock(
            "diagonal_steps_tile", properties -> new DiagonalStepsBlock(properties, 0.0, 1.0, true), stone());
    public static final DeferredBlock<DiagonalStepsBlock> DIAGONAL_STEPS_HALF_FRONT_TILE = BLOCKS.registerBlock(
            "diagonal_steps_half_front_tile", properties -> new DiagonalStepsBlock(properties, 0.0, 0.5, true), stone());
    public static final DeferredBlock<DiagonalStepsBlock> DIAGONAL_STEPS_HALF_TILE = BLOCKS.registerBlock(
            "diagonal_steps_half_tile", properties -> new DiagonalStepsBlock(properties, 0.5, 1.0, true), stone());

    // ---- corner (plain + ceramic) ----------------------------------------
    public static final DeferredBlock<CornerStepsBlock> CORNER_STEPS = BLOCKS.registerBlock(
            "corner_steps", properties -> new CornerStepsBlock(properties, false), stone());
    public static final DeferredBlock<CornerStepsBlock> CORNER_STEPS_TILE = BLOCKS.registerBlock(
            "corner_steps_tile", properties -> new CornerStepsBlock(properties, true), stone());

    // ---- half blocks with a hand rail (plain + ceramic) ------------------
    public static final DeferredBlock<RailBlock> TIERED_STEPS_RAIL_FRONT = BLOCKS.registerBlock(
            "tiered_steps_half_front_rail",
            properties -> new RailBlock(properties, RailBlock.Kind.TIERED, 0.0, 0.5, false), stone());
    public static final DeferredBlock<RailBlock> TIERED_STEPS_RAIL = BLOCKS.registerBlock(
            "tiered_steps_half_rail",
            properties -> new RailBlock(properties, RailBlock.Kind.TIERED, 0.5, 1.0, false), stone());
    public static final DeferredBlock<RailBlock> DIAGONAL_STEPS_RAIL_FRONT = BLOCKS.registerBlock(
            "diagonal_steps_half_front_rail",
            properties -> new RailBlock(properties, RailBlock.Kind.DIAGONAL, 0.0, 0.5, false), stone());
    public static final DeferredBlock<RailBlock> DIAGONAL_STEPS_RAIL = BLOCKS.registerBlock(
            "diagonal_steps_half_rail",
            properties -> new RailBlock(properties, RailBlock.Kind.DIAGONAL, 0.5, 1.0, false), stone());

    public static final DeferredBlock<RailBlock> TIERED_STEPS_RAIL_FRONT_TILE = BLOCKS.registerBlock(
            "tiered_steps_half_front_rail_tile",
            properties -> new RailBlock(properties, RailBlock.Kind.TIERED, 0.0, 0.5, true), stone());
    public static final DeferredBlock<RailBlock> TIERED_STEPS_RAIL_TILE = BLOCKS.registerBlock(
            "tiered_steps_half_rail_tile",
            properties -> new RailBlock(properties, RailBlock.Kind.TIERED, 0.5, 1.0, true), stone());
    public static final DeferredBlock<RailBlock> DIAGONAL_STEPS_RAIL_FRONT_TILE = BLOCKS.registerBlock(
            "diagonal_steps_half_front_rail_tile",
            properties -> new RailBlock(properties, RailBlock.Kind.DIAGONAL, 0.0, 0.5, true), stone());
    public static final DeferredBlock<RailBlock> DIAGONAL_STEPS_RAIL_TILE = BLOCKS.registerBlock(
            "diagonal_steps_half_rail_tile",
            properties -> new RailBlock(properties, RailBlock.Kind.DIAGONAL, 0.5, 1.0, true), stone());

    // ---- mirrored ceramic variants (panel on the other side) -------------
    public static final DeferredBlock<TieredStepsBlock> TIERED_STEPS_TILE_MIRRORED = BLOCKS.registerBlock(
            "tiered_steps_tile_mirrored", properties -> new TieredStepsBlock(properties, 0.0, 1.0, true), stone());
    public static final DeferredBlock<DiagonalStepsBlock> DIAGONAL_STEPS_TILE_MIRRORED = BLOCKS.registerBlock(
            "diagonal_steps_tile_mirrored", properties -> new DiagonalStepsBlock(properties, 0.0, 1.0, true), stone());
    public static final DeferredBlock<CornerStepsBlock> CORNER_STEPS_TILE_MIRRORED = BLOCKS.registerBlock(
            "corner_steps_tile_mirrored", properties -> new CornerStepsBlock(properties, true), stone());

    // ---- standalone ceramic wall panel -----------------------------------
    public static final DeferredBlock<CeramicWallBlock> CERAMIC_WALL = BLOCKS.registerBlock(
            "ceramic_wall", CeramicWallBlock::new, stone());

    private ModBlocks() {
    }
}
