package com.wally.coffee.sim.drying;

import com.wally.coffee.sim.plant.Species;

/**
 * The changing condition of one batch of whole cherries on a drying rack. Moisture is in percent, wet basis.
 * Small enough to save per rack slot; a batch that only kept its moisture can resume with {@link #of(double)}.
 */
public final class DryingState {
    /** Current moisture. */
    public double moisture;
    /** The driest the batch has been: over-drying damage stays even if the cherries pick moisture up again. */
    public double lowestMoisture;
    /** Mould and over-fermentation picked up while the cherries were still wet, in quality points. */
    public double spoilage;

    public DryingState(double moisture, double lowestMoisture, double spoilage) {
        this.moisture = moisture;
        this.lowestMoisture = Math.min(lowestMoisture, moisture);
        this.spoilage = spoilage;
    }

    /** Freshly picked cherries of this species. */
    public static DryingState fresh(Species species) {
        return of(DryingSimulator.freshMoisture(species));
    }

    /**
     * Cherries of a lot and more of the same cherries spread in with them, weighted by count: the moisture, the driest
     * point and the spoilage are each the average over every cherry.
     */
    public static DryingState mix(DryingState lot, int lotCount, DryingState added, int addedCount) {
        double total = lotCount + addedCount;
        return new DryingState(
                (lot.moisture * lotCount + added.moisture * addedCount) / total,
                (lot.lowestMoisture * lotCount + added.lowestMoisture * addedCount) / total,
                (lot.spoilage * lotCount + added.spoilage * addedCount) / total);
    }

    /** A batch known only by its moisture, with no drying history. */
    public static DryingState of(double moisture) {
        return new DryingState(moisture, moisture, 0);
    }
}
