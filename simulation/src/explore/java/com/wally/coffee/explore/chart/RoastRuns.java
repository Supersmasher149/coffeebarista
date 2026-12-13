package com.wally.coffee.explore.chart;

import java.util.ArrayList;
import java.util.List;

import com.wally.coffee.explore.plot.Palette;
import com.wally.coffee.sim.roast.RoastHeat;
import com.wally.coffee.sim.roast.RoastInput;
import com.wally.coffee.sim.roast.RoastResult;
import com.wally.coffee.sim.roast.RoastSimulator;
import com.wally.coffee.sim.roast.RoastState;

/** Roasts one charge of well-dried green coffee at each heat tier, sampled every second. */
final class RoastRuns {
    record Tier(RoastHeat heat, String color) {}

    /** One second of a roast. */
    record Sample(double seconds, double temperature, double development, boolean cracked, RoastResult ifTakenOff) {}

    static final List<Tier> TIERS = List.of(
            new Tier(RoastHeat.LOW, Palette.BLUE),
            new Tier(RoastHeat.MEDIUM, Palette.GREEN),
            new Tier(RoastHeat.HIGH, Palette.ORANGE),
            new Tier(RoastHeat.SEARING, Palette.VERMILLION));

    static final int SECONDS = 420;
    /** Green coffee dried into the ideal window, of fine quality. */
    static final RoastInput BEANS = new RoastInput(Reference.SPECIES, 70, 11);

    private RoastRuns() {}

    static List<Sample> run(Tier tier) {
        RoastState state = RoastState.charge(BEANS);
        List<Sample> samples = new ArrayList<>();
        samples.add(sample(state));
        for (int s = 0; s < SECONDS; s++) {
            RoastSimulator.advance(BEANS, state, tier.heat().level(), RoastSimulator.TICKS_PER_SECOND);
            samples.add(sample(state));
        }
        return samples;
    }

    private static Sample sample(RoastState state) {
        return new Sample(state.seconds(), state.beanTemperature, state.development, state.cracked(), RoastSimulator.finish(BEANS, state));
    }

    /** The first second at which the beans have reached this development, or empty. */
    static java.util.Optional<Sample> firstAt(List<Sample> samples, double development) {
        return samples.stream().filter(s -> s.development() >= development).findFirst();
    }
}
