package com.wally.coffee.sim.grind;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastSimulator;

/**
 * Rules for grinding roasted coffee by hand. The roast decides how the beans break: light beans are dense and take
 * more turning, dark beans are brittle and shatter into fines, most of all at fine settings. Grinding never changes the
 * batch's quality score; what it decides is how evenly the grounds will brew.
 */
public final class HandGrinder {
    // Crank turns for one load of medium-roast beans
    private static final int COARSE_TURNS = 6;
    private static final int MEDIUM_TURNS = 9;
    private static final int FINE_TURNS = 12;

    // How hard the beans are to turn through the burrs, falling as the roast develops
    private static final double HARDEST = 1.4;
    private static final double SOFTEST = 0.7;
    private static final double SOFTENING_PER_DEVELOPMENT = 0.15;

    // A hand grinder's burrs wobble, so its best consistency is middling, and worst at fine settings
    private static final double COARSE_CONSISTENCY = 72;
    private static final double MEDIUM_CONSISTENCY = 78;
    private static final double FINE_CONSISTENCY = 68;

    // Consistency lost per unit of development past MEDIUM_DEVELOPMENT, as brittle beans shatter into fines
    private static final double COARSE_SHATTER = 3;
    private static final double MEDIUM_SHATTER = 4;
    private static final double FINE_SHATTER = 7;
    // Consistency lost by beans with no development at all, which are leathery and tear rather than break
    private static final double MAX_TOUGHNESS = 8;

    private HandGrinder() {}

    /** Whether a batch can be ground: it has been roasted and not yet ground. */
    public static boolean grindable(CoffeeBatch batch) {
        return batch.roast().isPresent() && batch.grind().isEmpty();
    }

    /** How many turns of the crank it takes to grind one load of the batch at this setting. */
    public static int turns(CoffeeBatch batch, GrindSize size) {
        double base = switch (size) {
            case COARSE -> COARSE_TURNS;
            case MEDIUM -> MEDIUM_TURNS;
            case FINE -> FINE_TURNS;
        };
        double hardness = Math.clamp(HARDEST - SOFTENING_PER_DEVELOPMENT * roast(batch).development(), SOFTEST, HARDEST);
        return Math.max(1, (int) Math.round(base * hardness));
    }

    /** The grind a roast comes out with at this setting, rounded to whole percent so like batches stack. */
    public static Grind grind(Roast roast, GrindSize size) {
        double base = switch (size) {
            case COARSE -> COARSE_CONSISTENCY;
            case MEDIUM -> MEDIUM_CONSISTENCY;
            case FINE -> FINE_CONSISTENCY;
        };
        double shatter = switch (size) {
            case COARSE -> COARSE_SHATTER;
            case MEDIUM -> MEDIUM_SHATTER;
            case FINE -> FINE_SHATTER;
        };
        double development = roast.development();
        double brittle = Math.max(0, development - RoastSimulator.MEDIUM_DEVELOPMENT) * shatter;
        double tough = Math.max(0, 1 - development / RoastSimulator.LIGHT_DEVELOPMENT) * MAX_TOUGHNESS;
        double consistency = Math.clamp(Math.round(base - brittle - tough), Grind.MIN_CONSISTENCY, Grind.MAX_CONSISTENCY);
        return new Grind(size, consistency);
    }

    /** The batch the grounds carry: the roasted batch, unchanged, with the grind added. */
    public static CoffeeBatch grind(CoffeeBatch roasted, GrindSize size) {
        if (!grindable(roasted)) {
            throw new IllegalArgumentException("only roasted, unground coffee can be ground");
        }
        return roasted.withGrind(grind(roast(roasted), size));
    }

    private static Roast roast(CoffeeBatch batch) {
        return batch.roast().orElseThrow(() -> new IllegalArgumentException("unroasted coffee can't be ground"));
    }
}
