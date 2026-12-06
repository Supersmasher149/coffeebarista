package com.wally.coffee.client;

import com.wally.coffee.CoffeeBarista;
import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.roast.RoastOutcome;

import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Item model property {@code coffeebarista:roast_level}: the roast outcome of the stack's coffee batch, so roasted
 * coffee looks as dark as it was roasted. 1.21.1 has no select item models (26.3 has), so it is a number the item
 * model's overrides compare against: 1 light, 2 medium, 3 dark, 4 defective, and 0 for coffee that is not roasted.
 */
public final class RoastLevelProperty {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(CoffeeBarista.MODID, "roast_level");

    private RoastLevelProperty() {}

    /** The property's value for a stack; 0 when it carries no roast. */
    public static float value(ItemStack stack) {
        CoffeeBatch batch = stack.get(ModDataComponents.BATCH.get());
        if (batch == null) {
            return 0;
        }
        return batch.roast().map(roast -> 1 + roast.outcome().ordinal()).orElse(0);
    }

    /** Registers the property on the items whose model picks a look by roast. Call from client setup. */
    public static void register() {
        for (Item item : new Item[] {ModItems.ROASTED_COFFEE.get(), ModItems.GROUND_COFFEE.get()}) {
            ItemProperties.register(item, ID, (stack, level, owner, seed) -> value(stack));
        }
    }
}
