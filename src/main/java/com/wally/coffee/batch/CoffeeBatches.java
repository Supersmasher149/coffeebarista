package com.wally.coffee.batch;

import java.util.Optional;

import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

import net.minecraft.world.item.ItemStack;

// Reads coffee batches off item stacks
public final class CoffeeBatches {
    private CoffeeBatches() {}

    /**
     * The batch that processing the given cherries starts, for the first processing step (drying) to put on its output.
     * Picked cherries carry only their grade (and genetics, for replanting), so this starts a fresh batch from them;
     * cherries without a grade, such as ones from the creative tab, count as standard. Empty if the stack is not cherries.
     */
    public static Optional<CoffeeBatch> fromCherries(ItemStack stack) {
        CoffeeBatch existing = stack.get(ModDataComponents.BATCH.get());
        if (existing != null) {
            return Optional.of(existing);
        }
        Species species;
        if (stack.is(ModItems.ARABICA_CHERRIES.get())) {
            species = Species.ARABICA;
        } else if (stack.is(ModItems.ROBUSTA_CHERRIES.get())) {
            species = Species.ROBUSTA;
        } else {
            return Optional.empty();
        }
        FruitGrade grade = stack.getOrDefault(ModDataComponents.FRUIT_QUALITY.get(), FruitGrade.STANDARD);
        return Optional.of(CoffeeBatch.fromCherries(species, grade));
    }
}
