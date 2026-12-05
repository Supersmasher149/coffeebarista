package com.wally.coffee.sim.batch;

import java.util.Objects;
import java.util.Optional;

import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;

/**
 * One lot of coffee as it moves from picked cherries towards the cup. The item it sits on says what form the coffee is
 * in (dried cherries, green coffee, ...); the batch records where it came from and how good it still is.
 *
 * <p>Quality carries forward: each processing step changes the batch through its {@code with} methods (or
 * {@link #adjustQuality}), which keep every other attribute. A batch made from another batch must be derived this way,
 * never rebuilt through a constructor, so attributes added by later stages can't be dropped. {@link #sourceGrade} never
 * changes, so a finished cup can still name the cherries it came from.
 *
 * <p>Later stages add their own attributes (roast, grind, brew) as new components of this record. Each must have a
 * "not yet" value, such as an empty {@code Optional}, so batches saved before that stage existed keep loading. A new
 * attribute also needs a field in {@link Builder} and a line in {@link #toBuilder} and {@link Builder#build}; the
 * existing {@code with} methods don't change.
 *
 * @param species     the species the cherries were picked from
 * @param sourceGrade the grade of the picked cherries
 * @param moisture    water content in percent of the batch's weight, from 0 to 100
 * @param quality     overall quality score from 0 to 100, on the same scale as {@link FruitGrade#fromScore}
 * @param roast       how the beans were roasted; empty until they come off a roasting pan
 * @param grind       how the beans were ground; empty until they go through a grinder, which only takes roasted coffee
 * @param brew        how the coffee was brewed; empty until it comes out of a brewer, which only takes ground coffee
 * @param extraction what the brewed cup took from its grounds and how it tastes; empty until the brewer finishes
 */
public record CoffeeBatch(Species species, FruitGrade sourceGrade, double moisture, double quality, Optional<Roast> roast,
        Optional<Grind> grind, Optional<Brew> brew, Optional<Extraction> extraction) {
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
        Objects.requireNonNull(brew, "brew");
        Objects.requireNonNull(extraction, "extraction");
        if (extraction.isPresent() && brew.isEmpty()) {
            throw new IllegalArgumentException("only brewed coffee can have an extraction");
        }
        if (grind.isPresent() && roast.isEmpty()) {
            throw new IllegalArgumentException("only roasted coffee can be ground");
        }
        if (brew.isPresent() && grind.isEmpty()) {
            throw new IllegalArgumentException("only ground coffee can be brewed");
        }
    }

    /** A batch that has been through no processing stage yet. To change an existing batch, use its {@code with} methods. */
    public CoffeeBatch(Species species, FruitGrade sourceGrade, double moisture, double quality) {
        this(species, sourceGrade, moisture, quality, Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty());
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

    /** The batch after it has gained or lost water, kept within 0 to 100; everything else carries forward. */
    public CoffeeBatch withMoisture(double moisture) {
        Builder builder = this.toBuilder();
        builder.moisture = Math.clamp(moisture, MIN_PERCENT, MAX_PERCENT);
        return builder.build();
    }

    /** The batch with a new quality score, kept within 0 to 100; everything else carries forward. */
    public CoffeeBatch withQuality(double quality) {
        Builder builder = this.toBuilder();
        builder.quality = Math.clamp(quality, MIN_PERCENT, MAX_PERCENT);
        return builder.build();
    }

    /** The batch after a step improved (positive) or damaged (negative) it, kept within 0 to 100. */
    public CoffeeBatch adjustQuality(double change) {
        return this.withQuality(this.quality + change);
    }

    /** The batch once it has been roasted; everything else carries forward. */
    public CoffeeBatch withRoast(Roast roast) {
        Builder builder = this.toBuilder();
        builder.roast = Optional.of(Objects.requireNonNull(roast, "roast"));
        return builder.build();
    }

    /** The batch once it has been ground; everything else carries forward. Only roasted coffee can be ground. */
    public CoffeeBatch withGrind(Grind grind) {
        Builder builder = this.toBuilder();
        builder.grind = Optional.of(Objects.requireNonNull(grind, "grind"));
        return builder.build();
    }

    /** The batch once it has been brewed; everything else carries forward. Only ground coffee can be brewed. */
    public CoffeeBatch withBrew(Brew brew) {
        Builder builder = this.toBuilder();
        builder.brew = Optional.of(Objects.requireNonNull(brew, "brew"));
        return builder.build();
    }

    /** The batch once its brewed cup has been measured; everything else carries forward. Only brewed coffee has one. */
    public CoffeeBatch withExtraction(Extraction extraction) {
        Builder builder = this.toBuilder();
        builder.extraction = Optional.of(Objects.requireNonNull(extraction, "extraction"));
        return builder.build();
    }

    /** The grade the batch is worth now, which may differ from the cherries it started as. */
    public FruitGrade grade() {
        return FruitGrade.fromScore(this.quality);
    }

    private Builder toBuilder() {
        Builder builder = new Builder();
        builder.species = this.species;
        builder.sourceGrade = this.sourceGrade;
        builder.moisture = this.moisture;
        builder.quality = this.quality;
        builder.roast = this.roast;
        builder.grind = this.grind;
        builder.brew = this.brew;
        builder.extraction = this.extraction;
        return builder;
    }

    /** A copy of a batch's attributes for the {@code with} methods to change one of; it never leaves this class. */
    private static final class Builder {
        private Species species;
        private FruitGrade sourceGrade;
        private double moisture;
        private double quality;
        private Optional<Roast> roast;
        private Optional<Grind> grind;
        private Optional<Brew> brew;
        private Optional<Extraction> extraction;

        private CoffeeBatch build() {
            return new CoffeeBatch(this.species, this.sourceGrade, this.moisture, this.quality, this.roast, this.grind, this.brew,
                    this.extraction);
        }
    }

    private static double percent(double value, String name) {
        if (!Double.isFinite(value) || value < MIN_PERCENT || value > MAX_PERCENT) {
            throw new IllegalArgumentException(name + " must be from 0 to 100, was " + value);
        }
        return value;
    }
}
