package com.wally.coffee.plant;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wally.coffee.registry.ModRecipes;

import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.TransmuteRecipe;
import net.minecraft.world.item.crafting.TransmuteResult;

/**
 * {@code coffeebarista:pulping}: vanilla's {@code crafting_transmute} (one input and one material give the result, with
 * every data component of the input, such as a cherry's genetics), except that the material stays in the grid as it was.
 * Cherries are rinsed in a water bucket without emptying it, so shift-click pulps a whole stack.
 */
public class PulpingRecipe extends TransmuteRecipe {
    public static final MapCodec<PulpingRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
            CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(recipe -> recipe.bookInfo),
            Ingredient.CODEC.fieldOf("input").forGetter(recipe -> recipe.pulped),
            Ingredient.CODEC.fieldOf("material").forGetter(recipe -> recipe.kept),
            TransmuteResult.CODEC.fieldOf("result").forGetter(recipe -> recipe.made))
            .apply(i, PulpingRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, PulpingRecipe> STREAM_CODEC = StreamCodec.composite(
            Recipe.CommonInfo.STREAM_CODEC, recipe -> recipe.commonInfo,
            CraftingRecipe.CraftingBookInfo.STREAM_CODEC, recipe -> recipe.bookInfo,
            Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.pulped,
            Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.kept,
            TransmuteResult.STREAM_CODEC, recipe -> recipe.made,
            PulpingRecipe::new);
    public static final RecipeSerializer<PulpingRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    // The parent keeps these private, so a copy is kept for the codecs and the remainder
    private final Ingredient pulped;
    private final Ingredient kept;
    private final TransmuteResult made;

    public PulpingRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, Ingredient input, Ingredient material,
            TransmuteResult result) {
        super(commonInfo, bookInfo, input, material, TransmuteRecipe.DEFAULT_MATERIAL_COUNT, result, false);
        this.pulped = input;
        this.kept = material;
        this.made = result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput grid) {
        NonNullList<ItemStack> remaining = super.getRemainingItems(grid);
        for (int slot = 0; slot < grid.size(); slot++) {
            ItemStack stack = grid.getItem(slot);
            if (!stack.isEmpty() && !this.pulped.test(stack) && this.kept.test(stack)) {
                remaining.set(slot, stack.copyWithCount(1));
            }
        }
        return remaining;
    }

    @Override
    public RecipeSerializer<TransmuteRecipe> getSerializer() {
        return castSerializer();
    }

    @SuppressWarnings("unchecked")
    private static RecipeSerializer<TransmuteRecipe> castSerializer() {
        return (RecipeSerializer<TransmuteRecipe>) (RecipeSerializer<?>) ModRecipes.PULPING.get();
    }
}
