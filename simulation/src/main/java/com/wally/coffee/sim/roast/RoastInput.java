package com.wally.coffee.sim.roast;

import java.util.Objects;

import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

/**
 * The green coffee going into the pan, as plain values. These don't change during a roast, so the caller rebuilds this
 * from its own batch data whenever it needs one.
 *
 * @param moisture water content in percent of bean weight; well-dried green coffee holds about 10 to 12
 */
public record RoastInput(Species species, FruitGrade grade, double moisture) {
    public RoastInput {
        Objects.requireNonNull(species, "species");
        Objects.requireNonNull(grade, "grade");
        if (!(moisture >= 0 && moisture <= 100)) {
            throw new IllegalArgumentException("moisture must be a percentage, got " + moisture);
        }
    }
}
