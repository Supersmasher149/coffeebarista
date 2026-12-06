package com.wally.coffee.sim.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;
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
    void aBrewStaysWithTheBatch() {
        Roast medium = new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.5);
        CoffeeBatch ground = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withRoast(medium).withGrind(new Grind(GrindSize.MEDIUM, 76));
        assertTrue(ground.brew().isEmpty(), "grounds are unbrewed");
        Brew brew = new Brew(15, 250, 190);
        CoffeeBatch cup = ground.withBrew(brew).adjustQuality(-1);
        assertEquals(Optional.of(brew), cup.brew());
        assertEquals(ground.grind(), cup.grind());
        assertNotEquals(ground.adjustQuality(-1), cup, "a cup never stacks with grounds");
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

    // A batch with every optional attribute set, so a with method that forgets one shows up below
    private static final CoffeeBatch EVERYTHING = CoffeeBatch.fromCherries(Species.ROBUSTA, FruitGrade.FINE)
            .withMoisture(1.6)
            .withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.42))
            .withGrind(new Grind(GrindSize.MEDIUM, 76))
            .withBrew(new Brew(30, 500, 260, 0.75))
            .withExtraction(new Extraction(21.5, 1.3, Flavour.BALANCED))
            .adjustQuality(-4);

    @Test
    void theSampleBatchSetsEveryOptionalAttribute() throws ReflectiveOperationException {
        for (RecordComponent component : CoffeeBatch.class.getRecordComponents()) {
            if (component.getAccessor().invoke(EVERYTHING) instanceof Optional<?> value) {
                assertTrue(value.isPresent(), "set " + component.getName() + " on EVERYTHING");
            }
        }
    }

    @Test
    void eachWithMethodChangesOnlyItsOwnAttribute() throws ReflectiveOperationException {
        Map<String, UnaryOperator<CoffeeBatch>> steps = Map.of(
                "moisture", batch -> batch.withMoisture(9),
                "quality", batch -> batch.withQuality(33),
                "roast", batch -> batch.withRoast(new Roast(RoastOutcome.DARK, RoastDefect.NONE, 3.1)),
                "grind", batch -> batch.withGrind(new Grind(GrindSize.COARSE, 61)),
                "brew", batch -> batch.withBrew(new Brew(15, 250, 190)),
                "extraction", batch -> batch.withExtraction(new Extraction(18.2, 1.1, Flavour.WEAK)));
        Set<String> names = Arrays.stream(CoffeeBatch.class.getRecordComponents()).map(RecordComponent::getName)
                .collect(Collectors.toSet());
        for (Map.Entry<String, UnaryOperator<CoffeeBatch>> step : steps.entrySet()) {
            assertTrue(names.contains(step.getKey()), step.getKey());
            CoffeeBatch changed = step.getValue().apply(EVERYTHING);
            for (RecordComponent component : CoffeeBatch.class.getRecordComponents()) {
                Object before = component.getAccessor().invoke(EVERYTHING);
                Object after = component.getAccessor().invoke(changed);
                if (component.getName().equals(step.getKey())) {
                    assertNotEquals(before, after, step.getKey() + " should change");
                } else {
                    assertEquals(before, after, "with " + step.getKey() + " must keep " + component.getName());
                }
            }
        }
    }

    @Test
    void onlyRoastedCoffeeCanBeGround() {
        CoffeeBatch green = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(11);
        assertThrows(IllegalArgumentException.class, () -> green.withGrind(new Grind(GrindSize.FINE, 54)));
        assertThrows(IllegalArgumentException.class, () -> new CoffeeBatch(Species.ARABICA, FruitGrade.FINE, 11, 70,
                Optional.empty(), Optional.of(new Grind(GrindSize.FINE, 54)), Optional.empty(), Optional.empty()));
    }

    @Test
    void onlyBrewedCoffeeCanHaveAnExtraction() {
        CoffeeBatch grounds = EVERYTHING.withBrew(EVERYTHING.brew().orElseThrow());
        CoffeeBatch unbrewed = new CoffeeBatch(Species.ARABICA, FruitGrade.FINE, 1.6, 70, EVERYTHING.roast(), EVERYTHING.grind(),
                Optional.empty(), Optional.empty());
        assertTrue(unbrewed.extraction().isEmpty(), "grounds are unbrewed, so have no extraction");
        assertThrows(IllegalArgumentException.class, () -> unbrewed.withExtraction(new Extraction(20, 1.2, Flavour.BALANCED)));
        assertThrows(IllegalArgumentException.class, () -> new CoffeeBatch(Species.ARABICA, FruitGrade.FINE, 1.6, 70,
                EVERYTHING.roast(), EVERYTHING.grind(), Optional.empty(), Optional.of(new Extraction(20, 1.2, Flavour.BALANCED))));
        assertEquals(Optional.of(new Extraction(21.5, 1.3, Flavour.BALANCED)), grounds.extraction(), "a brew keeps its extraction");
    }

    @Test
    void onlyGroundCoffeeCanBeBrewed() {
        CoffeeBatch roasted = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).withMoisture(1.6)
                .withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.5));
        assertThrows(IllegalArgumentException.class, () -> roasted.withBrew(new Brew(15, 250, 190)));
        assertThrows(IllegalArgumentException.class, () -> new CoffeeBatch(Species.ARABICA, FruitGrade.FINE, 1.6, 70,
                roasted.roast(), Optional.empty(), Optional.of(new Brew(15, 250, 190)), Optional.empty()));
    }

    @Test
    void withQualitySetsTheScoreWithinRange() {
        assertEquals(33, EVERYTHING.withQuality(33).quality());
        assertEquals(0, EVERYTHING.withQuality(-5).quality());
        assertEquals(100, EVERYTHING.withQuality(140).quality());
    }
}
