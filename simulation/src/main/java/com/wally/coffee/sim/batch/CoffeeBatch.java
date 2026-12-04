package com.wally.coffee.sim.batch;

import java.util.Objects;
import java.util.Optional;

import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;

/**
 * One lot of coffee as it moves from picked cherries towards the cup. The item it sits on says what form the coffee is
 * in (dried cherries, green coffee, ...); the batch records where it came from and how good it still is.
 *
 * <p>Quality carries forward: each processing step changes the batch through {@link #withMoisture} or
 * {@link #adjustQuality} and every other attribute is kept. {@link #sourceGrade} never changes, so a finished cup can
 * still name the cherries it came from.
 *
 * <p>Later stages add their own attributes (roast, grind, brew) as new components of this record. Each must have a
 * "not yet" value, such as an empty {@code Optional}, so batches saved before that stage existed keep loading.
 *
 * @param species     the species the cherries were picked from
 * @param sourceGrade the grade of the picked cherries
 * @param moisture    water content in percent of the batch's weight, from 0 to 100
 * @param quality     overall quality score from 0 to 100, on the same scale as {@link FruitGrade#fromScore}
 * @param roast       how the beans were roasted; empty until they come off a roasting pan
 * @param grind       how the beans were ground; empty until they go through a grinder, which only takes roasted coffee
 */
public record CoffeeBatch(Species species, FruitGrade sourceGrade, double moisture, double quality, Optional<Roast> roast,
        Optional<Grind> grind) {
    public static final double MIN_PERCENT = 0;
    public static final double MAX_PERCENT = 100;
    // Ripe coffee cherries are roughly 60% water when picked
    public static final double FRESH_CHERRY_MOISTURE = 60;

    public CoffeeBatch {
        Objects.requireNonNull(species, "species");
        Objects.requireNonNull(sourceGrade, "sourceGrade");
        moisture = percent(moisture, "moisture");
        quality = percent(quality, "quality");
        Objects.requireNonNull(roast, "roast");
        Objects.requireNonNull(grind, "grind");
    }

    /** A batch that hasn't been roasted. */
    public CoffeeBatch(Species species, FruitGrade sourceGrade, double moisture, double quality) {
        this(species, sourceGrade, moisture, quality, Optional.empty(), Optional.empty());
    }

    /** A batch of freshly picked cherries. */
    public static CoffeeBatch fromCherries(Species species, FruitGrade grade) {
        return new CoffeeBatch(species, grade, FRESH_CHERRY_MOISTURE, startingQuality(grade));
    }

    /**
     * The quality score a batch starts with. Cherries only keep their grade, so each grade starts from a typical score
     * inside its own band: {@code FruitGrade.fromScore(startingQuality(g)) == g}.
     */
    public static double startingQuality(FruitGrade grade) {
        return switch (grade) {
            case DEFECTIVE -> 15;
            case STANDARD -> 45;
            case FINE -> 70;
            case SPECIALTY -> 90;
        };
    }

    /** The batch after it has gained or lost water; everything else carries forward. */
    public CoffeeBatch withMoisture(double moisture) {
        return new CoffeeBatch(this.species, this.sourceGrade, Math.clamp(moisture, MIN_PERCENT, MAX_PERCENT), this.quality, this.roast,
                this.grind);
    }

    /** The batch after a step improved (positive) or damaged (negative) it, kept within 0 to 100. */
    public CoffeeBatch adjustQuality(double change) {
        return new CoffeeBatch(this.species, this.sourceGrade, this.moisture, Math.clamp(this.quality + change, MIN_PERCENT, MAX_PERCENT),
                this.roast, this.grind);
    }

    /** The batch once it has been roasted; everything else carries forward. */
    public CoffeeBatch withRoast(Roast roast) {
        return new CoffeeBatch(this.species, this.sourceGrade, this.moisture, this.quality, Optional.of(roast), this.grind);
    }

    /** The batch once it has been ground; everything else carries forward. */
    public CoffeeBatch withGrind(Grind grind) {
        return new CoffeeBatch(this.species, this.sourceGrade, this.moisture, this.quality, this.roast, Optional.of(grind));
    }

    /** The grade the batch is worth now, which may differ from the cherries it started as. */
    public FruitGrade grade() {
        return FruitGrade.fromScore(this.quality);
    }

    private static double percent(double value, String name) {
        if (!Double.isFinite(value) || value < MIN_PERCENT || value > MAX_PERCENT) {
            throw new IllegalArgumentException(name + " must be from 0 to 100, was " + value);
        }
        return value;
    }
}
