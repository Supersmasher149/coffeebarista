package com.wally.coffee.explore.chart;

import java.util.ArrayList;
import java.util.List;

import com.wally.coffee.explore.plot.Palette;
import com.wally.coffee.sim.drying.DryingConditions;
import com.wally.coffee.sim.drying.DryingSimulator;
import com.wally.coffee.sim.drying.DryingState;
import com.wally.coffee.sim.plant.Species;

/** Dries fresh cherries through in-game days in a few places, sampled every in-game hour. */
final class DryingRuns {
    record Place(String name, String color, DryingConditions day, DryingConditions night) {}

    static final int HOURS = 72;
    static final int TICKS_PER_HOUR = DryingSimulator.TICKS_PER_DAY / 24;
    // Sun is up for the first half of each day, so cherries loaded at dawn get twelve hours of it
    private static final int DAYLIGHT_HOURS = 12;

    static final List<Place> PLACES = List.of(
            place("Open plains, sun", Palette.BLUE, 0.8F, 0.4F, false, false),
            place("Open desert, sun", Palette.ORANGE, 2.0F, 0.0F, false, false),
            place("Roofed jungle", Palette.GREEN, 0.95F, 0.9F, true, false),
            place("Open plains, raining", Palette.GREY, 0.8F, 0.4F, false, true));

    /** What a place's cherries looked like at one hour. */
    record Sample(int hour, DryingState state) {}

    private DryingRuns() {}

    private static Place place(String name, String color, float temperature, float humidity, boolean roofed, boolean raining) {
        boolean sun = !roofed && !raining;
        return new Place(name, color,
                new DryingConditions(temperature, humidity, sun, raining, roofed),
                new DryingConditions(temperature, humidity, false, raining, roofed));
    }

    static List<Sample> run(Place place, Species species) {
        DryingState state = DryingState.fresh(species);
        List<Sample> samples = new ArrayList<>();
        samples.add(new Sample(0, copy(state)));
        for (int hour = 0; hour < HOURS; hour++) {
            DryingSimulator.step(state, species, com.wally.coffee.sim.plant.FruitGrade.STANDARD,
                    hour % 24 < DAYLIGHT_HOURS ? place.day() : place.night(), TICKS_PER_HOUR);
            samples.add(new Sample(hour + 1, copy(state)));
        }
        return samples;
    }

    private static DryingState copy(DryingState s) {
        return new DryingState(s.moisture, s.lowestMoisture, s.spoilage);
    }

    /** The spoilage at which cherries count as mouldy, found by asking the rules rather than copying their number. */
    static double mouldSpoilage() {
        double lo = 0;
        double hi = 1000;
        for (int i = 0; i < 60; i++) {
            double mid = (lo + hi) / 2;
            if (DryingSimulator.mouldy(new DryingState(50, 50, mid))) hi = mid; else lo = mid;
        }
        return hi;
    }
}
