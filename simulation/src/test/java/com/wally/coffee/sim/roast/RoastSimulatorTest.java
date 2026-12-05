package com.wally.coffee.sim.roast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

class RoastSimulatorTest {
    private static final int SECOND = RoastSimulator.TICKS_PER_SECOND;
    private static final double MEDIUM = RoastHeat.MEDIUM.level();
    private static final RoastInput ORDINARY = new RoastInput(Species.ARABICA, FruitGrade.STANDARD, 11);

    private static RoastInput beans(Species species, FruitGrade grade, double moisture) {
        return new RoastInput(species, grade, moisture);
    }

    /** Roasts at a steady heat until the beans show {@code phase}, and returns the state then. */
    private static RoastState roastUntil(RoastInput beans, double heat, RoastPhase phase) {
        RoastState state = RoastState.charge(beans);
        while (state.phase() != phase) {
            if (state.ticks > 10 * 60 * SECOND) {
                throw new AssertionError("never reached " + phase);
            }
            RoastSimulator.tick(beans, state, heat);
        }
        return state;
    }

    private static RoastResult roastFor(RoastInput beans, double heat, int seconds) {
        RoastState state = RoastState.charge(beans);
        RoastSimulator.advance(beans, state, heat, seconds * SECOND);
        return RoastSimulator.finish(beans, state);
    }

    // The simple play style: default heat, wait for the popping to stop, take the beans off within a few seconds
    @Test
    void defaultPlayGivesAnOrdinaryMediumRoast() {
        RoastState state = roastUntil(ORDINARY, MEDIUM, RoastPhase.DEVELOPING);
        double crackSeconds = state.firstCrackTick / (double) SECOND;
        assertTrue(crackSeconds > 45 && crackSeconds < 75, "first crack at " + crackSeconds + "s");
        for (int wait = 0; wait <= 15; wait++) {
            RoastResult result = RoastSimulator.finish(ORDINARY, state);
            assertEquals(RoastOutcome.MEDIUM, result.outcome(), "after waiting " + wait + "s");
            assertEquals(RoastDefect.NONE, result.defect());
            assertTrue(result.quality() >= 40 && result.quality() <= 45, "quality " + result.quality());
            assertTrue(result.seconds() < 120, "took " + result.seconds() + "s");
            RoastSimulator.advance(ORDINARY, state, MEDIUM, SECOND);
        }
    }

    @Test
    void eachHeatSettingGivesTheLevelItsCueAnnounces() {
        for (RoastHeat heat : new RoastHeat[] {RoastHeat.LOW, RoastHeat.MEDIUM, RoastHeat.HIGH}) {
            RoastState state = roastUntil(ORDINARY, heat.level(), RoastPhase.FIRST_CRACK);
            assertEquals(RoastDefect.UNDERDEVELOPED, RoastSimulator.finish(ORDINARY, state).defect(), heat.id());
            assertLevelUntilPhaseEnds(state, heat, RoastOutcome.LIGHT, RoastPhase.FIRST_CRACK);
            assertLevelUntilPhaseEnds(state, heat, RoastOutcome.MEDIUM, RoastPhase.DEVELOPING);
            assertLevelUntilPhaseEnds(state, heat, RoastOutcome.DARK, RoastPhase.SECOND_CRACK);
            assertEquals(RoastPhase.SMOKING, state.phase());
            assertEquals(RoastDefect.BURNT, RoastSimulator.finish(ORDINARY, state).defect(), heat.id());
        }
    }

    // Roasts through the rest of {@code phase} and checks that its outcome held for at least 8 seconds, even at high heat
    private static void assertLevelUntilPhaseEnds(RoastState state, RoastHeat heat, RoastOutcome level, RoastPhase phase) {
        int start = -1;
        while (state.phase() == phase) {
            RoastResult result = RoastSimulator.finish(ORDINARY, state);
            if (start < 0 && !result.defective()) {
                start = state.ticks;
            }
            if (start >= 0) {
                assertEquals(level, result.outcome(), heat.id() + " at " + state.seconds() + "s");
            }
            RoastSimulator.tick(ORDINARY, state, heat.level());
        }
        assertTrue(state.ticks - start >= 8 * SECOND, heat.id() + " " + level.id() + " lasted " + (state.ticks - start) + " ticks");
    }

    @Test
    void stoppingTooSoonIsUnderdeveloped() {
        RoastState browning = roastUntil(ORDINARY, MEDIUM, RoastPhase.BROWNING);
        RoastResult result = RoastSimulator.finish(ORDINARY, browning);
        assertEquals(RoastOutcome.DEFECTIVE, result.outcome());
        assertEquals(RoastDefect.UNDERDEVELOPED, result.defect());
        assertTrue(result.quality() <= 15);
        assertEquals(RoastDefect.UNDERDEVELOPED, roastFor(ORDINARY, MEDIUM, 0).defect());
    }

    @Test
    void leavingItOnBurnsIt() {
        RoastResult result = roastFor(ORDINARY, MEDIUM, 4 * 60);
        assertEquals(RoastOutcome.DEFECTIVE, result.outcome());
        assertEquals(RoastDefect.BURNT, result.defect());
        assertTrue(result.quality() <= 15);
    }

    @Test
    void tooLittleHeatBakesTheBeans() {
        // Just below what can reach first crack: the beans stall while browning
        RoastResult stalled = roastFor(ORDINARY, 0.6, 5 * 60);
        assertEquals(RoastDefect.BAKED, stalled.defect());
        // Low heat is fine for well-dried beans but bakes wet ones
        RoastInput wet = beans(Species.ARABICA, FruitGrade.STANDARD, 15);
        assertFalse(RoastSimulator.finish(ORDINARY, roastUntil(ORDINARY, RoastHeat.LOW.level(), RoastPhase.DEVELOPING)).defective());
        assertEquals(RoastDefect.BAKED, RoastSimulator.finish(wet, roastUntil(wet, RoastHeat.LOW.level(), RoastPhase.DEVELOPING)).defect());
    }

    @Test
    void searingHeatScorchesButABriefBurstOnlyCostsQuality() {
        assertEquals(RoastDefect.SCORCHED, roastFor(ORDINARY, RoastHeat.SEARING.level(), 15).defect());

        RoastState burst = RoastState.charge(ORDINARY);
        RoastSimulator.advance(ORDINARY, burst, RoastHeat.SEARING.level(), 4 * SECOND);
        while (burst.phase() != RoastPhase.DEVELOPING) {
            RoastSimulator.tick(ORDINARY, burst, MEDIUM);
        }
        RoastResult bursted = RoastSimulator.finish(ORDINARY, burst);
        RoastResult steady = RoastSimulator.finish(ORDINARY, roastUntil(ORDINARY, MEDIUM, RoastPhase.DEVELOPING));
        assertEquals(RoastOutcome.MEDIUM, bursted.outcome());
        assertTrue(bursted.quality() < steady.quality(), bursted.quality() + " vs " + steady.quality());
    }

    @Test
    void wetBeansRoastSlowerAndWorse() {
        RoastInput wet = beans(Species.ARABICA, FruitGrade.STANDARD, 15);
        RoastState dryRoast = roastUntil(ORDINARY, MEDIUM, RoastPhase.DEVELOPING);
        RoastState wetRoast = roastUntil(wet, MEDIUM, RoastPhase.DEVELOPING);
        assertTrue(wetRoast.firstCrackTick > dryRoast.firstCrackTick + 5 * SECOND);
        RoastResult wetResult = RoastSimulator.finish(wet, wetRoast);
        assertEquals(RoastOutcome.MEDIUM, wetResult.outcome());
        assertTrue(wetResult.quality() < RoastSimulator.finish(ORDINARY, dryRoast).quality() - 10);
        assertTrue(wetResult.moisture() < 3, "roasted beans keep " + wetResult.moisture() + "%");
    }

    @Test
    void betterCherriesMakeBetterCoffeeAndDarkRoastsNarrowTheGap() {
        double previous = -1;
        for (FruitGrade grade : FruitGrade.values()) {
            RoastInput input = beans(Species.ARABICA, grade, 11);
            double quality = RoastSimulator.finish(input, roastUntil(input, MEDIUM, RoastPhase.DEVELOPING)).quality();
            assertTrue(quality > previous + 10, grade.id() + " " + quality);
            previous = quality;
        }
        RoastInput specialty = beans(Species.ARABICA, FruitGrade.SPECIALTY, 11);
        RoastInput defective = beans(Species.ARABICA, FruitGrade.DEFECTIVE, 11);
        assertTrue(qualityAt(specialty, RoastPhase.FIRST_CRACK) > qualityAt(specialty, RoastPhase.SECOND_CRACK));
        assertTrue(qualityAt(defective, RoastPhase.SECOND_CRACK) > qualityAt(defective, RoastPhase.FIRST_CRACK));
    }

    @Test
    void robustaSuitsDarkerRoastsThanArabica() {
        RoastInput robusta = beans(Species.ROBUSTA, FruitGrade.FINE, 11);
        RoastInput arabica = beans(Species.ARABICA, FruitGrade.FINE, 11);
        assertTrue(qualityAt(robusta, RoastPhase.SECOND_CRACK) > qualityAt(robusta, RoastPhase.FIRST_CRACK));
        assertTrue(qualityAt(arabica, RoastPhase.FIRST_CRACK) > qualityAt(arabica, RoastPhase.SECOND_CRACK));
        assertTrue(roastUntil(robusta, MEDIUM, RoastPhase.FIRST_CRACK).ticks > roastUntil(arabica, MEDIUM, RoastPhase.FIRST_CRACK).ticks);
    }

    // Quality a few seconds after the beans reach a phase, at the default heat
    private static double qualityAt(RoastInput beans, RoastPhase phase) {
        RoastState state = roastUntil(beans, MEDIUM, phase);
        RoastSimulator.advance(beans, state, MEDIUM, 8 * SECOND);
        RoastResult result = RoastSimulator.finish(beans, state);
        assertFalse(result.defective(), phase.id() + " " + result);
        return result.quality();
    }

    @Test
    void offTheHeatTheBeansStopRoasting() {
        RoastState state = roastUntil(ORDINARY, MEDIUM, RoastPhase.DEVELOPING);
        RoastSimulator.advance(ORDINARY, state, MEDIUM, 5 * SECOND);
        double development = state.development;
        RoastSimulator.advance(ORDINARY, state, RoastHeat.OFF.level(), 5 * 60 * SECOND);
        assertTrue(state.development - development < 0.3, "carried on by " + (state.development - development));
        assertTrue(state.beanTemperature < 30);
        assertEquals(RoastOutcome.MEDIUM, RoastSimulator.finish(ORDINARY, state).outcome());
    }

    @Test
    void aSavedRoastCarriesOnExactlyWhereItLeftOff() {
        RoastInput beans = beans(Species.ROBUSTA, FruitGrade.FINE, 12);
        RoastState uninterrupted = RoastState.charge(beans);
        RoastSimulator.advance(beans, uninterrupted, MEDIUM, 70 * SECOND);
        RoastSimulator.advance(beans, uninterrupted, RoastHeat.HIGH.level(), 20 * SECOND);

        RoastState first = RoastState.charge(beans);
        RoastSimulator.advance(beans, first, MEDIUM, 70 * SECOND);
        assertTrue(first.cracked(), "save after first crack");
        RoastState reloaded = RoastState.restore(first.beanTemperature, first.moisture, first.development, first.ticks,
                first.browningTicks, first.firstCrackTick, first.scorch);
        RoastSimulator.advance(beans, reloaded, RoastHeat.HIGH.level(), 20 * SECOND);

        assertEquals(RoastSimulator.finish(beans, uninterrupted), RoastSimulator.finish(beans, reloaded));
        assertEquals(uninterrupted.phase(), reloaded.phase());
    }

    @Test
    void previewingAResultChangesNothing() {
        RoastState state = roastUntil(ORDINARY, MEDIUM, RoastPhase.DEVELOPING);
        RoastResult before = RoastSimulator.finish(ORDINARY, state);
        assertEquals(before, RoastSimulator.finish(ORDINARY, state));
    }

    @Test
    void heatOutsideTheRangeIsClampedAndBadInputIsRefused() {
        assertEquals(RoastSimulator.panTemperature(1), RoastSimulator.panTemperature(7));
        assertEquals(RoastSimulator.AMBIENT, RoastSimulator.panTemperature(-1));
        assertThrows(IllegalArgumentException.class, () -> beans(Species.ARABICA, FruitGrade.FINE, -1));
        assertThrows(IllegalArgumentException.class, () -> beans(Species.ARABICA, FruitGrade.FINE, Double.NaN));
    }

    // A hopper pours beans in one at a time, so a charge is topped up while it heats
    @Test
    void toppingUpAChargeCoolsItByWeight() {
        RoastState charge = RoastState.charge(ORDINARY);
        RoastSimulator.advance(ORDINARY, charge, MEDIUM, 10 * SECOND);
        assertFalse(RoastBatches.started(charge), "still drying after 10s");
        RoastInput wetter = beans(Species.ARABICA, FruitGrade.STANDARD, 12);
        RoastState topped = RoastState.topUp(charge, 3, wetter, 1);
        assertEquals((charge.beanTemperature * 3 + RoastSimulator.AMBIENT) / 4, topped.beanTemperature, 1e-9);
        assertEquals((charge.moisture * 3 + 12) / 4, topped.moisture, 1e-9);
        assertEquals(charge.ticks, topped.ticks, "the clock carries on");
        assertTrue(topped.beanTemperature < charge.beanTemperature, "cold beans cool the charge");

        // A charge filled a bean at a time roasts like one poured in at once, near enough
        RoastState filled = RoastState.charge(ORDINARY);
        for (int beans = 1; beans < 16; beans++) {
            RoastSimulator.advance(ORDINARY, filled, MEDIUM, 8);
            filled = RoastState.topUp(filled, beans, ORDINARY, 1);
        }
        RoastState poured = roastUntil(ORDINARY, MEDIUM, RoastPhase.FIRST_CRACK);
        while (filled.phase() != RoastPhase.FIRST_CRACK) {
            RoastSimulator.tick(ORDINARY, filled, MEDIUM);
        }
        assertTrue(Math.abs(filled.ticks - poured.ticks) < 10 * SECOND, "first crack at " + filled.ticks + " against " + poured.ticks);
    }
}
