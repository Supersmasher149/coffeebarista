package com.wally.coffee.sim.roast;

import java.util.Objects;

import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

/**
 * The green coffee going into the pan, as plain values. These don't change during a roast, so the caller rebuilds this
 * from its own batch data whenever it needs one.
 *
 * @param quality  the green coffee's quality score from 0 to 100, on the same scale as the cherry grades; a batch's own
 *                 score, so how well the coffee was grown and dried carries into the roast
 * @param moisture water content in percent of bean weight; well-dried green coffee holds about 10 to 12
 */
public record RoastInput(Species species, double quality, double moisture) {
    public RoastInput {
        Objects.requireNonNull(species, "species");
        if (!(quality >= 0 && quality <= 100)) {
            throw new IllegalArgumentException("quality must be from 0 to 100, got " + quality);
        }
        if (!(moisture >= 0 && moisture <= 100)) {
            throw new IllegalArgumentException("moisture must be a percentage, got " + moisture);
        }
    }

    /** Green coffee known only by its grade, which stands for the middle of that grade's score range. */
    public RoastInput(Species species, FruitGrade grade, double moisture) {
        this(species, gradeQuality(Objects.requireNonNull(grade, "grade")), moisture);
    }

    // The middle of each grade's score range
    static double gradeQuality(FruitGrade grade) {
        return switch (grade) {
            case DEFECTIVE -> 12;
            case STANDARD -> 42;
            case FINE -> 70;
            case SPECIALTY -> 90;
        };
    }
}
