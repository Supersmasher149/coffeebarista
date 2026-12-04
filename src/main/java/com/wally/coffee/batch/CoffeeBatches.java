package com.wally.coffee.batch;

import java.util.Optional;

import com.wally.coffee.registry.ModDataComponents;
import com.wally.coffee.registry.ModItems;
import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.drying.DryingBatches;
import com.wally.coffee.sim.drying.DryingHistory;
import com.wally.coffee.sim.drying.DryingState;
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
        boolean fresh = stack.is(ModItems.ARABICA_CHERRIES.get()) || stack.is(ModItems.ROBUSTA_CHERRIES.get());
        // Other forms of coffee, such as green coffee, carry a batch too but are not cherries
        if (!fresh && !stack.is(ModItems.DRIED_CHERRIES.get())) {
            return Optional.empty();
        }
        CoffeeBatch existing = stack.get(ModDataComponents.BATCH.get());
        if (existing != null) {
            return Optional.of(existing);
        }
        if (!fresh) {
            // Dried cherries mean nothing without their batch
            return Optional.empty();
        }
        Species species = stack.is(ModItems.ARABICA_CHERRIES.get()) ? Species.ARABICA : Species.ROBUSTA;
        FruitGrade grade = stack.getOrDefault(ModDataComponents.FRUIT_QUALITY.get(), FruitGrade.STANDARD);
        return Optional.of(CoffeeBatch.fromCherries(species, grade));
    }

    /**
     * Where a stack of cherries would start on a drying rack: freshly picked, or carrying on from an earlier drying.
     * Empty if the stack can't be dried.
     */
    public static Optional<DryingState> dryingState(ItemStack stack) {
        return fromCherries(stack).map(batch -> {
            if (!stack.has(ModDataComponents.BATCH.get())) {
                return DryingState.fresh(batch.species());
            }
            DryingHistory history = stack.get(ModDataComponents.DRYING.get());
            return history == null ? DryingState.of(batch.moisture()) : DryingBatches.resume(batch, history);
        });
    }
}
