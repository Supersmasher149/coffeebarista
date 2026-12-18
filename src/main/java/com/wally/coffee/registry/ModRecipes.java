package com.wally.coffee.registry;

import java.util.function.Supplier;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.drying.HullingRecipe;
import com.wally.coffee.plant.PulpingRecipe;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(Registries.RECIPE_SERIALIZER, CoffeeBarista.MODID);

    public static final Supplier<RecipeSerializer<HullingRecipe>> HULLING = SERIALIZERS.register("hulling", () -> HullingRecipe.SERIALIZER);
    public static final Supplier<RecipeSerializer<PulpingRecipe>> PULPING = SERIALIZERS.register("pulping", () -> PulpingRecipe.SERIALIZER);

    private ModRecipes() {}

    public static void register(IEventBus modEventBus) {
        SERIALIZERS.register(modEventBus);
    }
}
