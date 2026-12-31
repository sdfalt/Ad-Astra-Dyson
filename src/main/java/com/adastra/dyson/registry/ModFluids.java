package com.adastra.dyson.registry;

import com.adastra.dyson.AdAstraDyson;
import com.adastra.dyson.item.NonPlaceableBucketItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FlowingFluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/** All custom fluids, their liquid blocks and buckets. */
public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, AdAstraDyson.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, AdAstraDyson.MOD_ID);
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(AdAstraDyson.MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(AdAstraDyson.MOD_ID);

    public static final List<Supplier<? extends Item>> BUCKETS = new ArrayList<>();
    public static final Map<String, Entry> ALL = new LinkedHashMap<>();

    public static final class Entry {
        public final String name;
        public final DeferredHolder<FluidType, FluidType> type;
        public final DeferredHolder<Fluid, FlowingFluid> still;
        public final DeferredHolder<Fluid, FlowingFluid> flowing;
        public final DeferredBlock<LiquidBlock> block;
        public final DeferredItem<BucketItem> bucket;

        private Entry(String name, DeferredHolder<FluidType, FluidType> type,
                      DeferredHolder<Fluid, FlowingFluid> still, DeferredHolder<Fluid, FlowingFluid> flowing,
                      DeferredBlock<LiquidBlock> block, DeferredItem<BucketItem> bucket) {
            this.name = name;
            this.type = type;
            this.still = still;
            this.flowing = flowing;
            this.block = block;
            this.bucket = bucket;
        }

        public Fluid source() {
            return still.get();
        }

        public Item bucketItem() {
            return bucket.get();
        }
    }

    public static final Entry MOLTEN_REDSTONE = register("molten_redstone", 12, 2500, 4000, 1300);
    public static final Entry RESONANT_ENDER = register("resonant_molten_ender_pearl", 8, 3000, 3000, 1500);
    public static final Entry CRYOTHEUM_SOLUTION = register("cryotheum_solution", 4, 1800, 1200, 220);
    public static final Entry SUPERCOLD_CRYOTHEUM = register("supercold_cryotheum", 6, 1600, 900, 60);
    public static final Entry LIQUID_HYDROGEN = register("liquid_hydrogen", 2, 100, 200, 20);
    public static final Entry LIQUID_OXYGEN = register("liquid_oxygen", 2, 500, 300, 90);
    public static final Entry ROCKET_FUEL = register("advanced_rocket_fuel", 10, 900, 600, 300);

    private static Entry register(String name, int light, int density, int viscosity, int temperature) {
        DeferredHolder<FluidType, FluidType> type = FLUID_TYPES.register(name, () -> new FluidType(
                FluidType.Properties.create()
                        .descriptionId("fluid_type." + AdAstraDyson.MOD_ID + "." + name)
                        .density(density)
                        .viscosity(viscosity)
                        .temperature(temperature)
                        .lightLevel(light)
                        .canConvertToSource(false)));
        // The fluid instances read their properties from this one-element holder, filled right below.
        @SuppressWarnings("unchecked")
        BaseFlowingFluid.Properties[] props = new BaseFlowingFluid.Properties[1];
        DeferredHolder<Fluid, FlowingFluid> still = FLUIDS.register(name, () -> new BaseFlowingFluid.Source(props[0]));
        DeferredHolder<Fluid, FlowingFluid> flowing = FLUIDS.register("flowing_" + name,
                () -> new BaseFlowingFluid.Flowing(props[0]));
        DeferredBlock<LiquidBlock> block = BLOCKS.register(name, () -> new LiquidBlock(still.get(),
                BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable()));
        DeferredItem<BucketItem> bucket = ITEMS.register(name + "_bucket",
                () -> new NonPlaceableBucketItem(still.get(),
                        new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1)));
        props[0] = new BaseFlowingFluid.Properties(type, still, flowing)
                .block(block)
                .bucket(bucket)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .tickRate(10)
                .explosionResistance(100F);
        BUCKETS.add(bucket::get);
        Entry entry = new Entry(name, type, still, flowing, block, bucket);
        ALL.put(name, entry);
        return entry;
    }

    private ModFluids() {
    }

    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
    }
}
