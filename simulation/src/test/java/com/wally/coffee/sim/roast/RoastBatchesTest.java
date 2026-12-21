package com.wally.coffee.sim.roast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

class RoastBatchesTest {
    private static final int SECOND = RoastSimulator.TICKS_PER_SECOND;
    private static final double MEDIUM = RoastHeat.MEDIUM.level();
    private static final CoffeeBatch GREEN = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(11);

    private static RoastState roastUntil(CoffeeBatch green, RoastPhase phase) {
        RoastInput input = RoastBatches.input(green);
        RoastState state = RoastState.charge(input);
        while (state.phase() != phase) {
            if (state.ticks > 10 * 60 * SECOND) {
                throw new AssertionError("never reached " + phase);
            }
            RoastSimulator.tick(input, state, MEDIUM);
        }
        return state;
    }

    @Test
    void aGradeStandsForTheMiddleOfItsRange() {
        assertEquals(new RoastInput(Species.ARABICA, 70, 11), new RoastInput(Species.ARABICA, FruitGrade.FINE, 11));
    }

    @Test
    void aMediumRoastKeepsTheOriginAndRecordsTheRoast() {
        RoastState state = roastUntil(GREEN, RoastPhase.DEVELOPING);
        CoffeeBatch roasted = RoastBatches.toBatch(GREEN, state);
        assertEquals(Species.ARABICA, roasted.species());
        assertEquals(FruitGrade.FINE, roasted.sourceGrade());
        assertEquals(FruitGrade.FINE, roasted.grade(), "a well-made medium roast keeps the grade");
        Roast roast = roasted.roast().orElseThrow();
        assertEquals(RoastOutcome.MEDIUM, roast.outcome());
        assertEquals(RoastDefect.NONE, roast.defect());
        assertTrue(roasted.moisture() < 3, "roasted beans hold " + roasted.moisture() + "%");
        assertEquals(roasted, RoastBatches.toBatch(GREEN, state), "the same roast makes the same batch");
    }

    // Two lots of the same grade, one dried well and one dried badly, should not roast alike
    @Test
    void howTheGreenCoffeeWasDriedCarriesIntoTheRoast() {
        CoffeeBatch wellDried = GREEN.adjustQuality(+8);
        CoffeeBatch poorlyDried = GREEN.adjustQuality(-8);
        assertEquals(wellDried.grade(), poorlyDried.grade(), "same grade going in");
        double better = RoastBatches.toBatch(wellDried, roastUntil(wellDried, RoastPhase.DEVELOPING)).quality();
        double worse = RoastBatches.toBatch(poorlyDried, roastUntil(poorlyDried, RoastPhase.DEVELOPING)).quality();
        assertTrue(better - worse >= 14, better + " vs " + worse);
    }

    @Test
    void aFailedRoastIsGradedDefective() {
        RoastState state = roastUntil(GREEN, RoastPhase.SMOKING);
        CoffeeBatch burnt = RoastBatches.toBatch(GREEN, state);
        assertEquals(RoastOutcome.DEFECTIVE, burnt.roast().orElseThrow().outcome());
        assertEquals(RoastDefect.BURNT, burnt.roast().orElseThrow().defect());
        assertEquals(FruitGrade.DEFECTIVE, burnt.grade());
    }

    @Test
    void beansTakenOffBeforeBrowningAreStillGreen() {
        RoastInput input = RoastBatches.input(GREEN);
        RoastState barelyWarm = RoastState.charge(input);
        RoastSimulator.advance(input, barelyWarm, MEDIUM, 5 * SECOND);
        assertTrue(!RoastBatches.started(barelyWarm));
        assertSame(GREEN, RoastBatches.toBatch(GREEN, barelyWarm), "unchanged beans come back as they went in");

        RoastState steaming = roastUntil(GREEN, RoastPhase.DRYING);
        while (GREEN.moisture() - steaming.moisture < 1 && !RoastBatches.started(steaming)) {
            RoastSimulator.tick(input, steaming, MEDIUM);
        }
        assertTrue(!RoastBatches.started(steaming), "dried a little before browning");
        CoffeeBatch drier = RoastBatches.toBatch(GREEN, steaming);
        assertTrue(drier.roast().isEmpty(), "still unroasted");
        assertTrue(drier.moisture() < GREEN.moisture(), "but drier");
        assertEquals(GREEN.quality(), drier.quality());

        assertTrue(RoastBatches.started(roastUntil(GREEN, RoastPhase.BROWNING)));
    }

    // The guide's "Light: late in the popping": the first third or so of the popping is still underdeveloped, and from
    // there to its end every light roast makes the same cup, so late is safe and costs nothing
    @Test
    void aLightRoastIsAsGoodLateInThePoppingAsEarly() {
        for (Species species : Species.values()) {
            for (FruitGrade grade : FruitGrade.values()) {
                for (RoastHeat heat : new RoastHeat[] {RoastHeat.LOW, RoastHeat.MEDIUM, RoastHeat.HIGH}) {
                    String what = species + " " + grade + " at " + heat.id();
                    CoffeeBatch green = CoffeeBatch.fromCherries(species, grade).withMoisture(11);
                    RoastInput input = RoastBatches.input(green);
                    RoastState state = RoastState.charge(input);
                    while (!state.cracked()) {
                        RoastSimulator.tick(input, state, heat.level());
                    }
                    double cup = -1;
                    int underdeveloped = 0;
                    int light = 0;
                    while (state.phase() == RoastPhase.FIRST_CRACK) {
                        CoffeeBatch roasted = RoastBatches.toBatch(green, state);
                        if (roasted.roast().orElseThrow().defective()) {
                            assertEquals(0, light, what + ": only the start is defective");
                            underdeveloped++;
                        } else {
                            assertEquals(RoastOutcome.LIGHT, roasted.roast().orElseThrow().outcome(), what);
                            double quality = PourOver.brew(HandGrinder.grind(roasted, GrindSize.MEDIUM), 4, 3).quality();
                            if (light++ == 0) cup = quality;
                            assertEquals(cup, quality, 1e-9, what + " at " + state.seconds() + "s");
                        }
                        RoastSimulator.tick(input, state, heat.level());
                    }
                    double wait = underdeveloped / (double) (underdeveloped + light);
                    assertTrue(wait > 0.25 && wait < 0.45, what + ": underdeveloped for " + wait + " of the popping");
                }
            }
        }
    }
}
