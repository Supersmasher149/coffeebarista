package com.wally.coffee.sim.drying;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.wally.coffee.sim.batch.CoffeeBatch;
import com.wally.coffee.sim.plant.FruitGrade;
import com.wally.coffee.sim.plant.Species;

class DryingBatchesTest {
    @Test
    void wellDriedLotsKeepTheirSourceGrade() {
        for (FruitGrade grade : FruitGrade.values()) {
            CoffeeBatch batch = DryingBatches.toBatch(DryingState.of(11), Species.ARABICA, grade);
            assertEquals(grade, batch.grade());
            assertEquals(grade, batch.sourceGrade());
            assertEquals(11, batch.moisture());
        }
    }

    @Test
    void mouldyLotsAreDefectiveEvenWhenTheScoreWouldNotBe() {
        DryingState state = new DryingState(11, 11, 30);
        CoffeeBatch batch = DryingBatches.toBatch(state, Species.ARABICA, FruitGrade.SPECIALTY);
        assertEquals(FruitGrade.DEFECTIVE, batch.grade());
        assertTrue(DryingBatches.mouldy(state));
    }

    @Test
    void aLotPutBackKeepsItsDamage() {
        DryingState state = new DryingState(13.04, 8.51, 4.26);
        CoffeeBatch batch = DryingBatches.toBatch(state, Species.ROBUSTA, FruitGrade.FINE);
        DryingState resumed = DryingBatches.resume(batch, DryingBatches.history(state));
        assertEquals(13.0, resumed.moisture);
        assertEquals(8.5, resumed.lowestMoisture);
        assertEquals(4.3, resumed.spoilage);
        assertEquals(batch, DryingBatches.toBatch(resumed, Species.ROBUSTA, FruitGrade.FINE));
    }

    @Test
    void onlyDryEnoughLotsCanBeHulled() {
        assertTrue(DryingBatches.hullable(DryingBatches.toBatch(DryingState.of(16), Species.ARABICA, FruitGrade.FINE)));
        assertFalse(DryingBatches.hullable(DryingBatches.toBatch(DryingState.of(16.2), Species.ARABICA, FruitGrade.FINE)));
    }

    @Test
    void spoilingCountsAsAChangeEvenWithoutDrying() {
        DryingState fresh = DryingState.fresh(Species.ARABICA);
        assertFalse(DryingBatches.changed(fresh, DryingState.of(61.5)));
        assertTrue(DryingBatches.changed(fresh, DryingState.of(60)));
        assertTrue(DryingBatches.changed(fresh, new DryingState(62, 62, 2)));
    }
}
