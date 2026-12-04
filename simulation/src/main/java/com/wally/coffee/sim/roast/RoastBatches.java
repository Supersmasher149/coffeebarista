package com.wally.coffee.sim.roast;

import com.wally.coffee.sim.batch.CoffeeBatch;

/**
 * Moves green coffee between the batch it travels as and a roast in a pan. Numbers are rounded on the way out of the
 * pan, so beans that roasted alike still stack.
 */
public final class RoastBatches {
    // Green coffee that lost less water than this, and never browned, has not really been roasted
    private static final double NOTICEABLE_MOISTURE = 0.5;

    private RoastBatches() {}

    /** The roast input for a batch of green coffee: its own quality score, so growing and drying carry through. */
    public static RoastInput input(CoffeeBatch green) {
        return new RoastInput(green.species(), green.quality(), green.moisture());
    }

    /** Whether the beans have started to brown, after which taking them off gives roasted coffee rather than green. */
    public static boolean started(RoastState state) {
        return state.browningTicks > 0 || state.cracked();
    }

    /**
     * The batch the beans leave the pan as. Before they {@link #started} browning they are still green coffee, warmed
     * and perhaps a little drier; after that they carry the roast, with the quality it gave.
     */
    public static CoffeeBatch toBatch(CoffeeBatch green, RoastState state) {
        if (!started(state)) {
            return green.moisture() - state.moisture < NOTICEABLE_MOISTURE ? green : green.withMoisture(round(state.moisture, 10));
        }
        RoastResult result = RoastSimulator.finish(input(green), state);
        Roast roast = new Roast(result.outcome(), result.defect(), round(result.development(), 100));
        return new CoffeeBatch(green.species(), green.sourceGrade(), round(result.moisture(), 10), Math.floor(result.quality()))
                .withRoast(roast);
    }

    private static double round(double value, double steps) {
        return Math.round(value * steps) / steps;
    }
}
