package com.wally.coffee.sim.drying;

import java.util.Optional;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;

/**
 * Moves a lot between the coffee batch it travels as and the drying state it has on a rack. Numbers are rounded on the
 * way off the rack, so lots that dried alike still stack.
 */
public final class DryingBatches {
    // A lot that moved less than this, and picked up less than this much spoilage, has not really been dried. Both are
    // as long as a hopper takes to fill a lot of 16 in open plains sun, so a hopper-fed lot still fills before it counts
    // as started (in an open desert, about 11 cherries)
    private static final double NOTICEABLE_MOISTURE = 2;
    private static final double NOTICEABLE_SPOILAGE = 1;

    private DryingBatches() {}

    /** The state of a lot that was dried before: its batch's moisture plus the damage it remembers. */
    public static DryingState resume(CoffeeBatch batch, DryingHistory history) {
        return new DryingState(batch.moisture(), history.lowestMoisture(), history.spoilage());
    }

    /**
     * The quality a lot came to the rack with, before any drying: its batch's own score the first time, and the score
     * its history remembers when it goes back on. Coffee dried before histories kept it starts from its source grade.
     */
    public static double startQuality(CoffeeBatch batch, Optional<DryingHistory> history) {
        return history.isEmpty() ? batch.quality()
                : history.get().startQuality().orElse(CoffeeBatch.startingQuality(batch.sourceGrade()));
    }

    /**
     * The batch a lot leaves the rack as: {@code origin}, the batch it went on as, with its new moisture and with the
     * drying damage taken from {@code startQuality}. Everything else carries forward.
     */
    public static CoffeeBatch toBatch(DryingState state, CoffeeBatch origin, double startQuality) {
        DriedResult result = DryingSimulator.evaluate(state, startQuality);
        double quality = Math.floor(result.score());
        if (result.defects().contains(DryingDefect.MOULDY)) {
            // Mould grades a lot defective whatever its score; the batch's grade comes from its quality, so cap that
            quality = Math.min(quality, CoffeeBatch.startingQuality(FruitGrade.DEFECTIVE));
        }
        return origin.withMoisture(round(state.moisture)).withQuality(quality);
    }

    public static DryingHistory history(DryingState state, double startQuality) {
        return new DryingHistory(Math.min(round(state.lowestMoisture), round(state.moisture)), round(state.spoilage), startQuality);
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
        return DryingSimulator.mouldy(state);
    }

    private static double round(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
