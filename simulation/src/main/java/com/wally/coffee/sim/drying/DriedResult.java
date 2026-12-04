package com.wally.coffee.sim.drying;

import java.util.Set;

import com.wally.coffee.sim.plant.FruitGrade;

/**
 * What drying did to a batch.
 *
 * @param score    0 to 100 on the same scale as {@link FruitGrade#fromScore}
 * @param grade    the grade the batch carries on; never better than the grade it came to the rack with
 * @param status   the summary to show the player
 * @param moisture the batch's moisture now, to carry into hulling
 * @param defects  what went wrong, empty for a well dried batch
 */
public record DriedResult(double score, FruitGrade grade, DryingStatus status, double moisture, Set<DryingDefect> defects) {
    public DriedResult {
        defects = Set.copyOf(defects);
    }
}
