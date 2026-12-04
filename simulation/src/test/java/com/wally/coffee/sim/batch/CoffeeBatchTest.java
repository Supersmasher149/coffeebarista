package com.wally.coffee.sim.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Optional;

import com.wally.coffee.sim.grind.Grind;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;

class CoffeeBatchTest {
    @Test
    void freshCherriesStartWetWithTheirGradesQuality() {
        CoffeeBatch batch = CoffeeBatch.fromCherries(Species.ROBUSTA, FruitGrade.FINE);
        assertEquals(Species.ROBUSTA, batch.species());
        assertEquals(FruitGrade.FINE, batch.sourceGrade());
        assertEquals(CoffeeBatch.FRESH_CHERRY_MOISTURE, batch.moisture());
        assertEquals(CoffeeBatch.startingQuality(FruitGrade.FINE), batch.quality());
        assertEquals(FruitGrade.FINE, batch.grade());
    }

    @ParameterizedTest
    @EnumSource(FruitGrade.class)
    void startingQualityStaysInsideItsGrade(FruitGrade grade) {
        assertEquals(grade, FruitGrade.fromScore(CoffeeBatch.startingQuality(grade)));
    }

    @Test
    void betterCherriesStartBetter() {
        FruitGrade[] grades = FruitGrade.values();
        for (int i = 1; i < grades.length; i++) {
            assertTrue(CoffeeBatch.startingQuality(grades[i]) > CoffeeBatch.startingQuality(grades[i - 1]), grades[i].id());
        }
    }

    @Test
    void dryingKeepsQualityAndOrigin() {
        CoffeeBatch fresh = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.SPECIALTY);
        CoffeeBatch dried = fresh.withMoisture(11.5);
        assertEquals(11.5, dried.moisture());
        assertEquals(fresh.quality(), dried.quality());
        assertEquals(fresh.species(), dried.species());
        assertEquals(fresh.sourceGrade(), dried.sourceGrade());
    }

    @Test
    void qualityCarriesForwardThroughSeveralSteps() {
        CoffeeBatch batch = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE)
                .withMoisture(30)
                .adjustQuality(-12)
                .withMoisture(11)
                .adjustQuality(+2);
        assertEquals(CoffeeBatch.startingQuality(FruitGrade.FINE) - 10, batch.quality());
        assertEquals(11, batch.moisture());
    }

    @Test
    void aRoastStaysWithTheBatchThroughLaterSteps() {
        CoffeeBatch green = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(11);
        assertTrue(green.roast().isEmpty(), "green coffee is unroasted");
        Roast medium = new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.5);
        CoffeeBatch roasted = green.withRoast(medium).withMoisture(1.5).adjustQuality(-3);
        assertEquals(Optional.of(medium), roasted.roast());
        assertEquals(green.quality() - 3, roasted.quality());
        assertNotEquals(green.withMoisture(1.5).adjustQuality(-3), roasted, "a roasted batch never stacks with an unroasted one");
    }

    @Test
    void aGrindStaysWithTheBatchThroughLaterSteps() {
        Roast medium = new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.5);
        CoffeeBatch roasted = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(1.5).withRoast(medium);
        assertTrue(roasted.grind().isEmpty(), "whole beans are unground");
        Grind grind = new Grind(GrindSize.MEDIUM, 76);
        CoffeeBatch ground = roasted.withGrind(grind).adjustQuality(-2).withMoisture(2);
        assertEquals(Optional.of(grind), ground.grind());
        assertEquals(Optional.of(medium), ground.roast());
        assertNotEquals(roasted.adjustQuality(-2).withMoisture(2), ground, "ground coffee never stacks with whole beans");
    }

    @Test
    void aRoastsDefectMatchesItsOutcome() {
        assertThrows(IllegalArgumentException.class, () -> new Roast(RoastOutcome.MEDIUM, RoastDefect.BURNT, 5));
        assertThrows(IllegalArgumentException.class, () -> new Roast(RoastOutcome.DEFECTIVE, RoastDefect.NONE, 5));
        assertThrows(IllegalArgumentException.class, () -> new Roast(RoastOutcome.LIGHT, RoastDefect.NONE, -1));
    }

    @Test
    void damageCanLowerTheGradeButNotTheSource() {
        CoffeeBatch batch = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.SPECIALTY).adjustQuality(-50);
        assertEquals(FruitGrade.STANDARD, batch.grade());
        assertEquals(FruitGrade.SPECIALTY, batch.sourceGrade());
    }

    @Test
    void changesStayWithinRange() {
        CoffeeBatch batch = CoffeeBatch.fromCherries(Species.ROBUSTA, FruitGrade.STANDARD);
        assertEquals(0, batch.withMoisture(-5).moisture());
        assertEquals(100, batch.withMoisture(140).moisture());
        assertEquals(0, batch.adjustQuality(-500).quality());
        assertEquals(100, batch.adjustQuality(500).quality());
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.1, 100.1, Double.NaN, Double.POSITIVE_INFINITY})
    void rejectsImpossibleValues(double value) {
        assertThrows(IllegalArgumentException.class, () -> new CoffeeBatch(Species.ARABICA, FruitGrade.FINE, value, 50));
        assertThrows(IllegalArgumentException.class, () -> new CoffeeBatch(Species.ARABICA, FruitGrade.FINE, 50, value));
    }

    @Test
    void rejectsMissingOrigin() {
        assertThrows(NullPointerException.class, () -> new CoffeeBatch(null, FruitGrade.FINE, 50, 50));
        assertThrows(NullPointerException.class, () -> new CoffeeBatch(Species.ARABICA, null, 50, 50));
    }

    @Test
    void equalBatchesCompareEqualSoTheirItemsStack() {
        assertEquals(CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(11),
                CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(11));
        assertNotEquals(CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE),
                CoffeeBatch.fromCherries(Species.ROBUSTA, FruitGrade.FINE));
    }
}
