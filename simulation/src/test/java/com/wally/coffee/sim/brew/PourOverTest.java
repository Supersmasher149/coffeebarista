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

class PourOverTest {
    private static final CoffeeBatch ROASTED = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(1.6)
            .withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.8));

    private static CoffeeBatch ground(GrindSize size) {
        return HandGrinder.grind(ROASTED, size);
    }

    @Test
    void onlyGroundUnbrewedCoffeeBrews() {
        assertFalse(PourOver.brewable(ROASTED), "whole beans");
        assertTrue(PourOver.brewable(ground(GrindSize.MEDIUM)), "grounds");
        CoffeeBatch brewed = PourOver.brew(ground(GrindSize.MEDIUM), 1, 1);
        assertFalse(PourOver.brewable(brewed), "a brewed cup");
        assertFalse(HandGrinder.grindable(brewed), "a brewed cup can't be ground");
        assertThrows(IllegalArgumentException.class, () -> PourOver.brew(ROASTED, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> PourOver.brew(brewed, 1, 1));
    }

    @Test
    void oneGroundsAndOnePourMakeAnOrdinaryCup() {
        CoffeeBatch ground = ground(GrindSize.MEDIUM);
        CoffeeBatch cup = PourOver.brew(ground, 1, 1);
        Brew brew = cup.brew().orElseThrow();
        assertEquals(15, brew.dose());
        assertEquals(250, brew.water());
        assertEquals(16.7, brew.ratio(), 0.05);
        assertTrue(brew.seconds() >= 150 && brew.seconds() <= 240, "a pour-over takes about three minutes, took " + brew.seconds());
        assertEquals(1, PourOver.cups(1, 1));
        // In game time that is a short wait
        int ticks = PourOver.ticks(brew.seconds());
        assertTrue(ticks >= 15 * 20 && ticks <= 25 * 20, ticks + " ticks");
        // Brewing keeps everything else; the score only drops by what the brew missed (a few points for an ordinary cup)
        assertEquals(ground.quality(), cup.quality(), 3);
        assertTrue(cup.quality() <= ground.quality());
        assertEquals(ground.roast(), cup.roast());
        assertEquals(ground.grind(), cup.grind());
        assertEquals(cup, PourOver.brew(ground, 1, 1), "the same brew makes the same cups, so they stack");
    }

    @Test
    void finerGrindsDrainSlower() {
        double coarse = PourOver.drawdown(ground(GrindSize.COARSE), 1, 1);
        double medium = PourOver.drawdown(ground(GrindSize.MEDIUM), 1, 1);
        double fine = PourOver.drawdown(ground(GrindSize.FINE), 1, 1);
        assertTrue(coarse < medium && medium < fine, coarse + ", " + medium + ", " + fine);
    }

    @Test
    void anUnevenGrindClogsTheFilter() {
        assertTrue(PourOver.drawdown(new Grind(GrindSize.MEDIUM, 40), 15, 250) > PourOver.drawdown(new Grind(GrindSize.MEDIUM, 80), 15, 250));
    }

    @Test
    void moreCoffeeAndMoreWaterTakeLonger() {
        CoffeeBatch ground = ground(GrindSize.MEDIUM);
        assertTrue(PourOver.drawdown(ground, 2, 1) > PourOver.drawdown(ground, 1, 1), "deeper bed");
        assertTrue(PourOver.drawdown(ground, 1, 2) > PourOver.drawdown(ground, 1, 1), "more water");
        // A full filter at medium is done in under two minutes of game time; a full filter of uneven fine grounds
        // chokes, but still drains within four
        assertTrue(PourOver.ticks(PourOver.drawdown(ground, 4, 4)) <= 120 * 20);
        assertTrue(PourOver.ticks(PourOver.drawdown(new Grind(GrindSize.FINE, 40), 60, 1000)) <= 240 * 20);
    }

    @Test
    void theCarafeFillsACupPerTwoHundredMillilitres() {
        assertEquals(1, PourOver.cups(1, 1));
        assertEquals(2, PourOver.cups(2, 2));
        assertEquals(4, PourOver.cups(1, 4));
        assertEquals(1, PourOver.cups(4, 1), "a tiny, strong brew still fills one cup");
    }

    @Test
    void theRatioFollowsTheMeasures() {
        assertEquals(500.0 / 30, PourOver.brew(ground(GrindSize.MEDIUM), 2, 2).brew().orElseThrow().ratio(), 1e-9);
        assertEquals(1000.0 / 15, PourOver.brew(ground(GrindSize.MEDIUM), 1, 4).brew().orElseThrow().ratio(), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> PourOver.brew(ground(GrindSize.MEDIUM), 0, 1));
        assertThrows(IllegalArgumentException.class, () -> PourOver.brew(ground(GrindSize.MEDIUM), 1, PourOver.MAX_POURS + 1));
    }

    @Test
    void rejectsImpossibleBrews() {
        assertThrows(IllegalArgumentException.class, () -> new Brew(0, 250, 180));
        assertThrows(IllegalArgumentException.class, () -> new Brew(15, Double.NaN, 180));
        assertThrows(IllegalArgumentException.class, () -> new Brew(15, 250, Double.POSITIVE_INFINITY));
    }
}
