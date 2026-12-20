package com.wally.coffee.sim.drink;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.brew.Brew;
import com.wally.coffee.sim.brew.Extraction;
import com.wally.coffee.sim.brew.Flavour;
import com.wally.coffee.sim.brew.PourOver;
import com.wally.coffee.sim.grind.GrindSize;
import com.wally.coffee.sim.grind.HandGrinder;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;

class DrinkingTest {
    private static final Roast MEDIUM = new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.8);

    private static CoffeeBatch ground(FruitGrade grade, Roast roast, GrindSize size) {
        return HandGrinder.grind(CoffeeBatch.fromCherries(Species.ARABICA, grade).withMoisture(1.6).withRoast(roast), size);
    }

    // A cup through the brewer: medium grind, the given doses and pours
    private static CoffeeBatch brewed(FruitGrade grade, int doses, int pours) {
        return PourOver.brew(ground(grade, MEDIUM, GrindSize.MEDIUM), doses, pours);
    }

    // A brewed cup with the given flavour and quality score, whatever made it
    private static CoffeeBatch tasting(Flavour flavour, double quality) {
        return ground(FruitGrade.STANDARD, MEDIUM, GrindSize.MEDIUM).withBrew(new Brew(15, 250, 200))
                .withExtraction(new Extraction(20, 1.3, flavour)).withQuality(quality);
    }

    private static Map<Feeling, Dose> byFeeling(Drink drink) {
        return drink.doses().stream().collect(Collectors.toMap(Dose::feeling, Function.identity()));
    }

    @Test
    void anOrdinaryCupOfStandardCoffeeFeelsGood() {
        CoffeeBatch cup = brewed(FruitGrade.STANDARD, 1, 1);
        assertEquals(Flavour.BALANCED, cup.extraction().orElseThrow().flavour());
        Drink drink = Drinking.drink(cup);
        assertEquals(Verdict.ORDINARY, drink.verdict());
        Map<Feeling, Dose> doses = byFeeling(drink);
        assertEquals(1, doses.get(Feeling.ENERGY).level());
        assertEquals(1, doses.get(Feeling.FOCUS).level());
        // Three minutes or more of lift, enough to be worth brewing next to a vanilla potion
        assertTrue(doses.get(Feeling.FOCUS).seconds() >= 180, "lasts " + doses.get(Feeling.FOCUS).seconds() + " s");
        assertTrue(drink.doses().stream().allMatch(dose -> dose.feeling().good()));
    }

    @Test
    void evenPoorBeansHelpWhenTheCupTastesRight() {
        Drink drink = Drinking.drink(tasting(Flavour.BALANCED, 0));
        assertEquals(Verdict.ORDINARY, drink.verdict());
        assertEquals((int) Drinking.LIFT_SECONDS, byFeeling(drink).get(Feeling.ENERGY).seconds());
    }

    @Test
    void greatCoffeeLiftsMoreAndLonger() {
        Drink ordinary = Drinking.drink(brewed(FruitGrade.STANDARD, 1, 1));
        Drink fine = Drinking.drink(brewed(FruitGrade.FINE, 1, 1));
        Drink specialty = Drinking.drink(brewed(FruitGrade.SPECIALTY, 1, 1));
        assertEquals(Verdict.GREAT, fine.verdict());
        assertEquals(Verdict.GREAT, specialty.verdict());
        assertEquals(2, byFeeling(fine).get(Feeling.FOCUS).level());
        assertEquals(1, byFeeling(fine).get(Feeling.ENERGY).level());
        assertEquals(2, byFeeling(specialty).get(Feeling.ENERGY).level());
        int o = byFeeling(ordinary).get(Feeling.FOCUS).seconds();
        int f = byFeeling(fine).get(Feeling.FOCUS).seconds();
        int s = byFeeling(specialty).get(Feeling.FOCUS).seconds();
        assertTrue(o < f && f < s, o + ", " + f + ", " + s);
    }

    @Test
    void aStrongCupKicksHarderButWearsOffSooner() {
        Drink balanced = Drinking.drink(tasting(Flavour.BALANCED, 50));
        Drink strong = Drinking.drink(tasting(Flavour.STRONG, 50));
        assertEquals(Verdict.ORDINARY, strong.verdict());
        assertEquals(2, byFeeling(strong).get(Feeling.FOCUS).level());
        assertTrue(byFeeling(strong).get(Feeling.FOCUS).seconds() < byFeeling(balanced).get(Feeling.FOCUS).seconds());
        // Brewed strong through the brewer: two doses in one pour
        CoffeeBatch concentrated = brewed(FruitGrade.FINE, 2, 1);
        assertEquals(Flavour.STRONG, concentrated.extraction().orElseThrow().flavour());
        assertEquals(Verdict.ORDINARY, Drinking.drink(concentrated).verdict(), "only a balanced cup is great");
    }

    @Test
    void badCupsGiveAMildPenaltyAndNoLift() {
        Map<Flavour, Feeling> expected = Map.of(Flavour.SOUR, Feeling.QUEASY, Flavour.BITTER, Feeling.JITTERS, Flavour.WEAK, Feeling.SLUGGISH);
        expected.forEach((flavour, feeling) -> {
            Drink drink = Drinking.drink(tasting(flavour, 40));
            assertEquals(Verdict.BAD, drink.verdict(), flavour.id());
            assertEquals(List.of(feeling), drink.doses().stream().map(Dose::feeling).toList(), flavour.id());
            Dose dose = drink.doses().getFirst();
            assertEquals(1, dose.level(), flavour.id());
            assertTrue(dose.seconds() <= 30, flavour.id() + " lasts " + dose.seconds() + " s");
        });
    }

    @Test
    void worseCupsPunishLonger() {
        int fair = Drinking.drink(tasting(Flavour.SOUR, 60)).doses().getFirst().seconds();
        int awful = Drinking.drink(tasting(Flavour.SOUR, 5)).doses().getFirst().seconds();
        assertTrue(fair < awful, fair + " then " + awful);
        assertEquals((int) Drinking.PENALTY_SECONDS, Drinking.drink(tasting(Flavour.BITTER, 100)).doses().getFirst().seconds());
    }

    @Test
    void brewingBadlyMakesABadCup() {
        CoffeeBatch coarse = PourOver.brew(ground(FruitGrade.FINE, MEDIUM, GrindSize.COARSE), 4, 4);
        CoffeeBatch fine = PourOver.brew(ground(FruitGrade.FINE, MEDIUM, GrindSize.FINE), 4, 4);
        CoffeeBatch watery = brewed(FruitGrade.FINE, 1, 2);
        assertEquals(List.of(Feeling.QUEASY), Drinking.drink(coarse).doses().stream().map(Dose::feeling).toList(), "sour");
        assertEquals(List.of(Feeling.JITTERS), Drinking.drink(fine).doses().stream().map(Dose::feeling).toList(), "bitter");
        assertEquals(List.of(Feeling.SLUGGISH), Drinking.drink(watery).doses().stream().map(Dose::feeling).toList(), "weak");
    }

    @Test
    void aDefectiveRoastIsBadHoweverItIsBrewed() {
        Roast burnt = new Roast(RoastOutcome.DEFECTIVE, RoastDefect.BURNT, 4);
        CoffeeBatch cup = ground(FruitGrade.SPECIALTY, burnt, GrindSize.MEDIUM).withBrew(new Brew(15, 250, 200))
                .withExtraction(new Extraction(20, 1.3, Flavour.BALANCED));
        Drink drink = Drinking.drink(cup);
        assertEquals(Verdict.BAD, drink.verdict());
        assertEquals(List.of(Feeling.QUEASY), drink.doses().stream().map(Dose::feeling).toList());
    }

    @Test
    void aCupSavedBeforeExtractionIsOrdinary() {
        CoffeeBatch old = ground(FruitGrade.STANDARD, MEDIUM, GrindSize.MEDIUM).withBrew(new Brew(15, 250, 200));
        assertTrue(old.extraction().isEmpty());
        assertEquals(Verdict.ORDINARY, Drinking.drink(old).verdict());
        assertEquals(Verdict.GREAT, Drinking.drink(old.withQuality(70)).verdict(), "fine beans are still great");
    }

    @Test
    void aCupWithNoBatchIsOrdinaryStandardCoffee() {
        Drink plain = Drinking.plain();
        assertEquals(Verdict.ORDINARY, plain.verdict());
        assertEquals(Drinking.drink(tasting(Flavour.BALANCED, CoffeeBatch.startingQuality(FruitGrade.STANDARD))), plain);
    }

    @Test
    void drinksAreChecked() {
        assertThrows(IllegalArgumentException.class, () -> new Dose(Feeling.ENERGY, 0, 1));
        assertThrows(IllegalArgumentException.class, () -> new Dose(Feeling.ENERGY, 10, 0));
        assertThrows(IllegalArgumentException.class, () -> new Drink(Verdict.BAD, List.of(new Dose(Feeling.ENERGY, 10, 1))));
        assertThrows(IllegalArgumentException.class, () -> new Drink(Verdict.ORDINARY, List.of(new Dose(Feeling.QUEASY, 10, 1))));
        assertThrows(IllegalArgumentException.class,
                () -> new Drink(Verdict.GREAT, List.of(new Dose(Feeling.FOCUS, 10, 1), new Dose(Feeling.FOCUS, 20, 2))));
    }
}
