package com.adastra.dyson.recipe;

import com.adastra.dyson.registry.ModRecipes;
import com.adastra.dyson.registry.ModRegistry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * Crafting-table crushing: crusher hammer + ingredient -> powder.
 * The hammer loses one durability per craft and breaks when its durability runs out.
 */
public class CrushingRecipe extends CustomRecipe {
    private final Ingredient ingredient;
    private final ItemStack result;

    public CrushingRecipe(Ingredient ingredient, ItemStack result) {
        super(CraftingBookCategory.MISC);
        this.ingredient = ingredient;
        this.result = result;
    }

    public Ingredient ingredient() {
        return ingredient;
    }

    public ItemStack result() {
        return result;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        int hammerSlot = -1;
        int ingredientSlot = -1;
        int nonEmpty = 0;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            nonEmpty++;
            if (hammerSlot < 0 && stack.is(ModRegistry.CRUSHER_HAMMER.get())) {
                hammerSlot = i;
            } else if (ingredientSlot < 0 && ingredient.test(stack)) {
                ingredientSlot = i;
            }
        }
        return nonEmpty == 2 && hammerSlot >= 0 && ingredientSlot >= 0;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.is(ModRegistry.CRUSHER_HAMMER.get())) {
                ItemStack hammer = stack.copy();
                hammer.setDamageValue(hammer.getDamageValue() + 1);
                if (hammer.getDamageValue() >= hammer.getMaxDamage()) {
                    hammer = ItemStack.EMPTY;
                }
                remaining.set(i, hammer);
            }
        }
        return remaining;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.CRUSHING_SERIALIZER.get();
    }

    public static class Serializer implements RecipeSerializer<CrushingRecipe> {
        public static final MapCodec<CrushingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(recipe -> recipe.ingredient),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(recipe -> recipe.result)
        ).apply(instance, CrushingRecipe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, CrushingRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.ingredient,
                ItemStack.STREAM_CODEC, recipe -> recipe.result,
                CrushingRecipe::new);

        @Override
        public MapCodec<CrushingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, CrushingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
