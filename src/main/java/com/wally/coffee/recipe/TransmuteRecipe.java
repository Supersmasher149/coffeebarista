package com.wally.coffee.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wally.coffee.registry.ModRecipes;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * {@code coffeebarista:crafting_transmute}: Minecraft 1.21.1 has no {@code minecraft:crafting_transmute} (it arrived in
 * 1.21.2), so this is the same recipe for this version. One {@code input} and one {@code material} in the grid give the
 * {@code result}, which carries every data component of the input, such as a cherry's genetics. The material is used up.
 */
public class TransmuteRecipe implements CraftingRecipe {
    private final CraftingBookCategory category;
    private final Ingredient input;
    private final Ingredient material;
    private final ItemStack result;

    public TransmuteRecipe(CraftingBookCategory category, Ingredient input, Ingredient material, ItemStack result) {
        this.category = category;
        this.input = input;
        this.material = material;
        this.result = result;
    }

    @Override
    public boolean matches(CraftingInput grid, Level level) {
        if (grid.ingredientCount() != 2) {
            return false;
        }
        boolean hasInput = false;
        boolean hasMaterial = false;
        for (ItemStack stack : grid.items()) {
            if (stack.isEmpty()) {
                continue;
            }
            if (!hasInput && this.input.test(stack)) {
                hasInput = true;
            } else if (!hasMaterial && this.material.test(stack)) {
                hasMaterial = true;
            } else {
                return false;
            }
        }
        return hasInput && hasMaterial;
    }

    @Override
    public ItemStack assemble(CraftingInput grid, HolderLookup.Provider registries) {
        for (ItemStack stack : grid.items()) {
            if (!stack.isEmpty() && this.input.test(stack)) {
                ItemStack made = this.result.copy();
                made.applyComponents(stack.getComponentsPatch());
                return made;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        return NonNullList.of(Ingredient.EMPTY, this.input, this.material);
    }

    @Override
    public CraftingBookCategory category() {
        return this.category;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.TRANSMUTE.get();
    }

    public static class Serializer implements RecipeSerializer<TransmuteRecipe> {
        private static final MapCodec<TransmuteRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(TransmuteRecipe::category),
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(recipe -> recipe.input),
                Ingredient.CODEC_NONEMPTY.fieldOf("material").forGetter(recipe -> recipe.material),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(recipe -> recipe.result))
                .apply(i, TransmuteRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, TransmuteRecipe> STREAM_CODEC = StreamCodec.composite(
                CraftingBookCategory.STREAM_CODEC, TransmuteRecipe::category,
                Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.input,
                Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.material,
                ItemStack.STREAM_CODEC, recipe -> recipe.result,
                TransmuteRecipe::new);

        @Override
        public MapCodec<TransmuteRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, TransmuteRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
