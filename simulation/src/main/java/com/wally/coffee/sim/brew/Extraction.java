package com.wally.coffee.sim.brew;

import java.util.Objects;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;

/**
 * What a cup took from its grounds, as it travels on the batch: how much of the dose dissolved, how strong the cup is
 * and what that tastes like. Computed from the brew (dose, water, contact time), the grind (size and how even it is),
 * the roast and the species.
 *
 * <p>Model: contact time, measured against what's usual for a brew of its size ({@link PourOver#brewScale}) and
 * sped up by a finer grind and a more soluble roast, gives an extraction progress. Yield
 * approaches a ceiling as progress grows. An uneven grind splits into fines that over-extract and boulders that
 * under-extract, and the cup's yield is the weighted mix. Strength is the yield spread through the brew's water.
 *
 * <p>An ordinary cup (one 15 g dose, 250 ml, medium grind, medium roast, about three and a half minutes) lands at about
 * 19.7% yield and 1.18% strength: balanced. Quality is then adjusted by {@link #extract} for how far the cup is from
 * the ideal, and for an uneven grind or a defective roast.
 *
 * @param yield    percent of the dose dissolved into the cup; ideally 18 to 22
 * @param strength percent of the cup's weight that is dissolved coffee (TDS); ideally 1.15 to 1.45
 * @param flavour  what the cup tastes like
 */
public record Extraction(double yield, double strength, Flavour flavour) {
    public static final double IDEAL_YIELD_LOW = 18;
    public static final double IDEAL_YIELD_HIGH = 22;
    public static final double IDEAL_STRENGTH_LOW = 1.15;
    public static final double IDEAL_STRENGTH_HIGH = 1.45;

    // The most a coffee can give up, approached only slowly as the contact time grows
    private static final double MAX_YIELD = 28;
    // Progress at which yield reaches about 63% of MAX_YIELD, per unit of progress
    private static final double PROGRESS_SCALE = 0.8;
    // Contact time of an ordinary one-dose, one-pour medium grind on a medium roast, in seconds: progress 1
    private static final double REFERENCE_SECONDS = 200;
    // Finer grinds extract faster, by the square root of how much finer than medium they are
    private static final double SIZE_SPEED_EXPONENT = 0.5;
    private static final double MEDIUM_MICRONS = 600;
    // Fines and boulders of an uneven grind, each taking half of the uneven share, extract faster and slower than the rest
    private static final double FINES_SPEED = 1.6;
    private static final double BOULDER_SPEED = 0.4;
    // Roast solubility: dark beans are more porous and give up more of themselves
    private static final double LIGHT_SPEED = 0.85;
    private static final double MEDIUM_SPEED = 1;
    private static final double DARK_SPEED = 1.15;
    // Robusta gives up about 8% more of its dose than Arabica
    private static final double ROBUSTA_SOLUBILITY = 1.08;

    // Score lost per unit outside the ideal: per percentage point of yield, and per percentage point of strength
    private static final double YIELD_PENALTY = 2.5;
    private static final double STRENGTH_PENALTY = 30;
    // The best a hand grinder manages; below it, each point of consistency costs this much score
    private static final double GOOD_CONSISTENCY = 80;
    private static final double SPREAD_PENALTY = 0.4;
    // A defective roast tastes of its defect whatever the brew
    private static final double DEFECT_PENALTY = 15;

    public Extraction {
        requireWithin(yield, "yield", 100);
        requireWithin(strength, "strength", 100);
        Objects.requireNonNull(flavour, "flavour");
    }

    /** What the brewed cup extracted. The cup needs its brew, grind and roast. */
    public static Extraction measure(CoffeeBatch cup) {
        Brew brew = cup.brew().orElseThrow(() -> new IllegalArgumentException("only brewed coffee has an extraction"));
        Grind grind = cup.grind().orElseThrow(() -> new IllegalArgumentException("only ground coffee has an extraction"));
        Roast roast = cup.roast().orElseThrow(() -> new IllegalArgumentException("only roasted coffee has an extraction"));
        // Contact time counts against what's usual for a brew of this size, since a bigger brew drains for longer
        double reference = REFERENCE_SECONDS * PourOver.brewScale(brew.dose(), brew.water());
        double progress = brew.seconds() / reference * sizeSpeed(grind) * roastSpeed(roast);
        double even = grind.consistency() / Grind.MAX_CONSISTENCY;
        double uneven = 1 - even;
        double yield = (even * yieldAt(progress)
                + uneven / 2 * yieldAt(progress * FINES_SPEED)
                + uneven / 2 * yieldAt(progress * BOULDER_SPEED)) * solubility(cup.species());
        // Strength is the dissolved share of the dose spread through the water: yield over the brew's ratio
        double strength = yield / brew.ratio();
        return new Extraction(yield, strength, flavour(yield, strength));
    }

    /**
     * The brewed cup with its extraction measured and its quality score adjusted: the further its yield and strength
     * are from the ideal, the more the score drops, and so it does for an uneven grind or a defective roast. An ideal
     * cup keeps the score it started with.
     */
    public static CoffeeBatch extract(CoffeeBatch cup) {
        Extraction extraction = measure(cup);
        return cup.withExtraction(extraction).adjustQuality(-penalty(cup, extraction));
    }

    private static double penalty(CoffeeBatch cup, Extraction extraction) {
        double consistency = cup.grind().orElseThrow().consistency();
        double spread = Math.max(0, GOOD_CONSISTENCY - consistency) * SPREAD_PENALTY;
        double defect = cup.roast().orElseThrow().defective() ? DEFECT_PENALTY : 0;
        return outside(extraction.yield(), IDEAL_YIELD_LOW, IDEAL_YIELD_HIGH) * YIELD_PENALTY
                + outside(extraction.strength(), IDEAL_STRENGTH_LOW, IDEAL_STRENGTH_HIGH) * STRENGTH_PENALTY
                + spread + defect;
    }

    // Under-extraction is sour and over-extraction bitter, whatever the strength; only a cup in the yield band can be weak or strong
    static Flavour flavour(double yield, double strength) {
        if (yield < IDEAL_YIELD_LOW) {
            return Flavour.SOUR;
        }
        if (yield > IDEAL_YIELD_HIGH) {
            return Flavour.BITTER;
        }
        if (strength < IDEAL_STRENGTH_LOW) {
            return Flavour.WEAK;
        }
        if (strength > IDEAL_STRENGTH_HIGH) {
            return Flavour.STRONG;
        }
        return Flavour.BALANCED;
    }

    // Percentage of the dose dissolved at a given extraction progress
    static double yieldAt(double progress) {
        return MAX_YIELD * (1 - Math.exp(-progress / PROGRESS_SCALE));
    }

    private static double sizeSpeed(Grind grind) {
        return Math.pow(MEDIUM_MICRONS / grind.size().microns(), SIZE_SPEED_EXPONENT);
    }

    private static double roastSpeed(Roast roast) {
        return switch (roast.outcome()) {
            case LIGHT -> LIGHT_SPEED;
            case MEDIUM -> MEDIUM_SPEED;
            case DARK -> DARK_SPEED;
            // A defective roast extracts like the look it has: underdeveloped like light, scorched or burnt like dark
            case DEFECTIVE -> switch (roast.defect()) {
                case UNDERDEVELOPED -> LIGHT_SPEED;
                case SCORCHED, BURNT -> DARK_SPEED;
                case BAKED, NONE -> MEDIUM_SPEED;
            };
        };
    }

    private static double solubility(Species species) {
        return switch (species) {
            case ARABICA -> 1;
            case ROBUSTA -> ROBUSTA_SOLUBILITY;
        };
    }

    // How far a value sits outside its ideal range: 0 inside it
    private static double outside(double value, double low, double high) {
        if (value < low) {
            return low - value;
        }
        return Math.max(0, value - high);
    }

    private static void requireWithin(double value, String name, double max) {
        if (!(value >= 0 && value <= max)) {
            throw new IllegalArgumentException(name + " must be from 0 to " + max + ", was " + value);
        }
    }
}
