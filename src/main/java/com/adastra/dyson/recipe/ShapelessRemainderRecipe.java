package com.adastra.dyson.recipe;

import com.adastra.dyson.registry.ModRecipes;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Shapeless crafting recipe that returns a container remainder (for example the empty bucket
 * used in the ender powder recipe: tin x2 + silver + platinum + resonant ender pearl bucket).
 *
 * <p>Implements {@link CraftingRecipe} directly instead of extending {@code CustomRecipe}: custom
 * recipes are marked special and hidden by JEI/EMI, while this recipe has a concrete ingredient
 * list and should be visible in recipe viewers as a regular shapeless craft.</p>
 */
public class ShapelessRemainderRecipe implements CraftingRecipe {
    private final List<Ingredient> ingredients;
    private final Ingredient container;
    private final ItemStack remainder;
    private final ItemStack result;

    public ShapelessRemainderRecipe(List<Ingredient> ingredients, Ingredient container, ItemStack remainder, ItemStack result) {
        this.ingredients = List.copyOf(ingredients);
        this.container = container;
        this.remainder = remainder;
        this.result = result;
    }

    @Override
    public CraftingBookCategory category() {
        return CraftingBookCategory.MISC;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.isEmpty()) {
                stacks.add(stack);
            }
        }
        if (stacks.size() != ingredients.size()) {
            return false;
        }
        boolean[] used = new boolean[stacks.size()];
        boolean containerFound = false;
        for (Ingredient ingredient : ingredients) {
            boolean matched = false;
            for (int i = 0; i < stacks.size(); i++) {
                if (!used[i] && ingredient.test(stacks.get(i))) {
                    used[i] = true;
                    matched = true;
                    if (container.test(stacks.get(i))) {
                        containerFound = true;
                    }
                    break;
                }
            }
            if (!matched) {
                return false;
            }
        }
        return containerFound;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= ingredients.size();
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.addAll(ingredients);
        return list;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.isEmpty() && container.test(stack)) {
                remaining.set(i, remainder.copy());
                break;
            }
        }
        return remaining;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.SHAPELESS_REMAINDER_SERIALIZER.get();
    }

    public static class Serializer implements RecipeSerializer<ShapelessRemainderRecipe> {
        public static final MapCodec<ShapelessRemainderRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.LIST_CODEC.fieldOf("ingredients").forGetter(recipe -> recipe.ingredients),
                Ingredient.CODEC_NONEMPTY.fieldOf("container").forGetter(recipe -> recipe.container),
                ItemStack.STRICT_CODEC.fieldOf("remainder").forGetter(recipe -> recipe.remainder),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(recipe -> recipe.result)
        ).apply(instance, ShapelessRemainderRecipe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, List<Ingredient>> LIST_STREAM_CODEC =
                ByteBufCodecs.collection(ArrayList::new, Ingredient.CONTENTS_STREAM_CODEC);

        public static final StreamCodec<RegistryFriendlyByteBuf, ShapelessRemainderRecipe> STREAM_CODEC = StreamCodec.composite(
                LIST_STREAM_CODEC, recipe -> recipe.ingredients,
                Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.container,
                ItemStack.STREAM_CODEC, recipe -> recipe.remainder,
                ItemStack.STREAM_CODEC, recipe -> recipe.result,
                ShapelessRemainderRecipe::new);

        @Override
        public MapCodec<ShapelessRemainderRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ShapelessRemainderRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
