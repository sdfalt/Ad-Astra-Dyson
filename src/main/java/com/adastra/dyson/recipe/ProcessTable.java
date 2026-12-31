package com.adastra.dyson.recipe;

import com.adastra.dyson.multiblock.MultiblockType;
import com.adastra.dyson.registry.ModFluids;
import com.adastra.dyson.registry.ModRegistry;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Single source of truth for every machine and multiblock process: processing time, energy draw,
 * inputs and outputs.
 *
 * <p>The runtime block entities ({@code MachineBlockEntity}, {@code ControllerBlockEntity})
 * execute these definitions, while the optional JEI/EMI integrations and the recipe-fill logic
 * display and index the very same objects. Previously the numbers were written out three times
 * (block entity literals, {@code IntegrationContent} display copies and generator scripts), so a
 * tuning change could silently desynchronise gameplay from the recipe viewer.</p>
 */
public final class ProcessTable {
    // ---- recipe ids shared by recipe-fill and JEI/EMI ----
    public static final String FRAME_CUTTER = "frame_cutter";
    public static final String LAVA_FURNACE = "lava_furnace";
    public static final String FLUID_TRANSPOSER = "fluid_transposer";
    public static final String ELECTROLYZER = "electrolyzer";
    public static final String FRAME_ASSEMBLER = "frame_assembler";
    public static final String SAIL_ASSEMBLER = "sail_assembler";

    // ---- single-block machine timings ----
    public static final int FRAME_CUTTER_TICKS = 40;
    public static final int FRAME_CUTTER_ENERGY = 20;
    public static final int FRAME_CUTTER_OUTPUT = 9;
    public static final int CRUSHER_TICKS = 40;
    public static final int CRUSHER_ENERGY = 20;
    public static final int ELECTROLYZER_TICKS = 100;
    public static final int ELECTROLYZER_ENERGY = 40;
    public static final int ELECTROLYZER_AMOUNT = 1_000;
    public static final int BUCKET_AMOUNT = 1_000;
    public static final int BUCKET_FILL_TICKS = 20;
    public static final int BUCKET_FILL_ENERGY = 10;
    public static final int BUCKET_EMPTY_TICKS = 20;
    public static final int PIPE_FILL_TICKS = 40;
    public static final int PIPE_FILL_ENERGY = 10;

    // ---- multiblock controller timings ----
    public static final int FRAME_ASSEMBLER_TICKS = 200;
    public static final int FRAME_ASSEMBLER_ENERGY = 25;
    public static final int SAIL_ASSEMBLER_TICKS = 150;
    public static final int SAIL_ASSEMBLER_ENERGY = 20;
    public static final int ASSEMBLY_TABLE_TICKS = 400;
    public static final int ASSEMBLY_TABLE_ENERGY = 50;
    public static final int FUEL_TOWER_TICKS = 200;
    public static final int FUEL_TOWER_ENERGY = 50;
    public static final int FUEL_TOWER_HYDROGEN = 1_000;
    public static final int FUEL_TOWER_OXYGEN = 1_000;
    public static final int FUEL_TOWER_FUEL = 2_000;
    public static final int DECONSTRUCTOR_TICKS = 100;
    public static final int DECONSTRUCTOR_ENERGY = 20;

    /** Lava furnace melt recipe: one item becomes a fluid. */
    public record MeltRecipe(Item input, Supplier<Fluid> fluid, int amount, int ticks, int energyPerTick) {
    }

    /**
     * Fluid transposer fill recipe: one item plus a fluid in the tank becomes one output item. The
     * fluid matcher may accept several fluids (cryo pipe shells accept either cryotheum fluid),
     * while {@code fluidDisplay} is the fluid JEI/EMI shows and defines the amount consumed.
     */
    public record FillRecipe(ItemStack input, Predicate<FluidStack> fluidMatcher, FluidStack fluidDisplay,
                             ItemStack output, int ticks, int energyPerTick) {
        public boolean matchesInput(ItemStack stack) {
            return stack.is(input.getItem());
        }

        public boolean matchesFluid(FluidStack stack) {
            return fluidMatcher.test(stack);
        }

        public int amount() {
            return fluidDisplay.getAmount();
        }
    }

    private static List<MeltRecipe> meltRecipes;
    private static List<FillRecipe> fillRecipes;
    private static List<MachineProcess> emptyRecipes;

    private ProcessTable() {
    }

    private static ItemStack stack(ItemLike item, int count) {
        return new ItemStack(item, count);
    }

    private static FluidStack fluid(Fluid fluid, int mb) {
        return new FluidStack(fluid, mb);
    }

    // ---- single-block machine tables ---------------------------------------------------------

    public static List<MeltRecipe> meltRecipes() {
        if (meltRecipes == null) {
            meltRecipes = List.of(
                    new MeltRecipe(Items.REDSTONE_BLOCK, () -> ModFluids.MOLTEN_REDSTONE.source(), 900, 100, 20),
                    new MeltRecipe(Items.ENDER_PEARL, () -> ModFluids.RESONANT_ENDER.source(), 250, 100, 20),
                    new MeltRecipe(ModRegistry.CRYOTHEUM_POWDER.get(), () -> ModFluids.CRYOTHEUM_SOLUTION.source(),
                            500, 80, 20),
                    new MeltRecipe(ModRegistry.CRYOTHEUM.get(), () -> ModFluids.SUPERCOLD_CRYOTHEUM.source(),
                            1_000, 100, 20));
        }
        return meltRecipes;
    }

    public static List<FillRecipe> fillRecipes() {
        if (fillRecipes == null) {
            List<FillRecipe> list = new ArrayList<>();
            // Empty bucket + 1000 mB of any mod fluid -> the matching bucket.
            for (ModFluids.Entry entry : ModFluids.ALL.values()) {
                list.add(new FillRecipe(new ItemStack(Items.BUCKET),
                        f -> f.getFluid() == entry.source(),
                        fluid(entry.source(), BUCKET_AMOUNT),
                        new ItemStack(entry.bucketItem()), BUCKET_FILL_TICKS, BUCKET_FILL_ENERGY));
            }
            // Empty pipe shells + molten fluid -> filled pipes.
            list.add(new FillRecipe(stack(ModRegistry.REDSTONE_ENERGY_PIPE_EMPTY.get(), 1),
                    f -> f.getFluid() == ModFluids.MOLTEN_REDSTONE.source(),
                    fluid(ModFluids.MOLTEN_REDSTONE.source(), 200),
                    stack(ModRegistry.REDSTONE_ENERGY_PIPE.get(), 1), PIPE_FILL_TICKS, PIPE_FILL_ENERGY));
            list.add(new FillRecipe(stack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE_EMPTY.get(), 1),
                    f -> f.getFluid() == ModFluids.CRYOTHEUM_SOLUTION.source()
                            || f.getFluid() == ModFluids.SUPERCOLD_CRYOTHEUM.source(),
                    fluid(ModFluids.CRYOTHEUM_SOLUTION.source(), 500),
                    stack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 1), PIPE_FILL_TICKS, PIPE_FILL_ENERGY));
            fillRecipes = List.copyOf(list);
        }
        return fillRecipes;
    }

    /** Emptying one of our buckets back into the tank: bucket -> empty bucket + 1000 mB fluid. */
    public static List<MachineProcess> emptyRecipes() {
        if (emptyRecipes == null) {
            List<MachineProcess> list = new ArrayList<>();
            for (ModFluids.Entry entry : ModFluids.ALL.values()) {
                list.add(MachineProcess.of(
                        List.of(new ItemStack(entry.bucketItem())), List.of(),
                        List.of(new ItemStack(Items.BUCKET)), List.of(fluid(entry.source(), BUCKET_AMOUNT)),
                        BUCKET_EMPTY_TICKS, 0));
            }
            emptyRecipes = List.copyOf(list);
        }
        return emptyRecipes;
    }

    // ---- single-block machine processes ------------------------------------------------------

    public static MachineProcess frameCutter() {
        return MachineProcess.of(
                List.of(stack(ModRegistry.SPECIAL_STEEL_BLOCK.get(), 1)), List.of(),
                List.of(stack(ModRegistry.SPECIAL_STEEL_FRAME.get(), FRAME_CUTTER_OUTPUT)), List.of(),
                FRAME_CUTTER_TICKS, FRAME_CUTTER_ENERGY);
    }

    public static List<MachineProcess> frameCutterRecipes() {
        return List.of(frameCutter());
    }

    public static List<MachineProcess> lavaFurnaceRecipes() {
        List<MachineProcess> list = new ArrayList<>();
        for (MeltRecipe recipe : meltRecipes()) {
            list.add(MachineProcess.of(
                    List.of(new ItemStack(recipe.input())), List.of(),
                    List.of(), List.of(fluid(recipe.fluid().get(), recipe.amount())),
                    recipe.ticks(), recipe.energyPerTick()));
        }
        return List.copyOf(list);
    }

    public static List<MachineProcess> fluidTransposerRecipes() {
        List<MachineProcess> list = new ArrayList<>();
        for (FillRecipe recipe : fillRecipes()) {
            list.add(MachineProcess.of(
                    List.of(recipe.input().copy()), List.of(recipe.fluidDisplay().copy()),
                    List.of(recipe.output().copy()), List.of(), recipe.ticks(), recipe.energyPerTick()));
        }
        list.addAll(emptyRecipes());
        return List.copyOf(list);
    }

    public static MachineProcess electrolyzer() {
        return MachineProcess.of(List.of(), List.of(fluid(Fluids.WATER, ELECTROLYZER_AMOUNT)), List.of(),
                List.of(fluid(ModFluids.LIQUID_HYDROGEN.source(), ELECTROLYZER_AMOUNT),
                        fluid(ModFluids.LIQUID_OXYGEN.source(), ELECTROLYZER_AMOUNT)),
                ELECTROLYZER_TICKS, ELECTROLYZER_ENERGY);
    }

    public static List<MachineProcess> electrolyzerRecipes() {
        List<FluidStack> outputs = List.of(
                fluid(ModFluids.LIQUID_HYDROGEN.source(), ELECTROLYZER_AMOUNT),
                fluid(ModFluids.LIQUID_OXYGEN.source(), ELECTROLYZER_AMOUNT));
        return List.of(
                MachineProcess.of(List.of(), List.of(fluid(Fluids.WATER, ELECTROLYZER_AMOUNT)), List.of(), outputs,
                        ELECTROLYZER_TICKS, ELECTROLYZER_ENERGY),
                MachineProcess.of(List.of(new ItemStack(Items.ICE)), List.of(), List.of(), outputs,
                        ELECTROLYZER_TICKS, ELECTROLYZER_ENERGY),
                MachineProcess.of(List.of(new ItemStack(Items.PACKED_ICE)), List.of(), List.of(), outputs,
                        ELECTROLYZER_TICKS, ELECTROLYZER_ENERGY));
    }

    // ---- multiblock controller processes -----------------------------------------------------

    public static MachineProcess frameAssembler() {
        return MachineProcess.of(
                List.of(stack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 32),
                        stack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 6)),
                List.of(),
                List.of(stack(ModRegistry.ORBITAL_FRAME_MODULE.get(), 1)), List.of(),
                FRAME_ASSEMBLER_TICKS, FRAME_ASSEMBLER_ENERGY);
    }

    public static MachineProcess sailAssembler() {
        return MachineProcess.of(
                List.of(stack(ModRegistry.LIGHTWEIGHT_SAIL_FRAME.get(), 4),
                        stack(ModRegistry.SOLAR_SAIL_MEMBRANE.get(), 4),
                        stack(ModRegistry.SAIL_ENERGY_CORE.get(), 1)),
                List.of(),
                List.of(stack(ModRegistry.SOLAR_SAIL_MODULE.get(), 1)), List.of(),
                SAIL_ASSEMBLER_TICKS, SAIL_ASSEMBLER_ENERGY);
    }

    public static MachineProcess assemblyTable() {
        return MachineProcess.of(
                List.of(stack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 6),
                        stack(ModRegistry.HARDENED_GLASS.get(), 4),
                        stack(ModRegistry.ELECTRUM_INGOT.get(), 4),
                        stack(ModRegistry.ENDER_INGOT.get(), 2),
                        stack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 2),
                        stack(ModRegistry.ROCKET_CONTROL_CORE_ASSEMBLY_STATION.get(), 1)),
                List.of(),
                List.of(stack(ModRegistry.LAUNCH_VEHICLE.get(), 1)),
                List.of(), ASSEMBLY_TABLE_TICKS, ASSEMBLY_TABLE_ENERGY);
    }

    public static MachineProcess fuelTower() {
        return MachineProcess.of(
                List.of(stack(ModRegistry.DESH_POWDER.get(), 1)),
                List.of(fluid(ModFluids.LIQUID_HYDROGEN.source(), FUEL_TOWER_HYDROGEN),
                        fluid(ModFluids.LIQUID_OXYGEN.source(), FUEL_TOWER_OXYGEN)),
                List.of(),
                List.of(fluid(ModFluids.ROCKET_FUEL.source(), FUEL_TOWER_FUEL)),
                FUEL_TOWER_TICKS, FUEL_TOWER_ENERGY);
    }

    public static MachineProcess deconstructorFrame() {
        return MachineProcess.of(
                List.of(stack(ModRegistry.ORBITAL_FRAME_MODULE.get(), 1)), List.of(),
                List.of(stack(ModRegistry.SPECIAL_STEEL_FRAME.get(), 24),
                        stack(ModRegistry.CRYO_INFUSED_ENERGY_PIPE.get(), 4)), List.of(),
                DECONSTRUCTOR_TICKS, DECONSTRUCTOR_ENERGY);
    }

    public static MachineProcess deconstructorSail() {
        return MachineProcess.of(
                List.of(stack(ModRegistry.SOLAR_SAIL_MODULE.get(), 1)), List.of(),
                List.of(stack(ModRegistry.LIGHTWEIGHT_SAIL_FRAME.get(), 2),
                        stack(ModRegistry.SOLAR_SAIL_MEMBRANE.get(), 2)), List.of(),
                DECONSTRUCTOR_TICKS, DECONSTRUCTOR_ENERGY);
    }

    public static List<MachineProcess> frameAssemblerRecipes() {
        return List.of(frameAssembler());
    }

    public static List<MachineProcess> sailAssemblerRecipes() {
        return List.of(sailAssembler());
    }

    public static List<MachineProcess> assemblyTableRecipes() {
        return List.of(assemblyTable());
    }

    public static List<MachineProcess> fuelTowerRecipes() {
        return List.of(fuelTower());
    }

    public static List<MachineProcess> deconstructorRecipes() {
        return List.of(deconstructorFrame(), deconstructorSail());
    }

    /**
     * Recipes a formed multiblock controller produces: what the structure crafts, not the recipe
     * that builds the structure itself. Structures without an item/fluid recipe return an empty list.
     */
    public static List<MachineProcess> structureProcesses(MultiblockType type) {
        if (type == null) {
            return List.of();
        }
        return switch (type.kind) {
            case FRAME_ASSEMBLER -> frameAssemblerRecipes();
            case SAIL_ASSEMBLER -> sailAssemblerRecipes();
            case FUEL_TOWER -> fuelTowerRecipes();
            case ASSEMBLY_TABLE -> assemblyTableRecipes();
            case DECONSTRUCTOR -> deconstructorRecipes();
            default -> List.of();
        };
    }

    /** Recipe list for a recipe id used by the fill logic, or {@code null} for an unknown id. */
    @Nullable
    public static List<MachineProcess> recipes(String recipeId) {
        if (recipeId == null) {
            return null;
        }
        return switch (recipeId) {
            case FRAME_CUTTER -> frameCutterRecipes();
            case LAVA_FURNACE -> lavaFurnaceRecipes();
            case FLUID_TRANSPOSER -> fluidTransposerRecipes();
            case ELECTROLYZER -> electrolyzerRecipes();
            case FRAME_ASSEMBLER -> frameAssemblerRecipes();
            case SAIL_ASSEMBLER -> sailAssemblerRecipes();
            default -> null;
        };
    }
}
