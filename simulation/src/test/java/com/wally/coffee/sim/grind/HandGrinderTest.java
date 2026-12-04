package com.wally.coffee.sim.grind;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;

class HandGrinderTest {
    private static final CoffeeBatch GREEN = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(11);
    // Typical developments for each roast level off a pan at medium heat
    private static final Roast LIGHT = new Roast(RoastOutcome.LIGHT, RoastDefect.NONE, 0.6);
    private static final Roast MEDIUM = new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.8);
    private static final Roast DARK = new Roast(RoastOutcome.DARK, RoastDefect.NONE, 3.3);
    private static final Roast BURNT = new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 4.6);
    private static final Roast UNDERDEVELOPED = new Roast(RoastOutcome.DEFECTIVE, RoastDefect.UNDERDEVELOPED, 0);

    private static CoffeeBatch roasted(Roast roast) {
        return GREEN.withMoisture(1.6).withRoast(roast);
    }

    @Test
    void onlyRoastedWholeBeansCanBeGround() {
        assertFalse(HandGrinder.grindable(GREEN), "green coffee");
        assertTrue(HandGrinder.grindable(roasted(MEDIUM)), "roasted coffee");
        CoffeeBatch ground = HandGrinder.grind(roasted(MEDIUM), GrindSize.MEDIUM);
        assertFalse(HandGrinder.grindable(ground), "grounds");
        assertThrows(IllegalArgumentException.class, () -> HandGrinder.grind(GREEN, GrindSize.MEDIUM));
        assertThrows(IllegalArgumentException.class, () -> HandGrinder.grind(ground, GrindSize.FINE));
    }

    @Test
    void groundingKeepsEverythingElse() {
        CoffeeBatch roasted = roasted(MEDIUM);
        CoffeeBatch ground = HandGrinder.grind(roasted, GrindSize.COARSE);
        assertEquals(GrindSize.COARSE, ground.grind().orElseThrow().size());
        assertEquals(roasted.species(), ground.species());
        assertEquals(roasted.sourceGrade(), ground.sourceGrade());
        assertEquals(roasted.quality(), ground.quality(), "grinding doesn't change quality");
        assertEquals(roasted.moisture(), ground.moisture());
        assertEquals(roasted.roast(), ground.roast());
        assertEquals(ground, HandGrinder.grind(roasted, GrindSize.COARSE), "the same beans grind alike, so the grounds stack");
    }

    @ParameterizedTest
    @EnumSource(GrindSize.class)
    void finerTakesMoreTurning(GrindSize size) {
        if (size != GrindSize.FINE) {
            assertTrue(HandGrinder.turns(roasted(MEDIUM), size) < HandGrinder.turns(roasted(MEDIUM), size.next()), size.id());
        }
    }

    @Test
    void lightRoastsAreHarderToTurnThanDarkOnes() {
        int light = HandGrinder.turns(roasted(LIGHT), GrindSize.MEDIUM);
        int medium = HandGrinder.turns(roasted(MEDIUM), GrindSize.MEDIUM);
        int dark = HandGrinder.turns(roasted(DARK), GrindSize.MEDIUM);
        assertTrue(light > medium && medium > dark, light + ", " + medium + ", " + dark);
        // Holding use cranks every 4 ticks: even the hardest load grinds in a few seconds
        assertTrue(HandGrinder.turns(roasted(UNDERDEVELOPED), GrindSize.FINE) <= 20);
        assertTrue(HandGrinder.turns(roasted(BURNT), GrindSize.COARSE) >= 1);
    }

    @Test
    void mediumIsTheHandGrindersMostEvenSetting() {
        double coarse = HandGrinder.grind(MEDIUM, GrindSize.COARSE).consistency();
        double medium = HandGrinder.grind(MEDIUM, GrindSize.MEDIUM).consistency();
        double fine = HandGrinder.grind(MEDIUM, GrindSize.FINE).consistency();
        assertTrue(medium > coarse && medium > fine, coarse + ", " + medium + ", " + fine);
    }

    @Test
    void darkRoastsShatterIntoFinesMostAtFineSettings() {
        assertTrue(HandGrinder.grind(DARK, GrindSize.MEDIUM).consistency() < HandGrinder.grind(MEDIUM, GrindSize.MEDIUM).consistency());
        double coarseLoss = HandGrinder.grind(MEDIUM, GrindSize.COARSE).consistency() - HandGrinder.grind(DARK, GrindSize.COARSE).consistency();
        double fineLoss = HandGrinder.grind(MEDIUM, GrindSize.FINE).consistency() - HandGrinder.grind(DARK, GrindSize.FINE).consistency();
        assertTrue(fineLoss > coarseLoss, coarseLoss + " vs " + fineLoss);
        assertTrue(HandGrinder.grind(BURNT, GrindSize.FINE).consistency() < HandGrinder.grind(DARK, GrindSize.FINE).consistency());
    }

    @Test
    void rawBeansTearUnevenly() {
        assertTrue(HandGrinder.grind(UNDERDEVELOPED, GrindSize.MEDIUM).consistency()
                < HandGrinder.grind(LIGHT, GrindSize.MEDIUM).consistency());
    }

    @ParameterizedTest
    @EnumSource(GrindSize.class)
    void consistencyIsAWholePercentInRange(GrindSize size) {
        for (Roast roast : new Roast[] {LIGHT, MEDIUM, DARK, BURNT, UNDERDEVELOPED, new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 100)}) {
            double consistency = HandGrinder.grind(roast, size).consistency();
            assertTrue(consistency >= 0 && consistency <= 100, size.id() + " " + consistency);
            assertEquals(Math.rint(consistency), consistency);
        }
    }

    @Test
    void theAdjusterCyclesThroughEverySize() {
        assertEquals(GrindSize.MEDIUM, GrindSize.COARSE.next());
        assertEquals(GrindSize.FINE, GrindSize.MEDIUM.next());
        assertEquals(GrindSize.COARSE, GrindSize.FINE.next());
    }

    @Test
    void rejectsImpossibleConsistency() {
        assertThrows(IllegalArgumentException.class, () -> new Grind(GrindSize.FINE, 101));
        assertThrows(IllegalArgumentException.class, () -> new Grind(GrindSize.FINE, Double.NaN));
        assertThrows(NullPointerException.class, () -> new Grind(null, 50));
    }
}
