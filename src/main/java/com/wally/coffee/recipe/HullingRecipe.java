package com.wally.coffee.recipe;

import com.mojang.serialization.MapCodec;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.registry.ModRecipes;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.drying.DryingBatches;

import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

// Hulling by hand: one dry enough cherry in the crafting grid gives its two beans as green coffee.
// A custom recipe because it depends on the batch's moisture, and passes the batch on without the drying history.
public class HullingRecipe extends CustomRecipe {
    public static final int BEANS_PER_CHERRY = 2;
    private static final HullingRecipe INSTANCE = new HullingRecipe();
    public static final RecipeSerializer<HullingRecipe> SERIALIZER =
            new RecipeSerializer<>(MapCodec.unit(INSTANCE), StreamCodec.unit(INSTANCE));

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return input.ingredientCount() == 1 && !this.assemble(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
        for (ItemStack stack : input.items()) {
            CoffeeBatch batch = stack.get(ModDataComponents.BATCH.get());
            if (stack.is(ModItems.DRIED_CHERRIES.get()) && batch != null && DryingBatches.hullable(batch)) {
                ItemStack green = new ItemStack(ModItems.GREEN_COFFEE.get(), BEANS_PER_CHERRY);
                green.set(ModDataComponents.BATCH.get(), batch);
                return green;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public RecipeSerializer<HullingRecipe> getSerializer() {
        return ModRecipes.HULLING.get();
    }
}
