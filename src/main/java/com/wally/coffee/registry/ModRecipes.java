package com.wally.coffee.registry;

import java.util.function.Supplier;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.drying.HullingRecipe;
import com.wally.coffee.recipe.TransmuteRecipe;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, CoffeeBarista.MODID);

    public static final Supplier<RecipeSerializer<HullingRecipe>> HULLING = SERIALIZERS.register("hulling", () -> HullingRecipe.SERIALIZER);

    // Stands in for minecraft:crafting_transmute, which 1.21.1 does not have
    public static final Supplier<RecipeSerializer<TransmuteRecipe>> TRANSMUTE = SERIALIZERS.register("crafting_transmute", TransmuteRecipe.Serializer::new);

    private ModRecipes() {}

    public static void register(IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
    }
}
