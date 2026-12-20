package com.wally.coffee.plant;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.wally.coffee.registry.ModRecipes;
import org.jetbrains.annotations.Nullable;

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
 * {@code coffeebarista:pulping}: one {@code input} and one {@code material} in the grid give the {@code result}, which
 * carries every data component of the input, such as a cherry's genetics, and returns the material as a crafting remainder.
 * Cherries are rinsed in a water bucket without emptying it, so shift-click pulps a whole stack. On master this extends
 * vanilla's {@code TransmuteRecipe}, which 1.21.1 lacks (it arrived in 1.21.2), so here it is written out in full.
 */
public class PulpingRecipe implements CraftingRecipe {
    private final CraftingBookCategory category;
    private final Ingredient input;
    private final Ingredient material;
    private final ItemStack result;

    public PulpingRecipe(CraftingBookCategory category, Ingredient input, Ingredient material, ItemStack result) {
        this.category = category;
        this.input = input;
        this.material = material;
        this.result = result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput grid) {
        NonNullList<ItemStack> remaining = CraftingRecipe.super.getRemainingItems(grid);
        Slots slots = this.matchingSlots(grid);
        if (slots != null) {
            remaining.set(slots.material(), grid.getItem(slots.material()).copyWithCount(1));
        }
        return remaining;
    }

    @Override
    public boolean matches(CraftingInput grid, Level level) {
        Slots slots = this.matchingSlots(grid);
        if (slots == null) {
            return false;
        }
        ItemStack source = grid.getItem(slots.input());
        return this.result.getCount() != 1 || !ItemStack.isSameItemSameComponents(source, this.transmute(source));
    }

    private @Nullable Slots matchingSlots(CraftingInput grid) {
        if (grid.ingredientCount() != 2) {
            return null;
        }
        int inputSlot = -1;
        int materialSlot = -1;
        for (int slot = 0; slot < grid.size(); slot++) {
            ItemStack stack = grid.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            // Like TransmuteRecipe, a stack that matches the input cannot also serve as the material.
            if (this.input.test(stack)) {
                if (inputSlot >= 0) {
                    return null;
                }
                inputSlot = slot;
            } else if (materialSlot < 0 && this.material.test(stack)) {
                materialSlot = slot;
            } else {
                return null;
            }
        }
        return inputSlot >= 0 && materialSlot >= 0 ? new Slots(inputSlot, materialSlot) : null;
    }

    @Override
    public ItemStack assemble(CraftingInput grid, HolderLookup.Provider registries) {
        Slots slots = this.matchingSlots(grid);
        return slots == null ? ItemStack.EMPTY : this.transmute(grid.getItem(slots.input()));
    }

    private ItemStack transmute(ItemStack source) {
        ItemStack made = this.result.copy();
        made.applyComponents(source.getComponentsPatch());
        return made;
    }

    private record Slots(int input, int material) {}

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
        return ModRecipes.PULPING.get();
    }

    public static class Serializer implements RecipeSerializer<PulpingRecipe> {
        private static final MapCodec<PulpingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(PulpingRecipe::category),
                Ingredient.CODEC_NONEMPTY.fieldOf("input").forGetter(recipe -> recipe.input),
                Ingredient.CODEC_NONEMPTY.fieldOf("material").forGetter(recipe -> recipe.material),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(recipe -> recipe.result))
                .apply(i, PulpingRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf, PulpingRecipe> STREAM_CODEC = StreamCodec.composite(
                CraftingBookCategory.STREAM_CODEC, PulpingRecipe::category,
                Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.input,
                Ingredient.CONTENTS_STREAM_CODEC, recipe -> recipe.material,
                ItemStack.STREAM_CODEC, recipe -> recipe.result,
                PulpingRecipe::new);

        @Override
        public MapCodec<PulpingRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, PulpingRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
