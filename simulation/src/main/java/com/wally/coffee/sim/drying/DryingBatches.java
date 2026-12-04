package com.wally.coffee.sim.drying;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

/**
 * Moves a lot between the coffee batch it travels as and the drying state it has on a rack. Numbers are rounded on the
 * way off the rack, so lots that dried alike still stack.
 */
public final class DryingBatches {
    // A lot that moved less than this, and picked up less than this much spoilage, has not really been dried
    private static final double NOTICEABLE_MOISTURE = 1;
    private static final double NOTICEABLE_SPOILAGE = 0.5;

    private DryingBatches() {}

    /** The state of a lot that was dried before: its batch's moisture plus the damage it remembers. */
    public static DryingState resume(CoffeeBatch batch, DryingHistory history) {
        return new DryingState(batch.moisture(), history.lowestMoisture(), history.spoilage());
    }

    /** The batch a lot leaves the rack as. Its quality is judged from the cherries it was picked as. */
    public static CoffeeBatch toBatch(DryingState state, Species species, FruitGrade source) {
        DriedResult result = DryingSimulator.evaluate(state, source);
        double quality = Math.floor(result.score());
        if (result.grade() == FruitGrade.DEFECTIVE) {
            // Mould grades a lot defective whatever its score; the batch's grade comes from its quality, so cap that
            quality = Math.min(quality, CoffeeBatch.startingQuality(FruitGrade.DEFECTIVE));
        }
        return new CoffeeBatch(species, source, round(state.moisture), quality);
    }

    public static DryingHistory history(DryingState state) {
        return new DryingHistory(Math.min(round(state.lowestMoisture), round(state.moisture)), round(state.spoilage));
    }

    /** Whether the rack did anything to the lot since it was put on. */
    public static boolean changed(DryingState before, DryingState now) {
        return Math.abs(now.moisture - before.moisture) >= NOTICEABLE_MOISTURE
                || now.spoilage - before.spoilage >= NOTICEABLE_SPOILAGE;
    }

    /** Dry enough for the skin to come away from the beans. */
    public static boolean hullable(CoffeeBatch batch) {
        return batch.moisture() <= DryingSimulator.HULLABLE_MAX;
    }

    public static boolean mouldy(DryingState state) {
        return DryingSimulator.evaluate(state, FruitGrade.STANDARD).defects().contains(DryingDefect.MOULDY);
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
