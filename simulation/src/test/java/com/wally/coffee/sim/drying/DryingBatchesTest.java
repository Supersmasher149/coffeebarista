package com.wally.coffee.sim.drying;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;
import com.wally.coffee.sim.roast.Roast;
import com.wally.coffee.sim.roast.RoastDefect;
import com.wally.coffee.sim.roast.RoastOutcome;

class DryingBatchesTest {
    // Dries a lot of fresh cherries of this grade, judged the way a rack judges them
    private static CoffeeBatch dry(DryingState state, Species species, FruitGrade grade) {
        CoffeeBatch fresh = CoffeeBatch.fromCherries(species, grade);
        return DryingBatches.toBatch(state, fresh, DryingBatches.startQuality(fresh, Optional.empty()));
    }

    @Test
    void wellDriedLotsKeepTheirQuality() {
        for (FruitGrade grade : FruitGrade.values()) {
            CoffeeBatch batch = dry(DryingState.of(11), Species.ARABICA, grade);
            assertEquals(CoffeeBatch.startingQuality(grade), batch.quality());
            assertEquals(grade, batch.grade());
            assertEquals(grade, batch.sourceGrade());
            assertEquals(11, batch.moisture());
        }
    }

    @Test
    void mouldyLotsAreDefectiveEvenWhenTheScoreWouldNotBe() {
        DryingState state = new DryingState(11, 11, 30);
        CoffeeBatch batch = dry(state, Species.ARABICA, FruitGrade.SPECIALTY);
        assertEquals(FruitGrade.DEFECTIVE, batch.grade());
        assertTrue(DryingBatches.mouldy(state));
    }

    @Test
    void aLotPutBackKeepsItsDamage() {
        DryingState state = new DryingState(13.04, 8.51, 4.26);
        CoffeeBatch fresh = CoffeeBatch.fromCherries(Species.ROBUSTA, FruitGrade.FINE);
        double start = DryingBatches.startQuality(fresh, Optional.empty());
        CoffeeBatch batch = DryingBatches.toBatch(state, fresh, start);
        DryingHistory history = DryingBatches.history(state, start);
        DryingState resumed = DryingBatches.resume(batch, history);
        assertEquals(13.0, resumed.moisture);
        assertEquals(8.5, resumed.lowestMoisture);
        assertEquals(4.3, resumed.spoilage);
        assertEquals(start, DryingBatches.startQuality(batch, Optional.of(history)));
        assertEquals(batch, DryingBatches.toBatch(resumed, batch, DryingBatches.startQuality(batch, Optional.of(history))));
    }

    @Test
    void dryingAdjustsTheQualityTheBatchArrivedWith() {
        CoffeeBatch fresh = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE).adjustQuality(6);
        CoffeeBatch dried = DryingBatches.toBatch(DryingState.of(11), fresh, DryingBatches.startQuality(fresh, Optional.empty()));
        assertEquals(76, dried.quality());
        CoffeeBatch spoiled = DryingBatches.toBatch(new DryingState(11, 11, 4), fresh, DryingBatches.startQuality(fresh, Optional.empty()));
        assertEquals(72, spoiled.quality());
    }

    @Test
    void anUnderDriedLotRecoversWhenDriedFurther() {
        CoffeeBatch fresh = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE);
        double start = DryingBatches.startQuality(fresh, Optional.empty());
        DryingState wet = DryingState.of(14);
        CoffeeBatch under = DryingBatches.toBatch(wet, fresh, start);
        assertTrue(under.quality() < fresh.quality());
        Optional<DryingHistory> history = Optional.of(DryingBatches.history(wet, start));
        DryingState resumed = DryingBatches.resume(under, history.get());
        resumed.moisture = 11;
        assertEquals(fresh.quality(), DryingBatches.toBatch(resumed, under, DryingBatches.startQuality(under, history)).quality());
    }

    @Test
    void coffeeDriedBeforeStartQualityWasKeptStartsFromItsSourceGrade() {
        CoffeeBatch old = new CoffeeBatch(Species.ARABICA, FruitGrade.FINE, 14, 62);
        DryingHistory history = new DryingHistory(14, 0, java.util.OptionalDouble.empty());
        assertEquals(CoffeeBatch.startingQuality(FruitGrade.FINE), DryingBatches.startQuality(old, Optional.of(history)));
    }

    @Test
    void dryingChangesOnlyMoistureAndQuality() {
        // Not a lot a player would dry, but every attribute a batch carries must come off the rack with it
        CoffeeBatch roasted = CoffeeBatch.fromCherries(Species.ARABICA, FruitGrade.FINE)
                .withRoast(new Roast(RoastOutcome.MEDIUM, RoastDefect.NONE, 1.42));
        CoffeeBatch dried = DryingBatches.toBatch(DryingState.of(11), roasted, roasted.quality());
        assertEquals(roasted.withMoisture(11).withQuality(dried.quality()), dried);
    }

    @Test
    void onlyDryEnoughLotsCanBeHulled() {
        assertTrue(DryingBatches.hullable(dry(DryingState.of(16), Species.ARABICA, FruitGrade.FINE)));
        assertFalse(DryingBatches.hullable(dry(DryingState.of(16.2), Species.ARABICA, FruitGrade.FINE)));
    }

    @Test
    void spoilingCountsAsAChangeEvenWithoutDrying() {
        DryingState fresh = DryingState.fresh(Species.ARABICA);
        assertFalse(DryingBatches.changed(fresh, DryingState.of(61.5)));
        assertTrue(DryingBatches.changed(fresh, DryingState.of(60)));
        assertTrue(DryingBatches.changed(fresh, new DryingState(62, 62, 2)));
    }
}
