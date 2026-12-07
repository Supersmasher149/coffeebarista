package com.wally.coffee.explore.chart;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;
import com.wally.coffee.sim.roast.RoastSimulator;

/** The coffee the charts hold fixed unless they vary it, and helpers to build batches from plain numbers. */
final class Reference {
    static final Species SPECIES = Species.ARABICA;
    /** A medium roast sits between the medium and dark development marks. */
    static final double MEDIUM_DEVELOPMENT = (RoastSimulator.MEDIUM_DEVELOPMENT + RoastSimulator.DARK_DEVELOPMENT) / 2;

    private Reference() {}

    static Roast mediumRoast() {
        return new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, MEDIUM_DEVELOPMENT);
    }

    /** Roasted coffee of fine grade with the given development, as if it came off a pan without a defect. */
    static CoffeeBatch roasted(double development) {
        return new CoffeeBatch(SPECIES, FruitGrade.FINE, 5, 70).withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, development));
    }

    /** A cup of the given brew, ready for {@link Extraction#measure}. */
    static Extraction measure(Species species, Roast roast, Grind grind, Brew brew) {
        CoffeeBatch cup = new CoffeeBatch(species, FruitGrade.FINE, 5, 70).withRoast(roast).withGrind(grind).withBrew(brew);
        return Extraction.measure(cup);
    }

    static double[] range(double from, double to, double step) {
        int n = (int) Math.round((to - from) / step) + 1;
        double[] values = new double[n];
        for (int i = 0; i < n; i++) {
            values[i] = from + i * step;
        }
        return values;
    }
}
