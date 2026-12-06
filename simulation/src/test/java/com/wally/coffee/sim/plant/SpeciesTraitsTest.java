package com.wally.coffee.sim.plant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

class SpeciesTraitsTest {
    @Test
    void everySpeciesHasCompleteTraits() {
        Set<String> ids = new HashSet<>();
        Set<String> prefixes = new HashSet<>();
        for (Species species : Species.values()) {
            SpeciesTraits t = species.traits();
            String name = species.name();
            assertTrue(t.id() != null && !t.id().isBlank(), name + " id");
            assertTrue(ids.add(t.id()), name + " id is unique");
            assertTrue(t.varietyPrefix() != null && t.varietyPrefix().length() == 2, name + " variety prefix");
            assertTrue(prefixes.add(t.varietyPrefix()), name + " variety prefix is unique");
            assertTrue(t.minTemperature() < t.maxTemperature(), name + " temperature range");
            assertTrue(t.crossChance() >= 0 && t.crossChance() <= 1, name + " cross chance");
            assertTrue(t.dryingStartMoisture() > 0 && t.dryingStartMoisture() <= 100, name + " starting moisture");
            assertTrue(t.cherrySize() > 0, name + " cherry size");
            assertTrue(t.spoilHardiness() > 0, name + " spoil hardiness");
            assertTrue(t.roastHeatTransfer() > 0, name + " roast heat transfer");
            assertTrue(t.solubility() > 0, name + " solubility");

            Genetics founder = species.founderGenetics();
            assertEquals(species, founder.species(), name + " founder species");
            assertEquals(0, founder.generation(), name + " founder generation");
            for (int trait : new int[] { founder.vigor(), founder.yield(), founder.quality(), founder.droughtTolerance(),
                    founder.temperatureTolerance(), founder.diseaseResistance() }) {
                assertTrue(trait >= Genetics.MIN_TRAIT && trait <= Genetics.MAX_TRAIT, name + " founder trait in range");
            }
            assertEquals(founder, Genetics.defaults(species), name + " defaults are the founders");
            assertTrue(founder.varietyCode().startsWith(t.varietyPrefix() + "-"), name + " variety code");
        }
    }

    @Test
    void savedNamesAreUnchanged() {
        assertEquals("arabica", Species.ARABICA.id());
        assertEquals("robusta", Species.ROBUSTA.id());
    }
}
