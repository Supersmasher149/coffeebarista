package com.wally.coffee.sim.brew;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;

class ExtractionTest {
    private static final Roast MEDIUM = new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.8);

    // A ground batch of the given species, roast and grind, ready to be brewed
    private static CoffeeBatch ground(Species species, Roast roast, Grind grind) {
        return CoffeeBatch.fromCherries(species, FruitGrade.FINE).withMoisture(1.6).withRoast(roast).withGrind(grind);
    }

    private static CoffeeBatch cup(Species species, Roast roast, Grind grind, double dose, double water, double seconds) {
        return ground(species, roast, grind).withBrew(new Brew(dose, water, seconds));
    }

    private static Extraction measure(Grind grind, double seconds) {
        return Extraction.measure(cup(Species.ARABICA, MEDIUM, grind, 15, 250, seconds));
    }

    @Test
    void anOrdinaryRecipeTastesBalanced() {
        CoffeeBatch roasted = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(1.6).withRoast(MEDIUM);
        CoffeeBatch ground = HandGrinder.grind(roasted, GrindSize.MEDIUM);
        CoffeeBatch cup = PourOver.brew(ground, 1, 1);
        Extraction extraction = cup.extraction().orElseThrow();
        assertEquals(Flavour.BALANCED, extraction.flavour());
        assertTrue(extraction.yield() >= 19 && extraction.yield() <= 21, "yield " + extraction.yield());
        assertTrue(extraction.strength() >= 1.15 && extraction.strength() <= 1.45, "strength " + extraction.strength());
        // Only the small spread of a hand grinder's medium setting costs anything
        assertTrue(ground.quality() - cup.quality() < 3, "quality " + cup.quality());
    }

    @Test
    void biggerBrewsAtTheOrdinaryRatioStayBalanced() {
        CoffeeBatch roasted = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(1.6).withRoast(MEDIUM);
        CoffeeBatch ground = HandGrinder.grind(roasted, GrindSize.MEDIUM);
        Extraction one = PourOver.brew(ground, 1, 1).extraction().orElseThrow();
        for (int doses = 2; doses <= PourOver.MAX_GROUNDS; doses++) {
            Extraction more = PourOver.brew(ground, doses, doses).extraction().orElseThrow();
            assertEquals(Flavour.BALANCED, more.flavour(), doses + " doses in " + doses + " pours");
            assertEquals(one.yield(), more.yield(), 0.5, "yield of " + doses + " doses in " + doses + " pours");
        }
    }

    // The guide's "Light Arabica: 4 coffee, 1 Water Bucket" (a bucket is three pours)
    @Test
    void lightArabicaBalancesOnlyAtFourDosesToThreePours() {
        for (double development : new double[] {0.3, 0.6, 0.99}) {
            Roast light = new Roast(RoastOutcome.LIGHT, RoastDefect.NONE, development);
            for (int doses = 1; doses <= PourOver.MAX_GROUNDS; doses++) {
                for (int pours = 1; pours <= PourOver.MAX_POURS; pours++) {
                    // Too much water is weak, equal parts included, and any more coffee is strong
                    Flavour expected = doses == 4 && pours == 3 ? Flavour.BALANCED : doses <= pours ? Flavour.WEAK : Flavour.STRONG;
                    assertEquals(expected, handBrew(Species.ARABICA, light, GrindSize.MEDIUM, doses, pours),
                            doses + " doses in " + pours + " pours at development " + development);
                }
            }
            assertEquals(Flavour.SOUR, handBrew(Species.ARABICA, light, GrindSize.COARSE, 4, 3));
            assertEquals(Flavour.BITTER, handBrew(Species.ARABICA, light, GrindSize.FINE, 4, 3));
        }
    }

    // Why that hint names Arabica and the light roast
    @Test
    void lightRobustaAndMediumRoastsBalanceAtEqualDosesAndPours() {
        Roast light = new Roast(RoastOutcome.LIGHT, RoastDefect.NONE, 0.6);
        for (int parts = 1; parts <= PourOver.MAX_GROUNDS; parts++) {
            assertEquals(Flavour.BALANCED, handBrew(Species.ROBUSTA, light, GrindSize.MEDIUM, parts, parts));
            assertEquals(Flavour.BALANCED, handBrew(Species.ROBUSTA, MEDIUM, GrindSize.MEDIUM, parts, parts));
            assertEquals(Flavour.BALANCED, handBrew(Species.ARABICA, MEDIUM, GrindSize.MEDIUM, parts, parts));
        }
        assertEquals(Flavour.STRONG, handBrew(Species.ROBUSTA, light, GrindSize.MEDIUM, 4, 3));
        assertEquals(Flavour.STRONG, handBrew(Species.ARABICA, MEDIUM, GrindSize.MEDIUM, 4, 3));
    }

    // What a roast tastes like ground in the hand grinder and brewed in the carafe
    private static Flavour handBrew(Species species, Roast roast, GrindSize size, int doses, int pours) {
        CoffeeBatch roasted = CoffeeBatch.fromCherries(species, FruitGrade.FINE).withMoisture(1.6).withRoast(roast);
        return PourOver.brew(HandGrinder.grind(roasted, size), doses, pours).extraction().orElseThrow().flavour();
    }

    @Test
    void grindStillDecidesABigBrew() {
        CoffeeBatch roasted = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(1.6).withRoast(MEDIUM);
        int full = PourOver.MAX_GROUNDS;
        assertEquals(Flavour.SOUR, PourOver.brew(HandGrinder.grind(roasted, GrindSize.COARSE), full, full).extraction().orElseThrow().flavour());
        assertEquals(Flavour.BITTER, PourOver.brew(HandGrinder.grind(roasted, GrindSize.FINE), full, full).extraction().orElseThrow().flavour());
    }

    @Test
    void tooCoarseAndShortIsSour() {
        Extraction extraction = Extraction.measure(cup(Species.ARABICA, MEDIUM, new Grind(GrindSize.COARSE, 72), 15, 250, 120));
        assertEquals(Flavour.SOUR, extraction.flavour());
        assertTrue(extraction.yield() < Extraction.IDEAL_YIELD_LOW, "yield " + extraction.yield());
    }

    @Test
    void tooFineAndLongIsBitter() {
        Extraction extraction = Extraction.measure(cup(Species.ARABICA, MEDIUM, new Grind(GrindSize.FINE, 68), 15, 250, 360));
        assertEquals(Flavour.BITTER, extraction.flavour());
        assertTrue(extraction.yield() > Extraction.IDEAL_YIELD_HIGH, "yield " + extraction.yield());
    }

    @Test
    void theSameBrewWithWaterTooMuchOrLittleIsWeakOrStrong() {
        // Through the brewer, so each brew drains for as long as its size takes
        CoffeeBatch roasted = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(1.6).withRoast(MEDIUM);
        CoffeeBatch ground = HandGrinder.grind(roasted, GrindSize.MEDIUM);
        Extraction ordinary = PourOver.brew(ground, 1, 1).extraction().orElseThrow();
        Extraction diluted = PourOver.brew(ground, 1, 2).extraction().orElseThrow();
        Extraction concentrated = PourOver.brew(ground, 2, 1).extraction().orElseThrow();
        assertEquals(Flavour.BALANCED, ordinary.flavour());
        assertEquals(ordinary.yield(), diluted.yield(), 0.5, "more water, drained for as long as it takes, gives up about as much");
        assertEquals(Flavour.WEAK, diluted.flavour());
        assertEquals(Flavour.STRONG, concentrated.flavour());
        assertTrue(concentrated.strength() > ordinary.strength());
    }

    @Test
    void theFlavourBandsAreSharp() {
        assertEquals(Flavour.SOUR, Extraction.flavour(17.9, 1.3));
        assertEquals(Flavour.BALANCED, Extraction.flavour(18, 1.3));
        assertEquals(Flavour.BALANCED, Extraction.flavour(22, 1.3));
        assertEquals(Flavour.BITTER, Extraction.flavour(22.1, 1.3));
        assertEquals(Flavour.WEAK, Extraction.flavour(20, 1.14));
        assertEquals(Flavour.BALANCED, Extraction.flavour(20, 1.15));
        assertEquals(Flavour.BALANCED, Extraction.flavour(20, 1.45));
        assertEquals(Flavour.STRONG, Extraction.flavour(20, 1.46));
        // Too little dissolved tastes sour whatever the strength
        assertEquals(Flavour.SOUR, Extraction.flavour(12, 2.5));
    }

    @Test
    void contactTimeRaisesYield() {
        double last = -1;
        for (int seconds = 60; seconds <= 600; seconds += 30) {
            double yield = measure(new Grind(GrindSize.MEDIUM, 78), seconds).yield();
            assertTrue(yield > last, seconds + " s gives " + yield + ", not more than " + last);
            last = yield;
        }
    }

    @Test
    void finerGrindsRaiseYield() {
        double coarse = measure(new Grind(GrindSize.COARSE, 78), 200).yield();
        double medium = measure(new Grind(GrindSize.MEDIUM, 78), 200).yield();
        double fine = measure(new Grind(GrindSize.FINE, 78), 200).yield();
        assertTrue(coarse < medium && medium < fine, coarse + ", " + medium + ", " + fine);
    }

    @Test
    void darkerRoastsRaiseYield() {
        Grind grind = new Grind(GrindSize.MEDIUM, 78);
        double light = Extraction.measure(cup(Species.ARABICA, new Roast(RoastOutcome.LIGHT, RoastDefect.NONE, 0.5), grind, 15, 250, 200)).yield();
        double medium = Extraction.measure(cup(Species.ARABICA, MEDIUM, grind, 15, 250, 200)).yield();
        double dark = Extraction.measure(cup(Species.ARABICA, new Roast(RoastOutcome.DARK, RoastDefect.NONE, 3), grind, 15, 250, 200)).yield();
        assertTrue(light < medium && medium < dark, light + ", " + medium + ", " + dark);
    }

    @Test
    void moreEvenGrindsRaiseYield() {
        // Boulders under-extract more than fines over-extract at this contact time, so the mix gives up less
        double last = -1;
        for (int consistency = 40; consistency <= 100; consistency += 5) {
            double yield = measure(new Grind(GrindSize.MEDIUM, consistency), 200).yield();
            assertTrue(yield > last, consistency + " gives " + yield);
            last = yield;
        }
    }

    @Test
    void robustaGivesUpMoreThanArabica() {
        Grind grind = new Grind(GrindSize.MEDIUM, 78);
        Extraction arabica = Extraction.measure(cup(Species.ARABICA, MEDIUM, grind, 15, 250, 200));
        Extraction robusta = Extraction.measure(cup(Species.ROBUSTA, MEDIUM, grind, 15, 250, 200));
        assertTrue(robusta.yield() > arabica.yield());
        assertTrue(robusta.strength() > arabica.strength(), "Robusta has more body");
    }

    @Test
    void anIdealCupKeepsItsScore() {
        CoffeeBatch ideal = cup(Species.ARABICA, MEDIUM, new Grind(GrindSize.MEDIUM, 100), 15, 250, 200);
        CoffeeBatch extracted = Extraction.extract(ideal);
        assertEquals(Flavour.BALANCED, extracted.extraction().orElseThrow().flavour());
        assertEquals(ideal.quality(), extracted.quality());
        assertEquals(ideal.quality(), ideal.withExtraction(extracted.extraction().orElseThrow()).quality());
    }

    @Test
    void missingTheIdealCostsScore() {
        Grind grind = new Grind(GrindSize.MEDIUM, 100);
        CoffeeBatch balanced = Extraction.extract(cup(Species.ARABICA, MEDIUM, grind, 15, 250, 200));
        CoffeeBatch sour = Extraction.extract(cup(Species.ARABICA, MEDIUM, grind, 15, 250, 60));
        CoffeeBatch bitter = Extraction.extract(cup(Species.ARABICA, MEDIUM, grind, 15, 250, 400));
        CoffeeBatch weak = Extraction.extract(cup(Species.ARABICA, MEDIUM, grind, 15, 600, 200));
        assertTrue(sour.quality() < balanced.quality() - 5, "sour " + sour.quality());
        assertTrue(bitter.quality() < balanced.quality() - 5, "bitter " + bitter.quality());
        assertTrue(weak.quality() < balanced.quality(), "weak " + weak.quality());
    }

    @Test
    void poorConsistencyCostsScore() {
        CoffeeBatch even = Extraction.extract(cup(Species.ARABICA, MEDIUM, new Grind(GrindSize.MEDIUM, 80), 15, 250, 200));
        CoffeeBatch uneven = Extraction.extract(cup(Species.ARABICA, MEDIUM, new Grind(GrindSize.MEDIUM, 40), 15, 250, 200));
        assertTrue(uneven.quality() < even.quality() - 10, "even " + even.quality() + ", uneven " + uneven.quality());
    }

    @Test
    void aDefectiveRoastCostsScore() {
        Grind grind = new Grind(GrindSize.MEDIUM, 100);
        Roast burnt = new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 4);
        CoffeeBatch fine = Extraction.extract(cup(Species.ARABICA, MEDIUM, grind, 15, 250, 200));
        CoffeeBatch defective = Extraction.extract(cup(Species.ARABICA, burnt, grind, 15, 250, 200));
        assertTrue(defective.quality() < fine.quality() - 10);
    }

    @Test
    void qualityNeverLeavesItsRange() {
        CoffeeBatch low = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.DEFECTIVE).withRoast(MEDIUM)
                .withGrind(new Grind(GrindSize.COARSE, 0)).withBrew(new Brew(15, 250, 40));
        assertEquals(0, Extraction.extract(low).quality());
    }

    @Test
    void measuringNeedsABrewAGrindAndARoast() {
        CoffeeBatch roasted = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withRoast(MEDIUM);
        assertThrows(IllegalArgumentException.class, () -> Extraction.measure(roasted));
        assertThrows(IllegalArgumentException.class, () -> Extraction.measure(roasted.withGrind(new Grind(GrindSize.MEDIUM, 78))));
    }

    @Test
    void rejectsImpossibleMeasures() {
        assertThrows(IllegalArgumentException.class, () -> new Extraction(-1, 1.2, Flavour.BALANCED));
        assertThrows(IllegalArgumentException.class, () -> new Extraction(20, Double.NaN, Flavour.BALANCED));
        assertThrows(NullPointerException.class, () -> new Extraction(20, 1.2, null));
    }

    @Test
    void yieldNeverPassesTheCeiling() {
        assertFalse(Extraction.yieldAt(1000) > 28);
        assertTrue(Extraction.yieldAt(0) == 0);
    }
}
