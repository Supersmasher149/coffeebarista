package com.wally.coffee.sim.drying;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.OptionalLong;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

class DryingSimulatorTest {
    private static final int HOUR = DryingSimulator.TICKS_PER_DAY / 24;

    private record Biome(float temperature, float humidity) {}

    private static final Biome PLAINS = new Biome(0.8F, 0.4F);
    private static final Biome JUNGLE = new Biome(0.95F, 0.9F);
    private static final Biome DESERT = new Biome(2.0F, 0.0F);

    private static DryingConditions sunny(Biome biome) {
        return new DryingConditions(biome.temperature(), biome.humidity(), true, false, false);
    }

    private static DryingConditions rain(Biome biome, boolean sheltered) {
        return new DryingConditions(biome.temperature(), biome.humidity(), false, true, sheltered);
    }

    // One in-game hour: sun by day unless sheltered, none at night
    private static void hour(DryingState state, Species species, FruitGrade grade, Biome biome, boolean sheltered, int hour) {
        boolean day = hour % 24 < 12;
        DryingConditions conditions = new DryingConditions(biome.temperature(), biome.humidity(), day && !sheltered, false, sheltered);
        DryingSimulator.step(state, species, grade, conditions, HOUR);
    }

    /** Dries fresh cherries through clear days and nights until they reach {@code target}, returning the hours taken. */
    private static int hoursUntil(DryingState state, Species species, FruitGrade grade, Biome biome, boolean sheltered, DryingStatus target) {
        for (int hour = 0; hour < 24 * 30; hour++) {
            hour(state, species, grade, biome, sheltered, hour);
            if (DryingSimulator.status(state) == target) {
                return hour + 1;
            }
        }
        throw new AssertionError("never reached " + target);
    }

    private static DryingState dryFor(Species species, FruitGrade grade, Biome biome, boolean sheltered, int hours) {
        DryingState state = DryingState.fresh(species);
        for (int hour = 0; hour < hours; hour++) {
            hour(state, species, grade, biome, sheltered, hour);
        }
        return state;
    }

    @Test
    void plainsSunDriesWholeCherriesInAboutHalfADayAndKeepsTheirGrade() {
        DryingState state = DryingState.fresh(Species.ARABICA);
        assertEquals(DryingStatus.DRYING, DryingSimulator.status(state));
        int hours = hoursUntil(state, Species.ARABICA, FruitGrade.FINE, PLAINS, false, DryingStatus.DRIED);
        // Loaded at dawn, done by dusk: about 10 minutes of play
        assertTrue(hours >= 9 && hours <= 14, "took " + hours + " hours");

        DriedResult result = DryingSimulator.evaluate(state, FruitGrade.FINE);
        assertEquals(FruitGrade.FINE, result.grade());
        assertEquals(DryingStatus.DRIED, result.status());
        assertEquals(Set.of(), result.defects());
        assertTrue(result.status().hullable());
    }

    @Test
    void properDryingKeepsEveryGradeAndNeverImprovesIt() {
        for (FruitGrade grade : FruitGrade.values()) {
            DryingState state = DryingState.fresh(Species.ARABICA);
            hoursUntil(state, Species.ARABICA, grade, PLAINS, false, DryingStatus.DRIED);
            assertEquals(grade, DryingSimulator.evaluate(state, grade).grade());
        }
    }

    @Test
    void stepSizeDoesNotChangeTheResult() {
        DryingConditions[] all = {sunny(PLAINS), sunny(DESERT), rain(JUNGLE, false), rain(JUNGLE, true)};
        for (DryingConditions conditions : all) {
            // Start from fresh and from a soaked, once dried batch, so the spoilage line is crossed both ways
            for (DryingState start : new DryingState[] {DryingState.fresh(Species.ARABICA), new DryingState(12, 9, 2)}) {
                DryingState once = new DryingState(start.moisture, start.lowestMoisture, start.spoilage);
                DryingState often = new DryingState(start.moisture, start.lowestMoisture, start.spoilage);
                DryingSimulator.step(once, Species.ARABICA, FruitGrade.FINE, conditions, 30000);
                for (int tick = 0; tick < 30000; tick++) {
                    DryingSimulator.step(often, Species.ARABICA, FruitGrade.FINE, conditions, 1);
                }
                assertEquals(once.moisture, often.moisture, 1e-6, conditions.toString());
                assertEquals(once.lowestMoisture, often.lowestMoisture, 1e-6, conditions.toString());
                assertEquals(once.spoilage, often.spoilage, 1e-6, conditions.toString());
            }
        }
    }

    @Test
    void zeroTicksChangeNothing() {
        DryingState state = DryingState.fresh(Species.ARABICA);
        DryingSimulator.step(state, Species.ARABICA, FruitGrade.FINE, sunny(DESERT), 0);
        assertEquals(DryingSimulator.freshMoisture(Species.ARABICA), state.moisture);
        assertEquals(0, state.spoilage);
    }

    @Test
    void forgottenBatchesOverDryGentlyInPlainsButLoseAGradeInTheDesert() {
        DriedResult plains = DryingSimulator.evaluate(dryFor(Species.ARABICA, FruitGrade.FINE, PLAINS, false, 24 * 10), FruitGrade.FINE);
        assertEquals(DryingStatus.OVER_DRIED, plains.status());
        assertTrue(plains.defects().contains(DryingDefect.OVER_DRIED));
        assertEquals(FruitGrade.FINE, plains.grade());

        DriedResult desert = DryingSimulator.evaluate(dryFor(Species.ARABICA, FruitGrade.FINE, DESERT, false, 24 * 10), FruitGrade.FINE);
        assertEquals(FruitGrade.STANDARD, desert.grade());
        assertTrue(desert.score() < plains.score());
        assertTrue(desert.status().hullable());
    }

    /** Hours from reaching the ideal window until a FINE batch has lost its grade, with the clock running on. */
    private static int hoursOfGrace(Biome biome, boolean sheltered) {
        DryingState state = DryingState.fresh(Species.ARABICA);
        int dried = -1;
        for (int hour = 0; hour < 24 * 30; hour++) {
            hour(state, Species.ARABICA, FruitGrade.FINE, biome, sheltered, hour);
            if (dried < 0 && DryingSimulator.status(state) == DryingStatus.DRIED) {
                dried = hour;
            }
            if (dried >= 0 && DryingSimulator.evaluate(state, FruitGrade.FINE).grade() != FruitGrade.FINE) {
                return hour - dried;
            }
        }
        return Integer.MAX_VALUE;
    }

    @Test
    void theDesertDriesFastestAndShadeGivesMoreTimeToCollect() {
        int plains = hoursUntil(DryingState.fresh(Species.ARABICA), Species.ARABICA, FruitGrade.FINE, PLAINS, false, DryingStatus.DRIED);
        int jungle = hoursUntil(DryingState.fresh(Species.ARABICA), Species.ARABICA, FruitGrade.FINE, JUNGLE, false, DryingStatus.DRIED);
        int desert = hoursUntil(DryingState.fresh(Species.ARABICA), Species.ARABICA, FruitGrade.FINE, DESERT, false, DryingStatus.DRIED);
        assertTrue(desert < plains && plains < jungle, desert + " < " + plains + " < " + jungle);

        int open = hoursOfGrace(DESERT, false);
        int shaded = hoursOfGrace(DESERT, true);
        assertTrue(open >= 4, "open desert grace " + open + " hours");
        assertTrue(shaded > open, shaded + " vs " + open);
        assertEquals(Integer.MAX_VALUE, hoursOfGrace(PLAINS, false));
    }

    @Test
    void theWorstUsualSpotTakesAboutFiveTimesTheBestButStillDries() {
        int best = hoursUntil(DryingState.fresh(Species.ARABICA), Species.ARABICA, FruitGrade.FINE, PLAINS, false, DryingStatus.DRIED);
        int worst = hoursUntil(DryingState.fresh(Species.ARABICA), Species.ARABICA, FruitGrade.FINE, JUNGLE, true, DryingStatus.DRIED);
        assertTrue(worst >= best * 3 && worst <= best * 7, worst + " vs " + best);
        // A roofed jungle rack still reaches the ideal window within three days, and is hullable within two
        assertTrue(worst <= 24 * 3, "roofed jungle took " + worst + " hours");
        int hullable = hoursUntil(DryingState.fresh(Species.ARABICA), Species.ARABICA, FruitGrade.FINE, JUNGLE, true, DryingStatus.UNDER_DRIED);
        assertTrue(hullable <= 24 * 2, "roofed jungle hullable after " + hullable + " hours");
    }

    @Test
    void aShowerCostsFreshCherriesAGradeButOnlyALongRainMouldsThem() {
        DryingState shower = DryingState.fresh(Species.ARABICA);
        DryingSimulator.step(shower, Species.ARABICA, FruitGrade.FINE, rain(PLAINS, false), DryingSimulator.TICKS_PER_DAY / 2);
        assertFalse(DryingSimulator.mouldy(shower), "spoilage " + shower.spoilage);
        assertTrue(shower.spoilage >= 10, "spoilage " + shower.spoilage);

        DryingState storm = DryingState.fresh(Species.ARABICA);
        DryingSimulator.step(storm, Species.ARABICA, FruitGrade.FINE, rain(PLAINS, false), DryingSimulator.TICKS_PER_DAY);
        assertTrue(DryingSimulator.mouldy(storm), "spoilage " + storm.spoilage);
    }

    @Test
    void humidAirDriesSlowlyButNeverOverDries() {
        DryingState state = dryFor(Species.ARABICA, FruitGrade.FINE, JUNGLE, false, 24 * 30);
        assertEquals(DryingStatus.DRIED, DryingSimulator.status(state));
        assertEquals(Set.of(), DryingSimulator.evaluate(state, FruitGrade.FINE).defects());
    }

    @Test
    void underDriedBeansCanBeHulledAtACostButWetOnesCannot() {
        DriedResult ideal = DryingSimulator.evaluate(DryingState.of(11), FruitGrade.FINE);
        DriedResult under = DryingSimulator.evaluate(DryingState.of(14), FruitGrade.FINE);
        DriedResult wet = DryingSimulator.evaluate(DryingState.of(25), FruitGrade.FINE);
        assertEquals(DryingStatus.UNDER_DRIED, under.status());
        assertTrue(under.status().hullable());
        assertTrue(under.defects().contains(DryingDefect.UNDER_DRIED));
        assertTrue(under.score() < ideal.score());
        assertEquals(DryingStatus.DRYING, wet.status());
        assertFalse(wet.status().hullable());
    }

    @Test
    void rainSoaksAnUncoveredBatchButNotASheltered() {
        DryingState open = DryingState.of(11);
        DryingState covered = DryingState.of(11);
        DryingSimulator.step(open, Species.ARABICA, FruitGrade.FINE, rain(PLAINS, false), DryingSimulator.TICKS_PER_DAY / 2);
        DryingSimulator.step(covered, Species.ARABICA, FruitGrade.FINE, rain(PLAINS, true), DryingSimulator.TICKS_PER_DAY / 2);
        assertEquals(DryingStatus.DRYING, DryingSimulator.status(open));
        assertEquals(DryingStatus.DRIED, DryingSimulator.status(covered));
    }

    @Test
    void overDryingDamageStaysWhenTheBeansTakeUpMoistureAgain() {
        DryingState state = dryFor(Species.ARABICA, FruitGrade.FINE, DESERT, false, 24 * 3);
        double damage = 70 - DryingSimulator.evaluate(state, FruitGrade.FINE).score();
        // Moved to a humid jungle, the beans settle back into the ideal moisture range
        for (int hour = 0; hour < 24 * 5; hour++) {
            hour(state, Species.ARABICA, FruitGrade.FINE, JUNGLE, true, hour);
        }
        assertTrue(state.moisture >= DryingSimulator.IDEAL_MIN, "moisture " + state.moisture);
        DriedResult result = DryingSimulator.evaluate(state, FruitGrade.FINE);
        assertEquals(DryingStatus.OVER_DRIED, result.status());
        assertEquals(damage, 70 - result.score(), 1e-6);
    }

    @Test
    void freshCherriesLeftInTheRainGoMouldy() {
        DryingState state = DryingState.fresh(Species.ARABICA);
        DryingSimulator.step(state, Species.ARABICA, FruitGrade.SPECIALTY, rain(JUNGLE, false), 3L * DryingSimulator.TICKS_PER_DAY);
        DriedResult result = DryingSimulator.evaluate(state, FruitGrade.SPECIALTY);
        assertTrue(result.defects().contains(DryingDefect.MOULDY));
        assertEquals(FruitGrade.DEFECTIVE, result.grade());
    }

    @Test
    void slowDampDryingSpoilsMoreThanQuickSunDrying() {
        DryingState sun = dryFor(Species.ARABICA, FruitGrade.FINE, PLAINS, false, 24 * 4);
        DryingState shade = dryFor(Species.ARABICA, FruitGrade.FINE, PLAINS, true, 24 * 4);
        DryingState jungle = dryFor(Species.ARABICA, FruitGrade.FINE, JUNGLE, false, 24 * 4);
        assertTrue(sun.spoilage < shade.spoilage && sun.spoilage < jungle.spoilage);
        assertTrue(sun.spoilage < 2, "sun spoilage " + sun.spoilage);
    }

    @Test
    void robustaDriesFasterAndResistsMould() {
        int arabica = hoursUntil(DryingState.fresh(Species.ARABICA), Species.ARABICA, FruitGrade.FINE, PLAINS, false, DryingStatus.DRIED);
        int robusta = hoursUntil(DryingState.fresh(Species.ROBUSTA), Species.ROBUSTA, FruitGrade.FINE, PLAINS, false, DryingStatus.DRIED);
        assertTrue(robusta < arabica, robusta + " vs " + arabica);

        DryingState a = DryingState.of(50);
        DryingState r = DryingState.of(50);
        DryingSimulator.step(a, Species.ARABICA, FruitGrade.FINE, rain(JUNGLE, false), DryingSimulator.TICKS_PER_DAY);
        DryingSimulator.step(r, Species.ROBUSTA, FruitGrade.FINE, rain(JUNGLE, false), DryingSimulator.TICKS_PER_DAY);
        assertTrue(r.spoilage < a.spoilage);
    }

    @Test
    void defectiveFruitSpoilsFaster() {
        DryingState sound = DryingState.of(50);
        DryingState damaged = DryingState.of(50);
        DryingSimulator.step(sound, Species.ARABICA, FruitGrade.FINE, rain(JUNGLE, false), DryingSimulator.TICKS_PER_DAY);
        DryingSimulator.step(damaged, Species.ARABICA, FruitGrade.DEFECTIVE, rain(JUNGLE, false), DryingSimulator.TICKS_PER_DAY);
        assertTrue(damaged.spoilage > sound.spoilage);
    }

    @Test
    void theReadyEstimateMatchesTheSimulation() {
        DryingConditions conditions = sunny(PLAINS);
        OptionalLong estimate = DryingSimulator.ticksUntilDried(DryingState.fresh(Species.ARABICA), Species.ARABICA, conditions);
        long ticks = estimate.orElseThrow();
        DryingState early = DryingState.fresh(Species.ARABICA);
        DryingSimulator.step(early, Species.ARABICA, FruitGrade.FINE, conditions, ticks - 1);
        DryingState onTime = DryingState.fresh(Species.ARABICA);
        DryingSimulator.step(onTime, Species.ARABICA, FruitGrade.FINE, conditions, ticks);
        assertEquals(DryingStatus.UNDER_DRIED, DryingSimulator.status(early));
        assertEquals(DryingStatus.DRIED, DryingSimulator.status(onTime));

        assertEquals(OptionalLong.of(0), DryingSimulator.ticksUntilDried(DryingState.of(11), Species.ARABICA, conditions));
        assertTrue(DryingSimulator.ticksUntilDried(DryingState.of(40), Species.ARABICA, rain(PLAINS, false)).isEmpty());
    }

    @Test
    void timeAboveTheLineMatchesNumericIntegration() {
        double[][] cases = {{62, 8.8, 2.5, 1}, {12, 35, 2, 1}, {40, 11, 1, 0.3}, {20, 8, 3, 2}, {35, 35, 2, 1}};
        for (double[] c : cases) {
            double start = c[0], target = c[1], rate = c[2], days = c[3];
            double sum = 0;
            int steps = 200000;
            for (int i = 0; i < steps; i++) {
                double t = (i + 0.5) * days / steps;
                sum += Math.max(0, target + (start - target) * Math.exp(-rate * t) - 30) * days / steps;
            }
            assertEquals(sum, DryingSimulator.timeAbove(30, start, target, rate, days), 1e-6, java.util.Arrays.toString(c));
        }
    }

    @Test
    void spreadingMoreCherriesInAveragesByCount() {
        DryingState lot = new DryingState(40, 38, 2);
        DryingState mixed = DryingState.mix(lot, 3, DryingState.of(60), 1);
        assertEquals(45, mixed.moisture, 1e-9);
        assertEquals((38 * 3 + 60) / 4.0, mixed.lowestMoisture, 1e-9);
        assertEquals(1.5, mixed.spoilage, 1e-9);
        DryingState same = DryingState.mix(lot, 5, new DryingState(40, 38, 2), 7);
        assertEquals(40, same.moisture, 1e-9);
        assertEquals(38, same.lowestMoisture, 1e-9);
        assertEquals(2, same.spoilage, 1e-9);
    }
}
