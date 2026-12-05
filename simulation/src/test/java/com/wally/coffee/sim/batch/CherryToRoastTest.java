package com.wally.coffee.sim.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.wally.coffee.sim.drying.DryingBatches;
import com.wally.coffee.sim.drying.DryingConditions;
import com.wally.coffee.sim.drying.DryingHistory;
import com.wally.coffee.sim.drying.DryingSimulator;
import com.wally.coffee.sim.drying.DryingState;
import com.wally.coffee.sim.drying.DryingStatus;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.RoastBatches;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastHeat;
import com.wally.coffee.sim.roast.RoastInput;
import com.wally.coffee.sim.roast.RoastOutcome;
import com.wally.coffee.sim.roast.RoastPhase;
import com.wally.coffee.sim.roast.RoastSimulator;
import com.wally.coffee.sim.roast.RoastState;

/**
 * Picked cherries all the way to a roast, through the same calls the drying rack, the hulling recipe and the roasting
 * pan make. Between steps a lot exists only as what an item stack carries, a {@link Lot}: the batch and, once dried,
 * its drying history. Nothing else survives a save.
 */
class CherryToRoastTest {
    private static final int HOUR = DryingSimulator.TICKS_PER_DAY / 24;
    private static final DryingConditions PLAINS_SUN = new DryingConditions(0.8F, 0.4F, true, false, false);
    private static final DryingConditions PLAINS_NIGHT = new DryingConditions(0.8F, 0.4F, false, false, false);
    private static final DryingConditions PLAINS_RAIN = new DryingConditions(0.8F, 0.4F, false, true, false);

    /** What a stack of cherries or coffee carries between steps: the item components, nothing more. */
    private record Lot(CoffeeBatch batch, Optional<DryingHistory> history) {}

    /** Cherries straight off the shrub: no batch yet, so the rack starts one (as {@code CoffeeBatches.fromCherries}). */
    private static Lot picked(Species species, FruitGrade grade) {
        return new Lot(CoffeeBatch.fromCherries(species, grade), Optional.empty());
    }

    /** A rack lot: where the cherries start on the rack, as {@code CoffeeBatches.dryingState} works it out. */
    private static final class RackLot {
        final Lot origin;
        final DryingState state;
        int hours;

        RackLot(Lot origin) {
            this.origin = origin;
            this.state = origin.history().isEmpty() ? DryingState.fresh(origin.batch().species())
                    : DryingBatches.resume(origin.batch(), origin.history().get());
        }

        void dry(DryingConditions conditions, int hours) {
            CoffeeBatch batch = this.origin.batch();
            for (int i = 0; i < hours; i++, this.hours++) {
                DryingSimulator.step(this.state, batch.species(), batch.sourceGrade(), conditions, HOUR);
            }
        }

        /** Clear days and nights until the rack says the lot is dried, as on an open rack in the plains. */
        void dryInTheSun() {
            while (DryingSimulator.status(this.state) == DryingStatus.DRYING
                    || DryingSimulator.status(this.state) == DryingStatus.UNDER_DRIED) {
                if (this.hours > 24 * 30) {
                    throw new AssertionError("never dried");
                }
                this.dry(this.hours % 24 < 12 ? PLAINS_SUN : PLAINS_NIGHT, 1);
            }
        }

        /** Taking the lot off, as {@code DryingRackBlockEntity} does: the dried batch and its history. */
        Lot takeOff() {
            double start = DryingBatches.startQuality(this.origin.batch(), this.origin.history());
            return new Lot(DryingBatches.toBatch(this.state, this.origin.batch(), start),
                    Optional.of(DryingBatches.history(this.state, start)));
        }
    }

    /** The hulling recipe: only dry enough cherries, and only the batch carries on to green coffee. */
    private static CoffeeBatch hull(Lot dried) {
        assertTrue(DryingBatches.hullable(dried.batch()), "too wet to hull at " + dried.batch().moisture() + "%");
        return dried.batch();
    }

    /** A roasting pan at medium heat, taken off once the roast reaches {@code phase}. */
    private static CoffeeBatch roast(CoffeeBatch green, RoastPhase phase) {
        RoastInput input = RoastBatches.input(green);
        RoastState state = RoastState.charge(input);
        while (state.phase() != phase) {
            if (state.ticks > 10 * 60 * RoastSimulator.TICKS_PER_SECOND) {
                throw new AssertionError("never reached " + phase);
            }
            RoastSimulator.tick(input, state, RoastHeat.MEDIUM.level());
        }
        return RoastBatches.toBatch(green, state);
    }

    private static CoffeeBatch sunDriedAndRoasted(Species species, FruitGrade grade) {
        RackLot rack = new RackLot(picked(species, grade));
        rack.dryInTheSun();
        return roast(hull(rack.takeOff()), RoastPhase.DEVELOPING);
    }

    @Test
    void fineArabicaCherriesBecomeAFineMediumRoast() {
        Lot cherries = picked(Species.ARABICA, FruitGrade.FINE);
        RackLot rack = new RackLot(cherries);
        rack.dryInTheSun();
        Lot dried = rack.takeOff();

        CoffeeBatch driedBatch = dried.batch();
        assertEquals(Species.ARABICA, driedBatch.species());
        assertEquals(FruitGrade.FINE, driedBatch.sourceGrade());
        assertTrue(driedBatch.moisture() >= DryingSimulator.IDEAL_MIN && driedBatch.moisture() <= DryingSimulator.IDEAL_MAX,
                "taken off dried at " + driedBatch.moisture() + "%");
        assertTrue(driedBatch.quality() <= cherries.batch().quality(), "drying never improves the cherries");
        assertEquals(FruitGrade.FINE, driedBatch.grade(), "dried well, it keeps its grade at " + driedBatch.quality());
        assertTrue(driedBatch.roast().isEmpty());

        DryingHistory history = dried.history().orElseThrow();
        assertEquals(cherries.batch().quality(), history.startQuality().orElseThrow(), "the history remembers the picked quality");
        assertTrue(history.lowestMoisture() <= driedBatch.moisture());
        assertTrue(history.spoilage() < 3, "a sunny rack barely spoils it: " + history.spoilage());

        CoffeeBatch green = hull(dried);
        assertEquals(driedBatch, green, "hulling only takes the skin off");

        CoffeeBatch roasted = roast(green, RoastPhase.DEVELOPING);
        assertEquals(Species.ARABICA, roasted.species());
        assertEquals(FruitGrade.FINE, roasted.sourceGrade(), "the cup can still name its cherries");
        assertEquals(FruitGrade.FINE, roasted.grade(), "a well-made medium roast keeps the grade at " + roasted.quality());
        assertTrue(roasted.moisture() < 3, "roasted beans hold " + roasted.moisture() + "%");
        assertEquals(RoastOutcome.MEDIUM, roasted.roast().orElseThrow().outcome());
        assertEquals(RoastDefect.NONE, roasted.roast().orElseThrow().defect());
        assertTrue(roasted.grind().isEmpty() && roasted.brew().isEmpty() && roasted.extraction().isEmpty(),
                "ready for the grinder, not yet ground");
    }

    @Test
    void robustaKeepsItsSpeciesAndSourceGradeAllTheWay() {
        CoffeeBatch roasted = sunDriedAndRoasted(Species.ROBUSTA, FruitGrade.STANDARD);
        assertEquals(Species.ROBUSTA, roasted.species());
        assertEquals(FruitGrade.STANDARD, roasted.sourceGrade());
        assertTrue(roasted.roast().isPresent());
    }

    @Test
    void betterCherriesMakeABetterRoast() {
        double specialty = sunDriedAndRoasted(Species.ARABICA, FruitGrade.SPECIALTY).quality();
        double fine = sunDriedAndRoasted(Species.ARABICA, FruitGrade.FINE).quality();
        double standard = sunDriedAndRoasted(Species.ARABICA, FruitGrade.STANDARD).quality();
        assertTrue(specialty > fine && fine > standard, specialty + " > " + fine + " > " + standard);
    }

    // The rack takes a lot off half-dry when it is broken or a player takes it; the stack must remember enough
    @Test
    void aLotTakenOffHalfDryCarriesOnWhereItLeftOff() {
        Lot cherries = picked(Species.ARABICA, FruitGrade.FINE);
        RackLot straight = new RackLot(cherries);
        straight.dryInTheSun();
        CoffeeBatch straightRoast = roast(hull(straight.takeOff()), RoastPhase.DEVELOPING);

        RackLot first = new RackLot(cherries);
        first.dry(PLAINS_SUN, 6);
        Lot halfDry = first.takeOff();
        assertFalse(DryingBatches.hullable(halfDry.batch()), "still too wet to hull at " + halfDry.batch().moisture() + "%");
        assertEquals(first.state.lowestMoisture, halfDry.history().orElseThrow().lowestMoisture(), 0.05);
        assertEquals(first.state.spoilage, halfDry.history().orElseThrow().spoilage(), 0.05);

        RackLot second = new RackLot(halfDry);
        assertEquals(halfDry.batch().moisture(), second.state.moisture, "resumes at the moisture it came off with");
        second.hours = first.hours;
        second.dryInTheSun();
        Lot dried = second.takeOff();
        assertEquals(cherries.batch().quality(), dried.history().orElseThrow().startQuality().orElseThrow(),
                "judged from the picked quality, not from the half-dry batch's under-dried score");

        CoffeeBatch resumedRoast = roast(hull(dried), RoastPhase.DEVELOPING);
        assertEquals(straightRoast.species(), resumedRoast.species());
        assertEquals(straightRoast.sourceGrade(), resumedRoast.sourceGrade());
        assertEquals(straightRoast.roast().orElseThrow().outcome(), resumedRoast.roast().orElseThrow().outcome());
        // Values are rounded to a tenth on the way off the rack, so the two can differ by that much
        assertEquals(straightRoast.quality(), resumedRoast.quality(), 1);
        assertEquals(straightRoast.moisture(), resumedRoast.moisture(), 0.2);
    }

    @Test
    void rainOnTheRackCarriesThroughToTheRoast() {
        RackLot sunny = new RackLot(picked(Species.ARABICA, FruitGrade.FINE));
        sunny.dryInTheSun();
        Lot sunDried = sunny.takeOff();

        RackLot rained = new RackLot(picked(Species.ARABICA, FruitGrade.FINE));
        rained.dry(PLAINS_RAIN, 24);
        rained.dryInTheSun();
        Lot rainDried = rained.takeOff();

        assertTrue(rainDried.history().orElseThrow().spoilage() > sunDried.history().orElseThrow().spoilage() + 2,
                "rain spoils wet cherries: " + rainDried.history().orElseThrow().spoilage());
        CoffeeBatch sunRoast = roast(hull(sunDried), RoastPhase.DEVELOPING);
        CoffeeBatch rainRoast = roast(hull(rainDried), RoastPhase.DEVELOPING);
        assertEquals(sunRoast.sourceGrade(), rainRoast.sourceGrade(), "same cherries going in");
        assertTrue(sunRoast.quality() - rainRoast.quality() >= 2, sunRoast.quality() + " vs " + rainRoast.quality());
    }

    @Test
    void beansTakenOffBeforeBrowningAreStillGreenCoffee() {
        RackLot rack = new RackLot(picked(Species.ARABICA, FruitGrade.FINE));
        rack.dryInTheSun();
        CoffeeBatch green = hull(rack.takeOff());
        CoffeeBatch warmed = roast(green, RoastPhase.DRYING);
        assertTrue(warmed.roast().isEmpty(), "not roasted yet");
        assertEquals(green.quality(), warmed.quality());
        assertEquals(green.sourceGrade(), warmed.sourceGrade());
    }
}
