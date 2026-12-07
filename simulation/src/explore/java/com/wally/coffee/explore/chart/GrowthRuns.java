package com.wally.coffee.explore.chart;

import java.util.List;
import java.util.Random;

import com.wally.coffee.sim.plant.Environment;
import com.wally.coffee.sim.plant.Genetics;
import com.wally.coffee.sim.plant.GrowthSimulator;
import com.wally.coffee.sim.plant.PlantState;
import com.wally.coffee.sim.plant.Soil;
import com.wally.coffee.sim.plant.Species;

/** Grows founder plants from seed in a fixed spot until they first have ripe cherries, and picks them. */
final class GrowthRuns {
    /** A case the growth charts compare: a species, with or without a pollen partner nearby. */
    record Case(String name, Species species, boolean partner) {}

    record Result(double ticks, double yield) {}

    static final List<Case> CASES = List.of(
            new Case("Arabica (self-fertile, no partner)", Species.ARABICA, false),
            new Case("Robusta with a partner", Species.ROBUSTA, true),
            new Case("Robusta without a partner", Species.ROBUSTA, false));

    private static final int MAX_TICKS = 3000;
    private static final int SEEDS = 24;

    private GrowthRuns() {}

    /** Mean random ticks to first ripe cherries, and mean cherries in that first picking, over several random seeds. */
    static Result firstFruit(Species species, boolean partner, Soil soil, boolean water, float temperature) {
        Genetics genetics = species.founderGenetics();
        List<Genetics> partners = partner ? List.of(genetics) : List.of();
        Environment env = new Environment(temperature, 0, water, false, soil, 15, false);
        double ticks = 0;
        double yield = 0;
        for (int seed = 0; seed < SEEDS; seed++) {
            Random random = new Random(seed);
            PlantState state = new PlantState();
            int t = 0;
            while (!state.stage.harvestable() && t < MAX_TICKS) {
                GrowthSimulator.step(genetics, state, env, () -> partners, random, false, 1.0);
                t++;
            }
            ticks += t;
            yield += GrowthSimulator.harvest(genetics, state, random).map(h -> (double) h.cherries()).orElse(0.0);
        }
        return new Result(ticks / SEEDS, yield / SEEDS);
    }
}
